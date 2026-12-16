package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.TeamDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Staff leave, a day or a date range (ADR-110, EP-LEAVE-001…006). Interim until the HR module.
 * Anyone records their own; the {@code crm.assign_lead} holders record it for any sales executive.
 * Automatic assignment asks {@link #onLeave} who to skip.
 */
@Service
public class LeaveService {

  static final ZoneId LONDON = ZoneId.of("Europe/London");
  private static final int MAX_DAYS = 366;
  private static final int HISTORY_DAYS = 30;

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final SalesStaff staff;
  private final AuditPort audit;
  private final Clock clock;

  public LeaveService(
      JdbcTemplate jdbc, IdentityPort identity, SalesStaff staff, AuditPort audit, Clock clock) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.staff = staff;
    this.audit = audit;
    this.clock = clock;
  }

  private LocalDate today() {
    return LocalDate.now(clock.withZone(LONDON));
  }

  /** The people whose leave covers today, in the dealership. */
  @Transactional(readOnly = true)
  public Set<Long> onLeave(long dealership) {
    Date day = Date.valueOf(today());
    return new HashSet<>(
        jdbc.queryForList(
            "SELECT user_id FROM staff_leave WHERE dealership_id = ? AND cancelled_at IS NULL"
                + " AND start_date <= ? AND end_date >= ?",
            Long.class,
            dealership,
            day,
            day));
  }

  /** EP-LEAVE-001. */
  @Transactional(readOnly = true)
  public TeamDtos.LeaveList all() {
    long d = me().dealershipId();
    List<IdentityPort.StaffMember> executives = staff.executives(d);
    List<TeamDtos.Member> people =
        executives.stream()
            .map(s -> new TeamDtos.Member(s.id(), s.name()))
            .sorted(Comparator.comparing(TeamDtos.Member::name))
            .toList();
    return new TeamDtos.LeaveList(rows(d, null, today().minusDays(HISTORY_DAYS)), people);
  }

  /** EP-LEAVE-004. */
  @Transactional(readOnly = true)
  public List<TeamDtos.Leave> mine() {
    IdentityPort.CurrentUser me = me();
    return rows(me.dealershipId(), me.id(), today());
  }

  /** EP-LEAVE-002. */
  @Transactional
  public TeamDtos.LeaveList add(TeamDtos.AddLeave body) {
    long d = me().dealershipId();
    if (staff.executives(d).stream().noneMatch(s -> s.id() == body.userId())) {
      throw invalid("Leave here is for sales executives");
    }
    insert(d, body.userId(), body.startDate(), body.endDate());
    return all();
  }

  /** EP-LEAVE-005. */
  @Transactional
  public List<TeamDtos.Leave> addMine(TeamDtos.AddMyLeave body) {
    IdentityPort.CurrentUser me = me();
    insert(me.dealershipId(), me.id(), body.startDate(), body.endDate());
    return mine();
  }

  /** EP-LEAVE-003. */
  @Transactional
  public TeamDtos.LeaveList cancel(long id) {
    cancel(id, null);
    return all();
  }

  /** EP-LEAVE-006: only the caller's own; anyone else's is not found. */
  @Transactional
  public List<TeamDtos.Leave> cancelMine(long id) {
    cancel(id, me().id());
    return mine();
  }

  private void cancel(long id, Long owner) {
    IdentityPort.CurrentUser me = me();
    int n =
        jdbc.update(
            "UPDATE staff_leave SET cancelled_at = ?, cancelled_by = ?"
                + " WHERE id = ? AND dealership_id = ? AND cancelled_at IS NULL"
                + " AND (CAST(? AS BIGINT) IS NULL OR user_id = ?)",
            Timestamp.from(clock.instant()),
            me.id(),
            id,
            me.dealershipId(),
            owner,
            owner);
    if (n == 0) {
      throw new DomainException(ErrorCode.NOT_FOUND);
    }
    audit.record(AuditAction.STAFF_LEAVE_CANCELLED, "STAFF_LEAVE", id);
  }

  private void insert(long d, long userId, LocalDate start, LocalDate end) {
    if (end.isBefore(start)) {
      throw invalid("The last day cannot be before the first");
    }
    if (ChronoUnit.DAYS.between(start, end) >= MAX_DAYS) {
      throw invalid("Leave can be at most " + MAX_DAYS + " days at a time");
    }
    // Serialise one person's leave so two overlapping requests cannot both pass the check.
    jdbc.queryForList(
        "SELECT 1 FROM dealership_memberships WHERE user_id = ? AND dealership_id = ? FOR UPDATE",
        Integer.class,
        userId,
        d);
    Integer overlapping =
        jdbc.queryForObject(
            "SELECT count(*) FROM staff_leave WHERE dealership_id = ? AND user_id = ?"
                + " AND cancelled_at IS NULL AND start_date <= ? AND end_date >= ?",
            Integer.class,
            d,
            userId,
            Date.valueOf(end),
            Date.valueOf(start));
    if (overlapping != null && overlapping > 0) {
      throw invalid("This overlaps leave already booked");
    }
    Long id =
        jdbc.queryForObject(
            "INSERT INTO staff_leave (dealership_id, user_id, start_date, end_date, created_by)"
                + " VALUES (?, ?, ?, ?, ?) RETURNING id",
            Long.class,
            d,
            userId,
            Date.valueOf(start),
            Date.valueOf(end),
            me().id());
    audit.record(
        AuditAction.STAFF_LEAVE_ADDED,
        "STAFF_LEAVE",
        id,
        null,
        null,
        Map.of("userId", userId, "startDate", start.toString(), "endDate", end.toString()));
  }

  private List<TeamDtos.Leave> rows(long d, Long userId, LocalDate since) {
    LocalDate today = today();
    List<TeamDtos.Leave> list =
        jdbc.query(
            "SELECT id, user_id, start_date, end_date FROM staff_leave"
                + " WHERE dealership_id = ? AND cancelled_at IS NULL AND end_date >= ?"
                + " AND (CAST(? AS BIGINT) IS NULL OR user_id = ?)"
                + " ORDER BY start_date, id",
            (rs, i) -> {
              LocalDate s = rs.getDate("start_date").toLocalDate();
              LocalDate e = rs.getDate("end_date").toLocalDate();
              return new TeamDtos.Leave(
                  rs.getLong("id"),
                  rs.getLong("user_id"),
                  null,
                  s,
                  e,
                  !s.isAfter(today) && !e.isBefore(today));
            },
            d,
            Date.valueOf(since),
            userId,
            userId);
    Map<Long, String> names =
        identity.displayNames(list.stream().map(TeamDtos.Leave::userId).distinct().toList(), d);
    return list.stream()
        .map(
            l ->
                new TeamDtos.Leave(
                    l.id(),
                    l.userId(),
                    names.getOrDefault(l.userId(), "User " + l.userId()),
                    l.startDate(),
                    l.endDate(),
                    l.current()))
        .toList();
  }

  private IdentityPort.CurrentUser me() {
    return identity.currentUser().orElseThrow();
  }

  private static DomainException invalid(String message) {
    return new DomainException(ErrorCode.VALIDATION_FAILED, message);
  }
}
