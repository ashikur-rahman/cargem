package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.CrmDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.api.Permissions;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Follow-ups on a lead and the "My day" page (ADR-106, ACT-R-1…8, EP-ACT-001…005, EP-LBC-016).
 *
 * <p>Every query names the caller's dealership. Scope follows lead visibility: a salesperson works
 * only their own leads and their own follow-ups; someone with {@code crm.assign_lead} sees all of
 * them. Anything out of scope is a 404, so its existence is not disclosed.
 */
@Service
public class ActivityService {

  private static final ZoneId LONDON = ZoneId.of("Europe/London");

  private static final String SELECT =
      "SELECT a.id, l.public_id::text AS lead_public_id, l.vehicle_vrm,"
          + " COALESCE(NULLIF(TRIM(CONCAT(c.first_name, ' ', c.last_name)), ''),"
          + "   NULLIF(TRIM(CONCAT(l.intake_first_name, ' ', l.intake_last_name)), ''),"
          + "   c.email, c.mobile, l.vehicle_vrm, 'Unknown') AS lead_name,"
          + " t.code AS type_code, t.label AS type_label, a.subject, a.due_at,"
          + " a.reminder_lead_minutes, a.responsible_user_id,"
          + " TRIM(CONCAT(u.first_name, ' ', u.last_name)) AS responsible_name,"
          + " a.status, a.completed_at, a.outcome, a.cancel_reason, a.version"
          + " FROM crm_activities a"
          + " JOIN leads l ON l.id = a.lead_id AND l.dealership_id = a.dealership_id"
          + " LEFT JOIN customers c ON c.id = l.customer_id AND c.dealership_id = l.dealership_id"
          + " JOIN activity_types t ON t.id = a.type_id"
          + " JOIN users u ON u.id = a.responsible_user_id"
          + " WHERE a.dealership_id = ?";

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final Clock clock;

  public ActivityService(JdbcTemplate jdbc, IdentityPort identity, AuditPort audit, Clock clock) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.audit = audit;
    this.clock = clock;
  }

  // ---------- EP-ACT-001 ----------

  @Transactional(readOnly = true)
  public List<CrmDtos.ActivityItem> list(
      String leadPublicId, String status, Instant from, Instant to, Long userId) {
    IdentityPort.CurrentUser me = me();
    StringBuilder sql = new StringBuilder(SELECT);
    List<Object> args = new ArrayList<>(List.of(me.dealershipId()));
    if (leadPublicId != null && !leadPublicId.isBlank()) {
      long leadId = visibleLeadId(me, leadPublicId);
      sql.append(" AND a.lead_id = ?");
      args.add(leadId);
    } else if (!canSeeAll(me)) {
      sql.append(" AND a.responsible_user_id = ?");
      args.add(me.id());
    }
    if (userId != null) {
      if (!canSeeAll(me) && userId != me.id()) {
        throw new DomainException(ErrorCode.NOT_FOUND, "User not found");
      }
      sql.append(" AND a.responsible_user_id = ?");
      args.add(userId);
    }
    if (status != null && !status.isBlank()) {
      String s = status.trim().toUpperCase(java.util.Locale.ROOT);
      if (!List.of("OPEN", "COMPLETED", "CANCELLED").contains(s)) {
        throw new DomainException(ErrorCode.VALIDATION_FAILED, "status is not recognised");
      }
      sql.append(" AND a.status = ?");
      args.add(s);
    }
    if (from != null) {
      sql.append(" AND a.due_at >= ?");
      args.add(Timestamp.from(from));
    }
    if (to != null) {
      sql.append(" AND a.due_at < ?");
      args.add(Timestamp.from(to));
    }
    sql.append(" ORDER BY a.due_at, a.id LIMIT 500");
    Instant now = clock.instant();
    return jdbc.query(sql.toString(), (rs, i) -> item(rs, now), args.toArray());
  }

  @Transactional(readOnly = true)
  public CrmDtos.ActivityOptions options() {
    IdentityPort.CurrentUser me = me();
    List<CrmDtos.Option> types =
        jdbc.query(
            "SELECT code, label FROM activity_types WHERE is_active ORDER BY id",
            (rs, i) -> new CrmDtos.Option(rs.getString("code"), rs.getString("label")));
    List<CrmDtos.Assignee> responsible =
        canSeeAll(me)
            ? identity
                .staffWithPermission(me.dealershipId(), Permissions.CRM_MANAGE_ACTIVITY)
                .stream()
                .map(s -> new CrmDtos.Assignee(s.id(), s.name()))
                .toList()
            : List.of();
    return new CrmDtos.ActivityOptions(types, responsible);
  }

  // ---------- EP-ACT-002 ----------

  @Transactional
  public CrmDtos.ActivityItem schedule(CrmDtos.ScheduleActivityRequest request) {
    IdentityPort.CurrentUser me = me();
    long leadId = visibleLeadId(me, request.leadPublicId());
    Map<String, Object> type =
        jdbc
            .queryForList(
                "SELECT id, default_reminder_minutes FROM activity_types"
                    + " WHERE code = ? AND is_active",
                request.typeCode().trim().toUpperCase(java.util.Locale.ROOT))
            .stream()
            .findFirst()
            .orElseThrow(
                () ->
                    new DomainException(ErrorCode.VALIDATION_FAILED, "typeCode is not recognised"));
    long responsible = responsible(me, request.responsibleUserId());
    int reminder =
        request.reminderMinutes() != null
            ? request.reminderMinutes()
            : ((Number) type.get("default_reminder_minutes")).intValue();
    Instant now = clock.instant();
    Long id =
        jdbc.queryForObject(
            "INSERT INTO crm_activities (dealership_id, lead_id, type_id, subject, due_at,"
                + " reminder_lead_minutes, responsible_user_id, created_at, updated_at)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
            Long.class,
            me.dealershipId(),
            leadId,
            ((Number) type.get("id")).longValue(),
            request.subject().trim(),
            Timestamp.from(request.dueAt()),
            reminder,
            responsible,
            Timestamp.from(now),
            Timestamp.from(now));
    audit.record(
        AuditAction.ACTIVITY_SCHEDULED,
        "CRM_ACTIVITY",
        id,
        null,
        null,
        Map.of("leadId", leadId, "type", request.typeCode(), "responsibleUserId", responsible));
    return require(me, id);
  }

  // ---------- EP-ACT-003…005 ----------

  @Transactional
  public CrmDtos.ActivityItem update(long id, CrmDtos.UpdateActivityRequest request) {
    IdentityPort.CurrentUser me = me();
    CrmDtos.ActivityItem current = requireOpen(me, id);
    int rows =
        jdbc.update(
            "UPDATE crm_activities SET subject = ?, due_at = ?, reminder_lead_minutes = ?,"
                + " version = version + 1, updated_at = ?"
                + " WHERE id = ? AND dealership_id = ? AND version = ?",
            request.subject().trim(),
            Timestamp.from(request.dueAt()),
            request.reminderMinutes(),
            Timestamp.from(clock.instant()),
            id,
            me.dealershipId(),
            request.version());
    if (rows == 0) {
      throw new DomainException(ErrorCode.VERSION_CONFLICT);
    }
    audit.record(
        AuditAction.ACTIVITY_UPDATED,
        "CRM_ACTIVITY",
        id,
        null,
        null,
        Map.of("changed", true, "dueAtChanged", !current.dueAt().equals(request.dueAt())));
    return require(me, id);
  }

  @Transactional
  public CrmDtos.ActivityItem complete(long id, CrmDtos.CompleteActivityRequest request) {
    IdentityPort.CurrentUser me = me();
    requireOpen(me, id);
    String outcome =
        request == null || request.outcome() == null || request.outcome().isBlank()
            ? null
            : request.outcome().trim();
    jdbc.update(
        "UPDATE crm_activities SET status = 'COMPLETED', completed_at = ?, completed_by = ?,"
            + " outcome = ?, version = version + 1, updated_at = ?"
            + " WHERE id = ? AND dealership_id = ? AND status = 'OPEN'",
        Timestamp.from(clock.instant()),
        me.id(),
        outcome,
        Timestamp.from(clock.instant()),
        id,
        me.dealershipId());
    audit.record(
        AuditAction.ACTIVITY_COMPLETED,
        "CRM_ACTIVITY",
        id,
        null,
        null,
        outcome == null ? Map.of() : Map.of("changed", true));
    return require(me, id);
  }

  @Transactional
  public CrmDtos.ActivityItem cancel(long id, CrmDtos.CancelActivityRequest request) {
    IdentityPort.CurrentUser me = me();
    requireOpen(me, id);
    jdbc.update(
        "UPDATE crm_activities SET status = 'CANCELLED', cancel_reason = ?,"
            + " version = version + 1, updated_at = ?"
            + " WHERE id = ? AND dealership_id = ? AND status = 'OPEN'",
        request.reason().trim(),
        Timestamp.from(clock.instant()),
        id,
        me.dealershipId());
    // The reason is free text: recorded only as changed (AGENTS §6.5).
    audit.record(
        AuditAction.ACTIVITY_CANCELLED, "CRM_ACTIVITY", id, null, null, Map.of("changed", true));
    return require(me, id);
  }

  // ---------- EP-LBC-016 ----------

  @Transactional(readOnly = true)
  public CrmDtos.MyDay myDay(Long userId) {
    IdentityPort.CurrentUser me = me();
    long dealership = me.dealershipId();
    long who = me.id();
    if (userId != null && userId != me.id()) {
      if (!canSeeAll(me)) {
        throw new DomainException(ErrorCode.NOT_FOUND, "User not found");
      }
      who = userId;
    }
    String name =
        jdbc
            .queryForList(
                "SELECT TRIM(CONCAT(u.first_name, ' ', u.last_name)) FROM users u"
                    + " JOIN dealership_memberships m ON m.user_id = u.id"
                    + " WHERE u.id = ? AND m.dealership_id = ?",
                String.class,
                who,
                dealership)
            .stream()
            .findFirst()
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "User not found"));

    Instant now = clock.instant();
    LocalDate today = LocalDate.now(clock.withZone(LONDON));
    Instant startOfDay = today.atStartOfDay(LONDON).toInstant();
    Instant endOfDay = today.plusDays(1).atStartOfDay(LONDON).toInstant();
    Instant weekAhead = today.plusDays(8).atStartOfDay(LONDON).toInstant();

    String openLead =
        " FROM leads l WHERE l.dealership_id = ? AND l.assigned_user_id = ?"
            + " AND l.won_at IS NULL AND l.lost_at IS NULL AND NOT l.sandbox";
    long openLeads = jdbc.queryForObject("SELECT count(*)" + openLead, Long.class, dealership, who);
    long newToday =
        jdbc.queryForObject(
            "SELECT count(*) FROM lead_assignments WHERE dealership_id = ? AND to_user_id = ?"
                + " AND assigned_at >= ? AND assigned_at < ?",
            Long.class,
            dealership,
            who,
            Timestamp.from(startOfDay),
            Timestamp.from(endOfDay));
    List<CrmDtos.StageCount> byStage =
        jdbc.query(
            "SELECT s.code, s.label, count(l.id) AS n FROM pipeline_stages s"
                + " LEFT JOIN leads l ON l.stage_id = s.id AND l.dealership_id = s.dealership_id"
                + "   AND l.assigned_user_id = ? AND l.won_at IS NULL AND l.lost_at IS NULL"
                + "   AND NOT l.sandbox"
                + " WHERE s.dealership_id = ? AND s.board = 'LEAD' AND s.is_active"
                + "   AND NOT s.is_terminal"
                + " GROUP BY s.id, s.code, s.label, s.position ORDER BY s.position",
            (rs, i) ->
                new CrmDtos.StageCount(
                    rs.getString("code"), rs.getString("label"), rs.getLong("n")),
            who,
            dealership);

    List<CrmDtos.ActivityItem> soon =
        jdbc.query(
            SELECT
                + " AND a.responsible_user_id = ? AND a.status = 'OPEN' AND a.due_at < ?"
                + " ORDER BY a.due_at, a.id LIMIT 500",
            (rs, i) -> item(rs, now),
            dealership,
            who,
            Timestamp.from(weekAhead));
    List<CrmDtos.ActivityItem> overdueAndToday = new ArrayList<>();
    List<CrmDtos.ActivityItem> upcoming = new ArrayList<>();
    long overdue = 0;
    long dueToday = 0;
    for (CrmDtos.ActivityItem a : soon) {
      if (a.overdue()) {
        overdue++;
        overdueAndToday.add(a);
      } else if (a.dueAt().isBefore(endOfDay)) {
        dueToday++;
        overdueAndToday.add(a);
      } else {
        upcoming.add(a);
      }
    }
    return new CrmDtos.MyDay(
        who, name, openLeads, newToday, overdue, dueToday, byStage, overdueAndToday, upcoming);
  }

  // ---------- helpers ----------

  private CrmDtos.ActivityItem item(ResultSet rs, Instant now) throws SQLException {
    Instant due = rs.getTimestamp("due_at").toInstant();
    int reminder = rs.getInt("reminder_lead_minutes");
    String status = rs.getString("status");
    Timestamp completed = rs.getTimestamp("completed_at");
    return new CrmDtos.ActivityItem(
        rs.getLong("id"),
        rs.getString("lead_public_id"),
        rs.getString("lead_name"),
        rs.getString("vehicle_vrm"),
        rs.getString("type_code"),
        rs.getString("type_label"),
        rs.getString("subject"),
        due,
        reminder,
        due.minus(Duration.ofMinutes(reminder)),
        rs.getLong("responsible_user_id"),
        rs.getString("responsible_name"),
        status,
        "OPEN".equals(status) && due.isBefore(now),
        completed == null ? null : completed.toInstant(),
        rs.getString("outcome"),
        rs.getString("cancel_reason"),
        rs.getLong("version"));
  }

  private CrmDtos.ActivityItem require(IdentityPort.CurrentUser me, long id) {
    StringBuilder sql = new StringBuilder(SELECT).append(" AND a.id = ?");
    List<Object> args = new ArrayList<>(List.of(me.dealershipId(), id));
    if (!canSeeAll(me)) {
      sql.append(" AND a.responsible_user_id = ?");
      args.add(me.id());
    }
    Instant now = clock.instant();
    return jdbc.query(sql.toString(), (rs, i) -> item(rs, now), args.toArray()).stream()
        .findFirst()
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Follow-up not found"));
  }

  private CrmDtos.ActivityItem requireOpen(IdentityPort.CurrentUser me, long id) {
    CrmDtos.ActivityItem item = require(me, id);
    if (!"OPEN".equals(item.status())) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This follow-up is already " + item.status().toLowerCase());
    }
    return item;
  }

  /** The lead's id when the caller may see it; otherwise 404 (LeadService's rule). */
  private long visibleLeadId(IdentityPort.CurrentUser me, String publicId) {
    UUID id;
    try {
      id = UUID.fromString(publicId);
    } catch (IllegalArgumentException e) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Lead not found");
    }
    String sql = "SELECT id FROM leads WHERE dealership_id = ? AND public_id = ?";
    List<Long> ids =
        canSeeAll(me)
            ? jdbc.queryForList(sql, Long.class, me.dealershipId(), id)
            : jdbc.queryForList(
                sql + " AND assigned_user_id = ?", Long.class, me.dealershipId(), id, me.id());
    if (ids.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Lead not found");
    }
    return ids.get(0);
  }

  private long responsible(IdentityPort.CurrentUser me, Long requested) {
    if (requested == null || requested == me.id()) {
      return me.id();
    }
    if (!canSeeAll(me)) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "You can only schedule follow-ups for yourself");
    }
    boolean eligible =
        identity.staffWithPermission(me.dealershipId(), Permissions.CRM_MANAGE_ACTIVITY).stream()
            .anyMatch(s -> s.id() == requested);
    if (!eligible) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "That person cannot be given follow-ups");
    }
    return requested;
  }

  private static boolean canSeeAll(IdentityPort.CurrentUser me) {
    return me.permissions().contains(Permissions.CRM_ASSIGN_LEAD);
  }

  /**
   * The earliest open follow-up of each lead, for the board cards (client 17 Dec). Leads without
   * one are absent from the map.
   */
  @Transactional(readOnly = true)
  public Map<Long, Instant> nextDueByLead(java.util.Collection<Long> leadIds) {
    if (leadIds.isEmpty()) {
      return Map.of();
    }
    List<Object> args = new ArrayList<>(List.of(me().dealershipId()));
    args.addAll(leadIds);
    String marks = String.join(",", java.util.Collections.nCopies(leadIds.size(), "?"));
    Map<Long, Instant> due = new java.util.HashMap<>();
    jdbc.query(
        "SELECT lead_id, MIN(due_at) AS next_due FROM crm_activities"
            + " WHERE dealership_id = ? AND status = 'OPEN' AND lead_id IN ("
            + marks
            + ") GROUP BY lead_id",
        rs -> {
          due.put(rs.getLong("lead_id"), rs.getTimestamp("next_due").toInstant());
        },
        args.toArray());
    return due;
  }

  private IdentityPort.CurrentUser me() {
    return identity.currentUser().orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }
}
