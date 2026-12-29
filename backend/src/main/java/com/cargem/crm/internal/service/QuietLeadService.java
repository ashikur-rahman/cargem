package com.cargem.crm.internal.service;

import com.cargem.crm.api.CrmDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nudges about leads that have gone quiet (ADR-150, ENG-R-19…27, Q-038, user 29 Dec 09:49). An open
 * lead with an owner, nothing booked ahead and nothing recorded on it for {@code after} (48 clock
 * hours) nudges its owner, and again after every further {@code after}. Once {@code missed} nudges
 * have passed with still nothing recorded, the people who assign leads see it too.
 *
 * <p>Worked out from the last thing recorded each time it is asked (ENG-R-25): no timer and no
 * stored flag. Only recording something ends it, never dismissing it (ENG-R-22), and nothing is
 * reassigned.
 */
@Service
public class QuietLeadService {

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final Clock clock;
  private final Duration after;
  private final int missed;

  public QuietLeadService(
      JdbcTemplate jdbc,
      IdentityPort identity,
      Clock clock,
      @Value("${cargem.crm.quiet-lead.after:PT48H}") Duration after,
      @Value("${cargem.crm.quiet-lead.missed-before-manager:2}") int missed) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.clock = clock;
    this.after = after;
    this.missed = missed;
  }

  /** EP-LBC-035: the caller's own quiet leads, quiet longest first. */
  @Transactional(readOnly = true)
  public List<CrmDtos.QuietLead> mine() {
    IdentityPort.CurrentUser me = me();
    return quiet(me.dealershipId(), me.id(), after);
  }

  /** EP-LBC-036: every lead of the dealership whose nudges were missed, quiet longest first. */
  @Transactional(readOnly = true)
  public List<CrmDtos.QuietLead> missedByTeam() {
    // The last missed nudge is missed when the next one would come.
    return quiet(me().dealershipId(), null, after.multipliedBy(missed + 1L));
  }

  private List<CrmDtos.QuietLead> quiet(long dealership, Long owner, Duration atLeast) {
    Instant now = clock.instant();
    Timestamp at = Timestamp.from(now);
    List<Row> rows =
        jdbc.query(
            "SELECT * FROM (SELECT l.public_id::text AS public_id, l.vehicle_vrm,"
                + " l.assigned_user_id, s.label AS stage_label,"
                + " COALESCE(NULLIF(TRIM(CONCAT(c.first_name, ' ', c.last_name)), ''),"
                + "   NULLIF(TRIM(CONCAT(l.intake_first_name, ' ', l.intake_last_name)), ''),"
                + "   c.email, c.mobile, l.vehicle_vrm, 'Unknown') AS lead_name,"
                + " GREATEST(l.created_at,"
                + "   (SELECT max(t.touched_at) FROM lead_source_touches t WHERE t.lead_id = l.id),"
                + "   (SELECT max(m.occurred_at) FROM lead_messages m WHERE m.lead_id = l.id"
                + "     AND m.send_status <> 'FAILED'),"
                // A booking counts when it is made, when it was due, and when it was dealt with.
                + "   (SELECT max(GREATEST(a.created_at, a.completed_at, a.arrived_at,"
                + "       CASE WHEN a.due_at <= ? THEN a.due_at END)) FROM crm_activities a"
                + "     WHERE a.lead_id = l.id AND a.status <> 'CANCELLED'),"
                + "   (SELECT max(h.entered_at) FROM lead_stage_history h WHERE h.lead_id = l.id"
                + "     AND h.actor_user_id IS NOT NULL),"
                + "   (SELECT max(r.recorded_at) FROM lead_reservations r WHERE r.lead_id = l.id),"
                // A new owner starts with the full time.
                + "   (SELECT max(g.assigned_at) FROM lead_assignments g WHERE g.lead_id = l.id"
                + "     AND g.to_user_id = l.assigned_user_id)) AS quiet_since"
                + " FROM leads l JOIN pipeline_stages s ON s.id = l.stage_id"
                + " LEFT JOIN customers c ON c.id = l.customer_id"
                + "   AND c.dealership_id = l.dealership_id"
                + " WHERE l.dealership_id = ? AND NOT l.sandbox AND l.board_hidden_at IS NULL"
                + " AND l.won_at IS NULL AND l.lost_at IS NULL AND l.assigned_user_id IS NOT NULL"
                + " AND (?::bigint IS NULL OR l.assigned_user_id = ?::bigint)"
                + " AND NOT EXISTS (SELECT 1 FROM crm_activities b WHERE b.lead_id = l.id"
                + "   AND b.status = 'OPEN' AND b.due_at > ?)"
                + ") d WHERE d.quiet_since <= ? ORDER BY d.quiet_since, d.public_id",
            (rs, i) ->
                new Row(
                    rs.getString("public_id"),
                    rs.getString("lead_name"),
                    rs.getString("vehicle_vrm"),
                    rs.getString("stage_label"),
                    rs.getLong("assigned_user_id"),
                    rs.getTimestamp("quiet_since").toInstant()),
            at,
            dealership,
            owner,
            owner,
            at,
            Timestamp.from(now.minus(atLeast)));
    Map<Long, String> names =
        rows.isEmpty()
            ? Map.of()
            : identity.displayNames(rows.stream().map(Row::owner).distinct().toList(), dealership);
    return rows.stream()
        .map(
            r -> {
              Duration quiet = Duration.between(r.since(), now);
              return new CrmDtos.QuietLead(
                  r.publicId(),
                  r.name(),
                  r.vrm(),
                  r.stageLabel(),
                  names.getOrDefault(r.owner(), "A former user"),
                  r.since(),
                  quiet.toHours(),
                  quiet.dividedBy(after));
            })
        .toList();
  }

  private IdentityPort.CurrentUser me() {
    return identity.currentUser().orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }

  private record Row(
      String publicId, String name, String vrm, String stageLabel, long owner, Instant since) {}
}
