package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.CrmDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.api.Permissions;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.api.tenancy.DealershipScoped;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Automatic lead assignment, weighted round-robin (ADR-103; rules MD-06, Q-077, Q-081).
 *
 * <p>For a dealership in {@code AUTO} mode: open, unassigned leads are taken highest source weight
 * first, then oldest first. Leads of the same weight share one turn order: the eligible salesperson
 * least recently given a lead of that weight goes next. Eligible means an active member who works
 * leads ({@code crm.move_lead}) without distributing them ({@code crm.assign_lead}) and holds fewer
 * than the open-lead limit. When nobody is eligible the rest wait unassigned.
 *
 * <p>All SQL here names the dealership explicitly; a run takes a per-dealership advisory lock so
 * the scheduler and "Assign now" never hand out the same lead twice.
 */
@Service
public class LeadRoutingService {

  private static final Logger log = LoggerFactory.getLogger(LeadRoutingService.class);
  static final int DEFAULT_MAX_OPEN = 15;

  /** Acts for one dealership in a background run: no user, no authority. */
  record RoutingPrincipal(long dealershipId) implements DealershipScoped {
    @Override
    public String toString() {
      return "lead routing";
    }
  }

  /** The dealership's switch and limit; a dealership without a row is MANUAL, 15. */
  record Settings(
      String mode, int maxOpenLeads, long version, Instant lastRunAt, Integer lastRunAssigned) {
    boolean auto() {
      return "AUTO".equals(mode);
    }
  }

  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final Clock clock;
  private final Duration interval;
  private final SalesStaff staff;
  private final LeaveService leave;
  private final ActivityService activities;

  public LeadRoutingService(
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      IdentityPort identity,
      AuditPort audit,
      Clock clock,
      @Value("${cargem.crm.routing.interval:PT10M}") Duration interval,
      SalesStaff staff,
      LeaveService leave,
      ActivityService activities) {
    this.activities = activities;
    this.staff = staff;
    this.leave = leave;
    this.jdbc = jdbc;
    this.tx = tx;
    this.identity = identity;
    this.audit = audit;
    this.clock = clock;
    this.interval = interval;
  }

  /** Every interval: each dealership that has switched automatic assignment on. */
  @Scheduled(
      initialDelayString = "${cargem.crm.routing.initial-delay:PT2M}",
      fixedDelayString = "${cargem.crm.routing.interval:PT10M}")
  public void scheduledRun() {
    List<Long> dealerships =
        jdbc.queryForList(
            "SELECT s.dealership_id FROM crm_assignment_settings s"
                + " JOIN dealerships d ON d.id = s.dealership_id"
                + " WHERE s.mode = 'AUTO' AND d.active ORDER BY s.dealership_id",
            Long.class);
    for (long dealership : dealerships) {
      try {
        int assigned = asDealership(dealership, () -> dispatch(dealership));
        if (assigned > 0) {
          log.info("Lead routing: dealership {} assigned {}", dealership, assigned);
        }
      } catch (RuntimeException ex) {
        log.error("Lead routing failed for dealership {}", dealership, ex);
      }
    }
  }

  // ---------------------------------------------------------------- the API (EP-LBC-011…013)

  /** EP-LBC-011. */
  public CrmDtos.AssignmentStatus status() {
    return statusFor(currentDealership());
  }

  /** EP-LBC-012: switch the mode or change the limit; switching to AUTO assigns at once. */
  public CrmDtos.AssignmentStatus update(CrmDtos.AssignmentUpdate request) {
    long dealership = currentDealership();
    if (request.mode() == null
        || !(request.mode().equals("AUTO") || request.mode().equals("MANUAL"))) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Mode must be AUTO or MANUAL");
    }
    if (request.maxOpenLeads() == null
        || request.maxOpenLeads() < 1
        || request.maxOpenLeads() > 200) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "The open-lead limit must be between 1 and 200");
    }
    long actor = identity.currentUser().orElseThrow().id();
    tx.executeWithoutResult(
        s -> {
          Settings before = settings(dealership);
          long expected = request.version() == null ? -1 : request.version();
          if (expected != before.version()) {
            throw new DomainException(ErrorCode.VERSION_CONFLICT);
          }
          jdbc.update(
              """
              INSERT INTO crm_assignment_settings
                  (dealership_id, mode, max_open_leads, updated_by, updated_at, version)
              VALUES (?, ?, ?, ?, ?, 1)
              ON CONFLICT (dealership_id) DO UPDATE SET
                  mode = EXCLUDED.mode, max_open_leads = EXCLUDED.max_open_leads,
                  updated_by = EXCLUDED.updated_by, updated_at = EXCLUDED.updated_at,
                  version = crm_assignment_settings.version + 1
              """,
              dealership,
              request.mode(),
              request.maxOpenLeads(),
              actor,
              Timestamp.from(clock.instant()));
          audit.record(
              AuditAction.SETTING_CHANGED,
              "CRM_ASSIGNMENT",
              dealership,
              null,
              "automatic lead assignment",
              Map.of(
                  "mode", before.mode() + " -> " + request.mode(),
                  "maxOpenLeads", before.maxOpenLeads() + " -> " + request.maxOpenLeads()));
        });
    if ("AUTO".equals(request.mode())) {
      dispatch(dealership);
    }
    return statusFor(dealership);
  }

  /** EP-LBC-013: assign waiting leads now. */
  public CrmDtos.AssignmentStatus runNow() {
    long dealership = currentDealership();
    if (!settings(dealership).auto()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Automatic assignment is off for this dealership");
    }
    dispatch(dealership);
    return statusFor(dealership);
  }

  // ---------------------------------------------------------------- the dispatcher

  /** One run for one dealership, in one transaction; returns how many leads were assigned. */
  int dispatch(long dealership) {
    Integer assigned =
        tx.execute(
            s -> {
              // Serialise runs per dealership; a concurrent run simply waits its turn.
              jdbc.query(
                  "SELECT pg_advisory_xact_lock(?, ?)",
                  rs -> {},
                  0x4C52, // "LR": lead routing
                  (int) dealership);
              Settings settings = settings(dealership);
              if (!settings.auto()) {
                return 0;
              }
              int count = assignWaiting(dealership, settings.maxOpenLeads());
              jdbc.update(
                  """
                  UPDATE crm_assignment_settings SET last_run_at = ?, last_run_assigned = ?
                  WHERE dealership_id = ?
                  """,
                  Timestamp.from(clock.instant()),
                  count,
                  dealership);
              return count;
            });
    return assigned == null ? 0 : assigned;
  }

  private int assignWaiting(long dealership, int maxOpen) {
    List<Waiting> waiting = waiting(dealership);
    if (waiting.isEmpty()) {
      return 0;
    }
    // Someone on leave today is skipped (ADR-110); they are not removed from the turn order.
    Set<Long> away = leave.onLeave(dealership);
    List<Long> eligible = eligible(dealership).stream().filter(id -> !away.contains(id)).toList();
    Map<Long, Integer> open = openCounts(dealership);
    Map<Integer, Map<Long, Instant>> turns = turns(dealership);
    Instant now = clock.instant();
    int count = 0;
    for (Waiting lead : waiting) {
      Map<Long, Instant> lastServed = turns.computeIfAbsent(lead.weight(), w -> new HashMap<>());
      Long next =
          eligible.stream()
              .filter(id -> open.getOrDefault(id, 0) < maxOpen)
              .min(
                  Comparator.<Long, Instant>comparing(
                          id -> lastServed.getOrDefault(id, Instant.EPOCH))
                      .thenComparing(id -> id))
              .orElse(null);
      if (next == null) {
        break; // Nobody eligible is left: the rest wait unassigned (Q-077).
      }
      int updated =
          jdbc.update(
              """
              UPDATE leads SET assigned_user_id = ?, updated_at = ?, version = version + 1
              WHERE id = ? AND dealership_id = ? AND assigned_user_id IS NULL
                AND won_at IS NULL AND lost_at IS NULL
              """,
              next,
              Timestamp.from(now),
              lead.id(),
              dealership);
      if (updated == 0) {
        continue; // Assigned or closed by someone else since the list was read.
      }
      activities.moveToNewOwner(dealership, lead.id(), null, next, now);
      jdbc.update(
          """
          INSERT INTO lead_assignments
              (dealership_id, lead_id, from_user_id, to_user_id, assignment_type, reason,
               actor_user_id, assigned_at, site_id)
          SELECT ?, l.id, NULL, ?, 'ROUND_ROBIN', ?, NULL, ?, l.site_id
          FROM leads l WHERE l.id = ? AND l.dealership_id = ?
          """,
          dealership,
          next,
          "Automatic, weight " + lead.weight(),
          Timestamp.from(now),
          lead.id(),
          dealership);
      jdbc.update(
          """
          INSERT INTO lead_routing_turns (dealership_id, weight, user_id, last_assigned_at)
          VALUES (?, ?, ?, ?)
          ON CONFLICT (dealership_id, weight, user_id)
              DO UPDATE SET last_assigned_at = EXCLUDED.last_assigned_at
          """,
          dealership,
          lead.weight(),
          next,
          Timestamp.from(now));
      audit.record(
          AuditAction.LEAD_AUTO_ASSIGNED,
          "LEAD",
          lead.id(),
          null,
          "automatic assignment",
          Map.of("to", String.valueOf(next), "weight", lead.weight()));
      // Strictly later than anyone served before, so the order holds within one run.
      lastServed.put(next, now.plusNanos(count + 1L));
      open.merge(next, 1, Integer::sum);
      count++;
    }
    return count;
  }

  // ---------------------------------------------------------------- reads

  private record Waiting(long id, int weight) {}

  private List<Waiting> waiting(long dealership) {
    return jdbc.query(
        """
        SELECT l.id, s.weight FROM leads l JOIN lead_sources s ON s.id = l.source_id
        WHERE l.dealership_id = ? AND l.assigned_user_id IS NULL
          AND l.won_at IS NULL AND l.lost_at IS NULL AND NOT l.sandbox
        ORDER BY s.weight DESC, l.created_at, l.id
        """,
        (rs, i) -> new Waiting(rs.getLong("id"), rs.getInt("weight")),
        dealership);
  }

  /** Works leads and does not distribute them: by capability, never by role name (ADR-103). */
  private List<Long> eligible(long dealership) {
    return staff.executives(dealership).stream().map(IdentityPort.StaffMember::id).toList();
  }

  private Map<Long, Integer> openCounts(long dealership) {
    Map<Long, Integer> out = new HashMap<>();
    jdbc.query(
        """
        SELECT assigned_user_id, count(*) AS n FROM leads
        WHERE dealership_id = ? AND assigned_user_id IS NOT NULL
          AND won_at IS NULL AND lost_at IS NULL AND NOT sandbox
        GROUP BY assigned_user_id
        """,
        rs -> {
          out.put(rs.getLong("assigned_user_id"), rs.getInt("n"));
        },
        dealership);
    return out;
  }

  private Map<Integer, Map<Long, Instant>> turns(long dealership) {
    Map<Integer, Map<Long, Instant>> out = new HashMap<>();
    jdbc.query(
        "SELECT weight, user_id, last_assigned_at FROM lead_routing_turns WHERE dealership_id = ?",
        rs -> {
          out.computeIfAbsent(rs.getInt("weight"), w -> new HashMap<>())
              .put(rs.getLong("user_id"), rs.getTimestamp("last_assigned_at").toInstant());
        },
        dealership);
    return out;
  }

  Settings settings(long dealership) {
    List<Settings> rows =
        jdbc.query(
            """
            SELECT mode, max_open_leads, version, last_run_at, last_run_assigned
            FROM crm_assignment_settings WHERE dealership_id = ?
            """,
            (rs, i) ->
                new Settings(
                    rs.getString("mode"),
                    rs.getInt("max_open_leads"),
                    rs.getLong("version"),
                    rs.getTimestamp("last_run_at") == null
                        ? null
                        : rs.getTimestamp("last_run_at").toInstant(),
                    (Integer) rs.getObject("last_run_assigned")),
            dealership);
    return rows.isEmpty() ? new Settings("MANUAL", DEFAULT_MAX_OPEN, 0, null, null) : rows.get(0);
  }

  private CrmDtos.AssignmentStatus statusFor(long dealership) {
    Settings settings = settings(dealership);
    int waiting = waiting(dealership).size();
    Map<Long, Integer> open = openCounts(dealership);
    List<Long> eligible = eligible(dealership);
    Set<Long> away = leave.onLeave(dealership);
    Map<Long, String> names = identity.displayNames(eligible, dealership);
    List<CrmDtos.AssignmentStaff> staff =
        eligible.stream()
            .map(
                id -> {
                  int n = open.getOrDefault(id, 0);
                  return new CrmDtos.AssignmentStaff(
                      id,
                      names.getOrDefault(id, "User " + id),
                      n,
                      n >= settings.maxOpenLeads(),
                      away.contains(id));
                })
            .sorted(Comparator.comparing(CrmDtos.AssignmentStaff::name))
            .toList();
    String reason = null;
    if (settings.auto() && waiting > 0) {
      reason =
          staff.isEmpty()
              ? "NOBODY_ELIGIBLE"
              : staff.stream().allMatch(s -> s.full() || s.onLeave())
                  ? (staff.stream().allMatch(CrmDtos.AssignmentStaff::onLeave)
                      ? "ALL_ON_LEAVE"
                      : "ALL_FULL")
                  : null;
    }
    boolean canConfigure =
        identity
            .currentUser()
            .map(u -> u.permissions().contains(Permissions.CRM_CONFIGURE))
            .orElse(false);
    return new CrmDtos.AssignmentStatus(
        settings.mode(),
        settings.maxOpenLeads(),
        settings.version(),
        (int) interval.toMinutes(),
        settings.lastRunAt() == null ? null : settings.lastRunAt().toString(),
        settings.lastRunAssigned(),
        waiting,
        reason,
        staff,
        canConfigure);
  }

  private long currentDealership() {
    return identity
        .currentUser()
        .map(IdentityPort.CurrentUser::dealershipId)
        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }

  private <T> T asDealership(long dealership, java.util.function.Supplier<T> work) {
    SecurityContext previous = SecurityContextHolder.getContext();
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        new UsernamePasswordAuthenticationToken(new RoutingPrincipal(dealership), null, List.of()));
    SecurityContextHolder.setContext(context);
    try {
      return work.get();
    } finally {
      SecurityContextHolder.setContext(previous);
    }
  }
}
