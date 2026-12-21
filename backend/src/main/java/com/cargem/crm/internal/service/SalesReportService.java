package com.cargem.crm.internal.service;

import com.cargem.crm.api.SalesReportDtos;
import com.cargem.crm.api.SalesReportDtos.Choice;
import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.api.Permissions;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sales performance and analytics (ADR-108, FR-CRM-075). Read-only. Every section is one aggregate
 * query; the drill-down list uses the same definition as the figure it opens, so the two agree
 * (MET-R-17). Test leads are excluded everywhere.
 */
@Service
public class SalesReportService {

  static final ZoneId LONDON = ZoneId.of("Europe/London");
  private static final int MAX_SPAN_DAYS = 366;
  private static final int MAX_PAGE_SIZE = 100;

  /** Who held the lead at a moment: the latest assignment at or before it (ADR-108). */
  private static String ownerAt(String moment) {
    return "COALESCE((SELECT a.to_user_id FROM lead_assignments a"
        + " WHERE a.lead_id = l.id AND a.dealership_id = l.dealership_id AND a.assigned_at <= "
        + moment
        + " ORDER BY a.assigned_at DESC, a.id DESC LIMIT 1),"
        + " CASE WHEN NOT EXISTS (SELECT 1 FROM lead_assignments a2"
        + "   WHERE a2.lead_id = l.id AND a2.dealership_id = l.dealership_id)"
        + " THEN l.assigned_user_id END)";
  }

  /**
   * The latest salesperson action on a lead: a message or note by a person, a stage move by a
   * person (not the stage a lead starts in), or a completed follow-up. Assignment and incoming
   * enquiries are not actions (ADR-108).
   */
  private static final String LAST_ACTION =
      " LEFT JOIN LATERAL (SELECT x.at, x.kind FROM ("
          + "   SELECT m.occurred_at AS at,"
          + "     CASE WHEN m.channel = 'NOTE' THEN 'NOTE' ELSE 'MESSAGE' END AS kind"
          + "   FROM lead_messages m WHERE m.lead_id = l.id AND m.dealership_id = l.dealership_id"
          + "     AND m.actor_user_id IS NOT NULL"
          + "   UNION ALL SELECT h.entered_at, 'STAGE' FROM lead_stage_history h"
          + "   WHERE h.lead_id = l.id AND h.dealership_id = l.dealership_id"
          + "     AND h.actor_user_id IS NOT NULL AND h.from_stage_id IS NOT NULL"
          + "   UNION ALL SELECT ca.completed_at, 'FOLLOW_UP' FROM crm_activities ca"
          + "   WHERE ca.lead_id = l.id AND ca.dealership_id = l.dealership_id"
          + "     AND ca.completed_by IS NOT NULL"
          + " ) x ORDER BY x.at DESC LIMIT 1) la ON TRUE";

  /**
   * ADR-134: a lead is credited to its primary source, else the source it came in on. The space
   * after the bracket keeps the " l." alias rewrite in assignedWhere working.
   */
  private static final String CREDITED_SOURCE = "COALESCE( l.primary_source_id, l.source_id)";

  private static final String OPEN = " AND l.won_at IS NULL AND l.lost_at IS NULL";

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final Clock clock;

  public SalesReportService(JdbcTemplate jdbc, IdentityPort identity, Clock clock) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.clock = clock;
  }

  /** The shared filters, already checked against the dealership. */
  public record Filters(LocalDate from, LocalDate to, Long userId, Long teamId, String source) {}

  /** Resolved scope: dealership, period instants, people (null = no person restriction). */
  private record Scope(
      long dealership,
      LocalDate from,
      LocalDate to,
      Instant start,
      Instant end,
      Map<Long, String> salespeople,
      List<Long> people,
      Long sourceId) {

    /** The people a salesperson figure covers: the filter, or every salesperson. */
    List<Long> peopleOrAll() {
      return people != null ? people : new ArrayList<>(salespeople.keySet());
    }
  }

  // ---------------------------------------------------------------- EP-CRPT-001

  @Transactional(readOnly = true)
  public SalesReportDtos.Overview overview(Filters f) {
    Scope s = scope(f);
    Instant now = clock.instant();

    // Section 1: open leads by current holder.
    Map<Long, Long> byHolder = new HashMap<>();
    long unassigned = 0;
    List<Object> p = new ArrayList<>();
    String where = base(s, p) + OPEN;
    List<long[]> holders =
        jdbc.query(
            "SELECT l.assigned_user_id, count(*) AS n FROM leads l"
                + where
                + " GROUP BY l.assigned_user_id",
            (rs, i) -> new long[] {rs.getObject(1) == null ? -1 : rs.getLong(1), rs.getLong("n")},
            p.toArray());
    long otherStaff = 0;
    for (long[] h : holders) {
      if (h[0] == -1) {
        unassigned = h[1];
      } else if (s.salespeople().containsKey(h[0])) {
        byHolder.put(h[0], h[1]);
      } else {
        otherStaff += h[1];
      }
    }
    List<SalesReportDtos.PersonCount> people = new ArrayList<>();
    long salespeopleTotal = 0;
    for (Long id : s.peopleOrAll()) {
      long n = byHolder.getOrDefault(id, 0L);
      salespeopleTotal += n;
      people.add(new SalesReportDtos.PersonCount(id, s.salespeople().get(id), n));
    }
    people.sort(
        Comparator.comparingLong(SalesReportDtos.PersonCount::count)
            .reversed()
            .thenComparing(SalesReportDtos.PersonCount::name, String.CASE_INSENSITIVE_ORDER));
    boolean personFilter = s.people() != null;
    SalesReportDtos.Workload workload =
        new SalesReportDtos.Workload(
            people, salespeopleTotal, personFilter ? 0 : unassigned, personFilter ? 0 : otherStaff);

    return new SalesReportDtos.Overview(
        new SalesReportDtos.Period(s.from(), s.to()),
        now,
        workload,
        stages(s, s.people()),
        outcomes(s),
        options(s),
        lostReasons(s),
        bySource(s));
  }

  // ---------------------------------------------------------------- EP-CRPT-002

  @Transactional(readOnly = true)
  public SalesReportDtos.PersonPipeline pipeline(Filters f, long pipelineUserId) {
    Scope s = scope(f);
    if (!s.salespeople().containsKey(pipelineUserId)) {
      throw invalid("pipelineUserId is not a salesperson in this dealership");
    }
    return new SalesReportDtos.PersonPipeline(
        pipelineUserId,
        s.salespeople().get(pipelineUserId),
        stages(s, List.of(pipelineUserId)),
        clock.instant());
  }

  // ---------------------------------------------------------------- EP-CRPT-003

  @Transactional(readOnly = true)
  public SalesReportDtos.ReportLeadPage slowLeads(Filters f, int page, int size) {
    Scope s = scope(f);
    Instant now = clock.instant();
    List<Object> p = new ArrayList<>();
    String where =
        base(s, p) + OPEN + personNow(s.people(), p) + " AND (la.at IS NULL OR la.at < ?)";
    p.add(Timestamp.from(now.minus(24, ChronoUnit.HOURS)));
    return page(
        s, LAST_ACTION + where, "COALESCE(la.at, l.created_at) ASC, l.id ASC", p, page, size);
  }

  // ---------------------------------------------------------------- EP-CRPT-004

  @Transactional(readOnly = true)
  public SalesReportDtos.Monthly monthly(Filters f, int year, int month) {
    YearMonth ym = yearMonth(year, month);
    Scope s =
        scope(new Filters(ym.atDay(1), ym.atEndOfMonth(), f.userId(), f.teamId(), f.source()));
    Instant now = clock.instant();
    Instant wipAt = s.end().isAfter(now) ? now : s.end();
    List<Long> people = s.peopleOrAll();

    Map<Long, Long> assigned = new HashMap<>();
    List<Object> p = new ArrayList<>();
    String assignedWhere = assignedWhere(s, people, p);
    jdbc.query(
        "SELECT a.to_user_id, count(DISTINCT a.lead_id) AS n FROM lead_assignments a"
            + " JOIN leads l ON l.id = a.lead_id AND l.dealership_id = a.dealership_id"
            + assignedWhere
            + " GROUP BY a.to_user_id",
        rs -> {
          assigned.put(rs.getLong(1), rs.getLong("n"));
        },
        p.toArray());
    long assignedTotal =
        jdbc.queryForObject(
            "SELECT count(DISTINCT a.lead_id) FROM lead_assignments a"
                + " JOIN leads l ON l.id = a.lead_id AND l.dealership_id = a.dealership_id"
                + assignedWhere,
            Long.class,
            p.toArray());

    Map<Long, Long> won = byOwner(s, "l.won_at", "won_at", people);
    Map<Long, Long> lost = byOwner(s, "l.lost_at", "lost_at", people);
    Map<Long, Long> wip = byOwner(s, "?::timestamptz", wipCondition(), people, wipAt);

    Map<Long, String> teams = teamNames(s.dealership());
    List<SalesReportDtos.MonthlyRow> rows = new ArrayList<>();
    long w = 0;
    long l = 0;
    long g = 0;
    for (Long id : people) {
      long wonN = won.getOrDefault(id, 0L);
      long lostN = lost.getOrDefault(id, 0L);
      long wipN = wip.getOrDefault(id, 0L);
      w += wonN;
      l += lostN;
      g += wipN;
      rows.add(
          new SalesReportDtos.MonthlyRow(
              id,
              s.salespeople().get(id),
              teams.get(id),
              assigned.getOrDefault(id, 0L),
              wonN,
              lostN,
              wipN));
    }
    rows.sort(
        Comparator.comparing(SalesReportDtos.MonthlyRow::name, String.CASE_INSENSITIVE_ORDER));
    return new SalesReportDtos.Monthly(
        ym.getYear(),
        ym.getMonthValue(),
        new SalesReportDtos.Period(s.from(), s.to()),
        wipAt,
        rows,
        new SalesReportDtos.MonthlyTotals(assignedTotal, w, l, g),
        now);
  }

  // ---------------------------------------------------------------- EP-CRPT-005

  /** The leads behind one figure, by the same definition as the figure. */
  @Transactional(readOnly = true)
  public SalesReportDtos.ReportLeadPage leads(
      Filters f, String metric, String stage, Integer year, Integer month, int page, int size) {
    String m = metric == null ? "" : metric.toUpperCase(Locale.ROOT);
    Scope s;
    if (Set.of("ASSIGNED", "WON", "MONTH_LOST", "WIP").contains(m)) {
      if (year == null || month == null) {
        throw invalid("year and month are required for " + m);
      }
      YearMonth ym = yearMonth(year, month);
      s = scope(new Filters(ym.atDay(1), ym.atEndOfMonth(), f.userId(), f.teamId(), f.source()));
    } else {
      s = scope(f);
    }
    List<Object> p = new ArrayList<>();
    String where = base(s, p);
    switch (m) {
      case "OPEN" -> where += OPEN + personNow(s.people(), p);
      case "UNASSIGNED" -> where += OPEN + " AND l.assigned_user_id IS NULL";
      case "STAGE" -> {
        if (stage == null || stage.isBlank()) {
          throw invalid("stage is required for STAGE");
        }
        where += OPEN + personNow(s.people(), p) + " AND st.code = ?";
        p.add(stage.toUpperCase(Locale.ROOT));
      }
      case "SOLD" -> {
        where += wonOrLostWhere(s, "won_at", p);
        where += personAt(s.people(), "l.won_at", p);
      }
      case "LOST" -> {
        where += wonOrLostWhere(s, "lost_at", p);
        where += personAt(s.people(), "l.lost_at", p);
      }
      case "ASSIGNED" -> {
        List<Object> sub = new ArrayList<>();
        String aw = assignedWhere(s, s.peopleOrAll(), sub);
        where +=
            " AND EXISTS (SELECT 1 FROM lead_assignments a"
                + " JOIN leads l2 ON l2.id = a.lead_id AND l2.dealership_id = a.dealership_id"
                + aw.replace(" l.", " l2.")
                + " AND a.lead_id = l.id)";
        p.addAll(sub);
      }
      case "WON" -> {
        where += wonOrLostWhere(s, "won_at", p);
        where += personAt(s.peopleOrAll(), "l.won_at", p);
      }
      case "MONTH_LOST" -> {
        where += wonOrLostWhere(s, "lost_at", p);
        where += personAt(s.peopleOrAll(), "l.lost_at", p);
      }
      case "WIP" -> {
        Instant now = clock.instant();
        Instant wipAt = s.end().isAfter(now) ? now : s.end();
        where += " AND " + wipCondition();
        p.add(Timestamp.from(wipAt));
        p.add(Timestamp.from(wipAt));
        p.add(Timestamp.from(wipAt));
        where += personAt(s.peopleOrAll(), "?::timestamptz", p, wipAt);
      }
      default ->
          throw invalid(
              "metric must be one of OPEN, UNASSIGNED, STAGE, SOLD, LOST, ASSIGNED, WON,"
                  + " MONTH_LOST, WIP");
    }
    return page(s, LAST_ACTION + where, "l.created_at DESC, l.id DESC", p, page, size);
  }

  // ---------------------------------------------------------------- building blocks

  private Scope scope(Filters f) {
    long dealership =
        identity
            .currentUser()
            .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED, "Sign in"))
            .dealershipId();
    LocalDate today = LocalDate.now(clock.withZone(LONDON));
    LocalDate from = f.from() != null ? f.from() : today.withDayOfMonth(1);
    LocalDate to = f.to() != null ? f.to() : from.withDayOfMonth(from.lengthOfMonth());
    if (from.isAfter(to)) {
      throw invalid("from must not be after to");
    }
    if (ChronoUnit.DAYS.between(from, to) >= MAX_SPAN_DAYS) {
      throw invalid("The period can be at most 366 days");
    }
    Map<Long, String> salespeople = salespeople(dealership);
    List<Long> people = null;
    if (f.userId() != null) {
      if (!salespeople.containsKey(f.userId())) {
        throw invalid("userId is not a salesperson in this dealership");
      }
      people = List.of(f.userId());
    }
    if (f.teamId() != null) {
      List<Long> members =
          jdbc.queryForList(
              "SELECT tm.user_id FROM team_members tm JOIN teams t"
                  + " ON t.id = tm.team_id AND t.dealership_id = tm.dealership_id"
                  + " WHERE tm.team_id = ? AND tm.dealership_id = ?",
              Long.class,
              f.teamId(),
              dealership);
      Integer teamExists =
          jdbc.queryForObject(
              "SELECT count(*) FROM teams WHERE id = ? AND dealership_id = ?",
              Integer.class,
              f.teamId(),
              dealership);
      if (teamExists == null || teamExists == 0) {
        throw invalid("teamId is not a team in this dealership");
      }
      Set<Long> inTeam = new HashSet<>(members);
      List<Long> narrowed = new ArrayList<>();
      for (Long id : people != null ? people : new ArrayList<>(salespeople.keySet())) {
        if (inTeam.contains(id)) {
          narrowed.add(id);
        }
      }
      people = narrowed;
    }
    Long sourceId = null;
    if (f.source() != null && !f.source().isBlank()) {
      sourceId =
          jdbc
              .queryForList(
                  "SELECT id FROM lead_sources WHERE dealership_id = ? AND code = ?",
                  Long.class,
                  dealership,
                  f.source().toUpperCase(Locale.ROOT))
              .stream()
              .findFirst()
              .orElseThrow(() -> invalid("source is not a lead source in this dealership"));
    }
    return new Scope(
        dealership,
        from,
        to,
        from.atStartOfDay(LONDON).toInstant(),
        to.plusDays(1).atStartOfDay(LONDON).toInstant(),
        salespeople,
        people,
        sourceId);
  }

  /** Works leads and does not distribute them (ADR-103, ADR-108). Active members only. */
  private Map<Long, String> salespeople(long dealership) {
    Set<Long> distributors = new HashSet<>();
    identity
        .staffWithPermission(dealership, Permissions.CRM_ASSIGN_LEAD)
        .forEach(m -> distributors.add(m.id()));
    Map<Long, String> out = new LinkedHashMap<>();
    identity.staffWithPermission(dealership, Permissions.CRM_MOVE_LEAD).stream()
        .filter(m -> !distributors.contains(m.id()))
        .sorted(Comparator.comparing(IdentityPort.StaffMember::name, String.CASE_INSENSITIVE_ORDER))
        .forEach(m -> out.put(m.id(), m.name()));
    return out;
  }

  /** FROM-less WHERE shared by every lead query: dealership, no test leads, source filter. */
  private static String base(Scope s, List<Object> p) {
    p.add(s.dealership());
    String sql =
        " JOIN pipeline_stages st ON st.id = l.stage_id AND st.dealership_id = l.dealership_id"
            + " WHERE l.dealership_id = ? AND NOT l.sandbox";
    if (s.sourceId() != null) {
      sql += " AND " + CREDITED_SOURCE + " = ?";
      p.add(s.sourceId());
    }
    return sql;
  }

  private static String in(List<Long> ids, List<Object> p) {
    if (ids.isEmpty()) {
      return " IN (NULL)";
    }
    p.addAll(ids);
    return " IN (" + String.join(", ", ids.stream().map(i -> "?").toList()) + ")";
  }

  private static String personNow(List<Long> people, List<Object> p) {
    return people == null ? "" : " AND l.assigned_user_id" + in(people, p);
  }

  private static String personAt(List<Long> people, String moment, List<Object> p) {
    return people == null ? "" : " AND " + ownerAt(moment) + in(people, p);
  }

  private static String personAt(List<Long> people, String moment, List<Object> p, Instant at) {
    if (people == null) {
      return "";
    }
    p.add(Timestamp.from(at));
    return " AND " + ownerAt(moment) + in(people, p);
  }

  private static String wonOrLostWhere(Scope s, String column, List<Object> p) {
    p.add(Timestamp.from(s.start()));
    p.add(Timestamp.from(s.end()));
    return " AND l." + column + " >= ? AND l." + column + " < ?";
  }

  /** Open at a moment: created before it, not won or lost by it. Three parameters. */
  private static String wipCondition() {
    return "l.created_at < ? AND (l.won_at IS NULL OR l.won_at >= ?)"
        + " AND (l.lost_at IS NULL OR l.lost_at >= ?)";
  }

  private static String assignedWhere(Scope s, List<Long> people, List<Object> p) {
    p.add(s.dealership());
    String sql =
        " WHERE a.dealership_id = ? AND NOT l.sandbox AND a.assigned_at >= ? AND a.assigned_at < ?";
    p.add(Timestamp.from(s.start()));
    p.add(Timestamp.from(s.end()));
    if (s.sourceId() != null) {
      sql += " AND " + CREDITED_SOURCE + " = ?";
      p.add(s.sourceId());
    }
    return sql + " AND a.to_user_id" + in(people, p);
  }

  /** Counts per owner at a moment, for won, lost or in progress. */
  private Map<Long, Long> byOwner(Scope s, String moment, String column, List<Long> people) {
    List<Object> p = new ArrayList<>();
    String where = base(s, p) + wonOrLostWhere(s, column, p);
    return countByOwner(moment, where, p, people, null);
  }

  private Map<Long, Long> byOwner(
      Scope s, String moment, String condition, List<Long> people, Instant at) {
    List<Object> p = new ArrayList<>();
    String where = base(s, p) + " AND " + condition;
    p.add(Timestamp.from(at));
    p.add(Timestamp.from(at));
    p.add(Timestamp.from(at));
    return countByOwner(moment, where, p, people, at);
  }

  private Map<Long, Long> countByOwner(
      String moment, String where, List<Object> whereParams, List<Long> people, Instant at) {
    List<Object> p = new ArrayList<>();
    if (at != null) {
      p.add(Timestamp.from(at));
    }
    p.addAll(whereParams);
    List<Object> outer = new ArrayList<>();
    String inPeople = in(people, outer);
    p.addAll(outer);
    Map<Long, Long> out = new HashMap<>();
    jdbc.query(
        "SELECT owner, count(*) AS n FROM (SELECT "
            + ownerAt(moment)
            + " AS owner FROM leads l"
            + where
            + ") x WHERE owner"
            + inPeople
            + " GROUP BY owner",
        rs -> {
          out.put(rs.getLong("owner"), rs.getLong("n"));
        },
        p.toArray());
    return out;
  }

  private SalesReportDtos.StageBreakdown stages(Scope s, List<Long> people) {
    List<Object> p = new ArrayList<>();
    String join =
        " LEFT JOIN leads l ON l.stage_id = st.id AND l.dealership_id = st.dealership_id"
            + " AND NOT l.sandbox"
            + OPEN;
    if (s.sourceId() != null) {
      join += " AND " + CREDITED_SOURCE + " = ?";
      p.add(s.sourceId());
    }
    join += personNow(people, p);
    p.add(s.dealership());
    List<Object[]> rows =
        jdbc.query(
            "SELECT st.code, st.label, count(l.id) AS n FROM pipeline_stages st"
                + join
                + " WHERE st.dealership_id = ? AND st.board = 'LEAD' AND st.is_active"
                + " AND NOT st.is_terminal"
                + " GROUP BY st.id, st.code, st.label, st.position ORDER BY st.position",
            (rs, i) -> new Object[] {rs.getString(1), rs.getString(2), rs.getLong(3)},
            p.toArray());
    long total = rows.stream().mapToLong(r -> (Long) r[2]).sum();
    List<SalesReportDtos.StageSlice> slices = new ArrayList<>();
    for (Object[] r : rows) {
      slices.add(
          new SalesReportDtos.StageSlice(
              (String) r[0], (String) r[1], (Long) r[2], percent((Long) r[2], total)));
    }
    return new SalesReportDtos.StageBreakdown(slices, total);
  }

  private SalesReportDtos.Outcomes outcomes(Scope s) {
    long sold = countWhere(s, "won_at", "l.won_at");
    long lost = countWhere(s, "lost_at", "l.lost_at");
    long total = sold + lost;
    return new SalesReportDtos.Outcomes(
        sold, lost, total, percent(sold, total), percent(lost, total));
  }

  private List<SalesReportDtos.ReasonCount> lostReasons(Scope s) {
    List<Object> p = new ArrayList<>();
    String where =
        base(s, p) + wonOrLostWhere(s, "lost_at", p) + personAt(s.people(), "l.lost_at", p);
    List<Object[]> rows =
        jdbc.query(
            "SELECT COALESCE(r.label, 'No reason recorded') AS label, count(*) AS n FROM leads l"
                + " LEFT JOIN lost_reasons r ON r.id = l.lost_reason_id"
                + where
                + " GROUP BY 1 ORDER BY n DESC, label",
            (rs, i) -> new Object[] {rs.getString(1), rs.getLong(2)},
            p.toArray());
    long total = rows.stream().mapToLong(r -> (Long) r[1]).sum();
    return rows.stream()
        .map(
            r ->
                new SalesReportDtos.ReasonCount(
                    (String) r[0], (Long) r[1], percent((Long) r[1], total)))
        .toList();
  }

  private List<SalesReportDtos.SourceOutcome> bySource(Scope s) {
    Map<String, long[]> by = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    String[][] moments = {{"won_at", "l.won_at"}, {"lost_at", "l.lost_at"}};
    for (int k = 0; k < moments.length; k++) {
      int slot = k;
      List<Object> p = new ArrayList<>();
      String where =
          base(s, p) + wonOrLostWhere(s, moments[k][0], p) + personAt(s.people(), moments[k][1], p);
      jdbc.query(
          "SELECT src.label, count(*) AS n FROM leads l"
              + " JOIN lead_sources src ON src.id = "
              + CREDITED_SOURCE
              + where
              + " GROUP BY src.label",
          rs -> {
            by.computeIfAbsent(rs.getString(1), x -> new long[2])[slot] = rs.getLong(2);
          },
          p.toArray());
    }
    List<SalesReportDtos.SourceOutcome> out = new ArrayList<>();
    by.forEach((label, n) -> out.add(new SalesReportDtos.SourceOutcome(label, n[0], n[1])));
    out.sort(
        Comparator.comparingLong(SalesReportDtos.SourceOutcome::sold)
            .reversed()
            .thenComparing(
                Comparator.comparingLong(SalesReportDtos.SourceOutcome::lost).reversed()));
    return out;
  }

  private long countWhere(Scope s, String column, String moment) {
    List<Object> p = new ArrayList<>();
    String where = base(s, p) + wonOrLostWhere(s, column, p) + personAt(s.people(), moment, p);
    Long n = jdbc.queryForObject("SELECT count(*) FROM leads l" + where, Long.class, p.toArray());
    return n == null ? 0 : n;
  }

  private SalesReportDtos.FilterOptions options(Scope s) {
    List<Choice> salespeople = new ArrayList<>();
    s.salespeople().forEach((id, name) -> salespeople.add(new Choice(String.valueOf(id), name)));
    List<Choice> teams =
        jdbc.query(
            "SELECT id, name FROM teams WHERE dealership_id = ? AND is_active ORDER BY name",
            (rs, i) -> new Choice(String.valueOf(rs.getLong(1)), rs.getString(2)),
            s.dealership());
    List<Choice> sources =
        jdbc.query(
            "SELECT code, label FROM lead_sources WHERE dealership_id = ? ORDER BY label",
            (rs, i) -> new Choice(rs.getString(1), rs.getString(2)),
            s.dealership());
    return new SalesReportDtos.FilterOptions(salespeople, teams, sources);
  }

  private Map<Long, String> teamNames(long dealership) {
    Map<Long, String> out = new HashMap<>();
    jdbc.query(
        "SELECT tm.user_id, string_agg(t.name, ', ' ORDER BY t.name) AS teams"
            + " FROM team_members tm JOIN teams t"
            + " ON t.id = tm.team_id AND t.dealership_id = tm.dealership_id"
            + " WHERE tm.dealership_id = ? AND t.is_active GROUP BY tm.user_id",
        rs -> {
          out.put(rs.getLong(1), rs.getString(2));
        },
        dealership);
    return out;
  }

  private SalesReportDtos.ReportLeadPage page(
      Scope s, String fromWhere, String order, List<Object> p, int page, int size) {
    if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
      throw invalid("page must be 0 or more and size between 1 and " + MAX_PAGE_SIZE);
    }
    Long total =
        jdbc.queryForObject("SELECT count(*) FROM leads l" + fromWhere, Long.class, p.toArray());
    long t = total == null ? 0 : total;
    List<Object> q = new ArrayList<>(p);
    q.add(size);
    q.add((long) page * size);
    boolean contact =
        identity
            .currentUser()
            .map(u -> u.permissions().contains(Permissions.CUSTOMERS_VIEW))
            .orElse(false);
    List<Row> rows =
        jdbc.query(
            "SELECT l.public_id, l.assigned_user_id, l.vehicle_vrm, l.created_at, l.won_at,"
                + " l.lost_at, st.label AS stage_label, src.label AS source_label,"
                + " la.at AS last_at, la.kind AS last_kind,"
                + " COALESCE(NULLIF(trim(concat_ws(' ', c.first_name, c.last_name)), ''),"
                + "   NULLIF(trim(concat_ws(' ', l.intake_first_name, l.intake_last_name)), ''),"
                + "   c.email, c.mobile, c.phone, l.vehicle_vrm, 'Unknown') AS name,"
                + " COALESCE(c.mobile, c.phone) AS phone, c.email"
                + " FROM leads l"
                + " LEFT JOIN customers c ON c.id = l.customer_id"
                + "   AND c.dealership_id = l.dealership_id"
                + " LEFT JOIN lead_sources src ON src.id = "
                + CREDITED_SOURCE
                + "   AND src.dealership_id = l.dealership_id"
                + fromWhere
                + " ORDER BY "
                + order
                + " LIMIT ? OFFSET ?",
            (rs, i) -> row(rs, contact),
            q.toArray());
    Set<Long> ids = new HashSet<>();
    rows.forEach(
        r -> {
          if (r.assigned() != null) {
            ids.add(r.assigned());
          }
        });
    Map<Long, String> names = ids.isEmpty() ? Map.of() : identity.displayNames(ids, s.dealership());
    List<SalesReportDtos.ReportLead> data = new ArrayList<>();
    for (Row r : rows) {
      data.add(
          new SalesReportDtos.ReportLead(
              r.publicId(),
              r.name(),
              r.phone(),
              r.email(),
              r.vrm(),
              r.source(),
              r.stage(),
              r.assigned(),
              r.assigned() == null ? null : names.get(r.assigned()),
              r.createdAt(),
              r.wonAt(),
              r.lostAt(),
              r.lastAt(),
              r.lastKind()));
    }
    return new SalesReportDtos.ReportLeadPage(
        data, page, size, t, (int) ((t + size - 1) / size), clock.instant());
  }

  private record Row(
      String publicId,
      String name,
      String phone,
      String email,
      String vrm,
      String source,
      String stage,
      Long assigned,
      Instant createdAt,
      Instant wonAt,
      Instant lostAt,
      Instant lastAt,
      String lastKind) {}

  private static Row row(ResultSet rs, boolean contact) throws SQLException {
    return new Row(
        rs.getString("public_id"),
        rs.getString("name"),
        contact ? rs.getString("phone") : null,
        contact ? rs.getString("email") : null,
        rs.getString("vehicle_vrm"),
        rs.getString("source_label"),
        rs.getString("stage_label"),
        (Long) rs.getObject("assigned_user_id", Long.class),
        instant(rs, "created_at"),
        instant(rs, "won_at"),
        instant(rs, "lost_at"),
        instant(rs, "last_at"),
        rs.getString("last_kind"));
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp t = rs.getTimestamp(column);
    return t == null ? null : t.toInstant();
  }

  private static String percent(long part, long total) {
    if (total == 0) {
      return null;
    }
    return BigDecimal.valueOf(part)
        .multiply(BigDecimal.valueOf(100))
        .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP)
        .toPlainString();
  }

  private YearMonth yearMonth(int year, int month) {
    if (month < 1 || month > 12 || year < 2000 || year > 2100) {
      throw invalid("year and month are not a valid month");
    }
    YearMonth ym = YearMonth.of(year, month);
    if (ym.isAfter(YearMonth.now(clock.withZone(LONDON)))) {
      throw invalid("The month has not started yet");
    }
    return ym;
  }

  private static DomainException invalid(String message) {
    return new DomainException(ErrorCode.VALIDATION_FAILED, message);
  }
}
