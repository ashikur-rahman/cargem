package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The 48-hour lead review (ADR-118, MD-07, EP-LBC-021/022).
 *
 * <p>A lead is <em>due for review</em> when it is open, has an assignee, has been with that
 * assignee for {@link #REVIEW_AFTER} or more, has never reached the Reserved / Deposit stage or a
 * later one, and nobody has reviewed it since it was given to that assignee. Due is computed on
 * read: there is no timer and no stored flag, and nothing is ever reassigned automatically. The
 * people who assign leads ({@code crm.assign_lead}) see the list; a review is recorded, audited,
 * and lasts until the lead is given to someone else.
 */
@Service
public class LeadReviewService {

  /** Clock hours, not business hours (ADR-118; the meeting gave 48 hours without qualification). */
  static final Duration REVIEW_AFTER = Duration.ofHours(48);

  /** The stage that counts as "a reservation or deposit secured" (meeting §9.3). */
  static final String QUALIFYING_STAGE = "RESERVED_DEPOSIT";

  /** When the current assignee got the lead: their latest hand-off, else the lead's creation. */
  private static final String HELD_SINCE =
      "COALESCE((SELECT max(a.assigned_at) FROM lead_assignments a"
          + " WHERE a.lead_id = l.id AND a.dealership_id = l.dealership_id"
          + " AND a.to_user_id = l.assigned_user_id), l.created_at)";

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final Clock clock;

  public LeadReviewService(JdbcTemplate jdbc, IdentityPort identity, AuditPort audit, Clock clock) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.audit = audit;
    this.clock = clock;
  }

  /** EP-LBC-021: the leads due for review in the caller's dealership, longest held first. */
  @Transactional(readOnly = true)
  public List<CrmDtos.ReviewDueItem> due() {
    return dueIn(currentUser().dealershipId());
  }

  /** The same list for one dealership, for the morning email (ADR-150). */
  @Transactional(readOnly = true)
  public List<CrmDtos.ReviewDueItem> dueIn(long dealership) {
    Instant now = clock.instant();
    Instant cutoff = now.minus(REVIEW_AFTER);
    Map<Long, String> sites = identity.siteNames(dealership);
    List<Row> rows =
        jdbc.query(
            "SELECT * FROM (SELECT l.public_id::text AS public_id, l.vehicle_vrm, l.assigned_user_id,"
                + " l.site_id, s.label AS stage_label,"
                + " COALESCE(NULLIF(TRIM(CONCAT(c.first_name, ' ', c.last_name)), ''),"
                + "   NULLIF(TRIM(CONCAT(l.intake_first_name, ' ', l.intake_last_name)), ''),"
                + "   c.email, c.mobile, l.vehicle_vrm, 'Unknown') AS lead_name,"
                + " src.code AS source_code, "
                + HELD_SINCE
                + " AS held_since"
                + " FROM leads l"
                + " JOIN pipeline_stages s ON s.id = l.stage_id"
                + " JOIN lead_sources src ON src.id = l.source_id"
                + " LEFT JOIN customers c ON c.id = l.customer_id AND c.dealership_id = l.dealership_id"
                + " WHERE l.dealership_id = ? AND l.sandbox = false"
                + " AND l.won_at IS NULL AND l.lost_at IS NULL AND l.assigned_user_id IS NOT NULL"
                + " AND NOT EXISTS ("
                + reachedQualifying()
                + ")"
                + ") d WHERE d.held_since <= ?"
                + " AND NOT EXISTS (SELECT 1 FROM lead_reviews r JOIN leads l2 ON l2.id = r.lead_id"
                + "   WHERE l2.public_id::text = d.public_id AND r.dealership_id = ?"
                + "   AND r.assigned_to = d.assigned_user_id AND r.assigned_at >= d.held_since)"
                + " ORDER BY d.held_since ASC",
            (rs, i) ->
                new Row(
                    rs.getString("public_id"),
                    rs.getString("lead_name"),
                    rs.getString("vehicle_vrm"),
                    rs.getString("source_code"),
                    rs.getString("stage_label"),
                    rs.getLong("assigned_user_id"),
                    rs.getLong("site_id"),
                    rs.getTimestamp("held_since").toInstant()),
            dealership,
            Timestamp.from(cutoff),
            dealership);
    Map<Long, String> names =
        identity.displayNames(rows.stream().map(Row::assignee).distinct().toList(), dealership);
    return rows.stream()
        .map(
            r ->
                new CrmDtos.ReviewDueItem(
                    r.publicId(),
                    r.name(),
                    r.vrm(),
                    r.sourceCode(),
                    r.stageLabel(),
                    r.assignee(),
                    names.getOrDefault(r.assignee(), "A former user"),
                    sites.get(r.siteId()),
                    r.heldSince(),
                    Duration.between(r.heldSince(), now).toHours()))
        .toList();
  }

  /**
   * EP-LBC-022: a manager records that they reviewed a due lead. The review covers the current
   * assignment; reassigning the lead is a separate, deliberate action (EP-LBC-005).
   */
  @Transactional
  public void review(String leadPublicId, String note) {
    IdentityPort.CurrentUser actor = currentUser();
    long dealership = actor.dealershipId();
    List<Map<String, Object>> found =
        jdbc.queryForList(
            "SELECT l.id, l.assigned_user_id, "
                + HELD_SINCE
                + " AS held_since FROM leads l"
                + " WHERE l.public_id::text = ? AND l.dealership_id = ? AND l.sandbox = false"
                + " FOR UPDATE OF l",
            leadPublicId,
            dealership);
    if (found.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Lead not found");
    }
    Map<String, Object> lead = found.get(0);
    if (lead.get("assigned_user_id") == null) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "This lead has nobody to review");
    }
    String trimmed = note == null || note.isBlank() ? null : note.trim();
    if (trimmed != null && trimmed.length() > 500) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "The note is longer than 500 characters");
    }
    long leadId = ((Number) lead.get("id")).longValue();
    jdbc.update(
        "INSERT INTO lead_reviews (dealership_id, lead_id, assigned_to, assigned_at, reviewed_by,"
            + " reviewed_at, note) VALUES (?, ?, ?, ?, ?, ?, ?)",
        dealership,
        leadId,
        ((Number) lead.get("assigned_user_id")).longValue(),
        lead.get("held_since"),
        actor.id(),
        Timestamp.from(clock.instant()),
        trimmed);
    // The note is free text: recorded as changed only (AGENTS §6.5).
    audit.record(
        AuditAction.LEAD_REVIEWED,
        "LEAD",
        leadId,
        null,
        "48-hour review",
        trimmed == null
            ? Map.<String, Object>of()
            : Map.<String, Object>of("note", Map.of("changed", true)));
  }

  private static String reachedQualifying() {
    return "SELECT 1 FROM pipeline_stages q JOIN pipeline_stages cur ON cur.id = l.stage_id"
        + " WHERE q.dealership_id = l.dealership_id AND q.board = 'LEAD' AND q.code = '"
        + QUALIFYING_STAGE
        + "' AND (cur.position >= q.position OR EXISTS (SELECT 1 FROM lead_stage_history h"
        + "   JOIN pipeline_stages hs ON hs.id = h.to_stage_id"
        + "   WHERE h.lead_id = l.id AND hs.position >= q.position AND hs.board = 'LEAD'))";
  }

  private IdentityPort.CurrentUser currentUser() {
    return identity.currentUser().orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }

  private record Row(
      String publicId,
      String name,
      String vrm,
      String sourceCode,
      String stageLabel,
      long assignee,
      long siteId,
      Instant heldSince) {}
}
