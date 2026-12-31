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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Follow-ups on a lead, Schedule and the shared diary, and the "My day" page (ADR-106, ADR-137,
 * ACT-R-1…8, EP-ACT-001…010, EP-LBC-016).
 *
 * <p>Every query names the caller's dealership. Scope follows lead visibility: a salesperson works
 * only their own leads and their own bookings; someone with {@code crm.assign_lead} or {@code
 * diary.use} sees all of them. Anything out of scope is a 404, so its existence is not disclosed.
 *
 * <p>Schedule (ADR-137) is not a second booking store: a meeting, test drive, follow-up call,
 * vehicle handover or task is one {@code crm_activities} row. A booking belongs to a lead, or to a
 * customer who has no open lead; reception marks the customer arrived for the types where the
 * customer comes in, and the person the booking is with sees the alert.
 */
@Service
public class ActivityService {

  private static final ZoneId LONDON = ZoneId.of("Europe/London");

  /** How long an unacknowledged arrival stays on the alert (ADR-137). */
  private static final Duration ARRIVAL_WINDOW = Duration.ofHours(12);

  /** The longest diary window one request may read. */
  private static final Duration DIARY_MAX = Duration.ofDays(62);

  private static final String TASK = "TASK";

  /** A task from the system rings at once and is overdue after this long (ADR-163). */
  private static final Duration REMIND_FOR = Duration.ofHours(1);

  /** A booking without an end time is taken to last this long when looking for clashes. */
  private static final Duration DEFAULT_LENGTH = Duration.ofHours(1);

  private static final String SELECT =
      "SELECT a.id, l.public_id::text AS lead_public_id,"
          + " COALESCE(a.vehicle_registration, l.vehicle_vrm) AS vehicle_vrm,"
          + " COALESCE(NULLIF(TRIM(CONCAT(c.first_name, ' ', c.last_name)), ''),"
          + "   NULLIF(TRIM(CONCAT(l.intake_first_name, ' ', l.intake_last_name)), ''),"
          + "   c.email, c.mobile, l.vehicle_vrm, 'Unknown') AS lead_name,"
          + " t.code AS type_code, t.label AS type_label, t.on_premises, a.subject, a.due_at,"
          + " a.ends_at, a.description, a.vehicle_description,"
          + " a.reminder_lead_minutes, a.responsible_user_id,"
          + " TRIM(CONCAT(u.first_name, ' ', u.last_name)) AS responsible_name,"
          + " a.status, a.completed_at, a.outcome, a.cancel_reason, a.version,"
          + " c.public_id::text AS customer_public_id, a.arrived_at,"
          + " NULLIF(TRIM(CONCAT(ua.first_name, ' ', ua.last_name)), '') AS arrived_by_name,"
          + " NULLIF(TRIM(CONCAT(uc.first_name, ' ', uc.last_name)), '') AS created_by_name"
          + " FROM crm_activities a"
          + " LEFT JOIN leads l ON l.id = a.lead_id AND l.dealership_id = a.dealership_id"
          + " LEFT JOIN customers c ON c.id = COALESCE(a.customer_id, l.customer_id)"
          + "   AND c.dealership_id = a.dealership_id"
          + " JOIN activity_types t ON t.id = a.type_id"
          + " JOIN users u ON u.id = a.responsible_user_id"
          + " LEFT JOIN users ua ON ua.id = a.arrived_by"
          + " LEFT JOIN users uc ON uc.id = a.created_by"
          + " WHERE a.dealership_id = ?";

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final Clock clock;
  private final Duration viewingGap;

  public ActivityService(
      JdbcTemplate jdbc,
      IdentityPort identity,
      AuditPort audit,
      Clock clock,
      @org.springframework.beans.factory.annotation.Value("${cargem.crm.viewing-gap:PT48H}")
          Duration viewingGap) {
    this.viewingGap = viewingGap;
    this.jdbc = jdbc;
    this.identity = identity;
    this.audit = audit;
    this.clock = clock;
  }

  // ---------- EP-ACT-001 ----------

  @Transactional(readOnly = true)
  public List<CrmDtos.ActivityItem> list(
      String leadPublicId, String status, Instant from, Instant to, Long userId) {
    return list(leadPublicId, null, status, from, to, userId);
  }

  @Transactional(readOnly = true)
  public List<CrmDtos.ActivityItem> list(
      String leadPublicId,
      String customerPublicId,
      String status,
      Instant from,
      Instant to,
      Long userId) {
    IdentityPort.CurrentUser me = me();
    StringBuilder sql = new StringBuilder(SELECT);
    List<Object> args = new ArrayList<>(List.of(me.dealershipId()));
    if (leadPublicId != null && !leadPublicId.isBlank()) {
      long leadId = visibleLeadId(me, leadPublicId);
      sql.append(" AND a.lead_id = ?");
      args.add(leadId);
    } else if (customerPublicId != null && !customerPublicId.isBlank()) {
      long customerId = customerId(me, customerPublicId);
      sql.append(" AND COALESCE(a.customer_id, l.customer_id) = ?");
      args.add(customerId);
      if (!canSeeAll(me)) {
        sql.append(" AND a.responsible_user_id = ?");
        args.add(me.id());
      }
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
      String s = status.trim().toUpperCase(Locale.ROOT);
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
    List<CrmDtos.Option> types = new ArrayList<>();
    List<String> onPremises = new ArrayList<>();
    jdbc.query(
        "SELECT code, label, on_premises FROM activity_types WHERE is_active ORDER BY id",
        rs -> {
          types.add(new CrmDtos.Option(rs.getString("code"), rs.getString("label")));
          if (rs.getBoolean("on_premises")) {
            onPremises.add(rs.getString("code"));
          }
        });
    List<CrmDtos.Assignee> responsible =
        canBookForOthers(me)
            ? bookableStaff(me).stream().map(s -> new CrmDtos.Assignee(s.id(), s.name())).toList()
            : List.of();
    return new CrmDtos.ActivityOptions(types, responsible, onPremises);
  }

  // ---------- EP-ACT-002 ----------

  @Transactional
  public CrmDtos.ActivityItem schedule(CrmDtos.ScheduleActivityRequest request) {
    IdentityPort.CurrentUser me = me();
    Map<String, Object> type = type(request.typeCode());

    Long leadId;
    Long customerId = null;
    if (request.leadPublicId() != null && !request.leadPublicId().isBlank()) {
      leadId = visibleLeadId(me, request.leadPublicId());
    } else if (request.customerPublicId() != null && !request.customerPublicId().isBlank()) {
      long customer = customerId(me, request.customerPublicId());
      // ADR-135: a customer has at most one open lead; a booking on the customer goes onto it.
      String sql =
          "SELECT id FROM leads WHERE dealership_id = ? AND customer_id = ?"
              + " AND won_at IS NULL AND lost_at IS NULL AND NOT sandbox";
      List<Long> open =
          canSeeAll(me)
              ? jdbc.queryForList(
                  sql + " ORDER BY created_at DESC LIMIT 1",
                  Long.class,
                  me.dealershipId(),
                  customer)
              : jdbc.queryForList(
                  sql + " AND assigned_user_id = ? ORDER BY created_at DESC LIMIT 1",
                  Long.class,
                  me.dealershipId(),
                  customer,
                  me.id());
      if (open.isEmpty() && !canSeeAll(me)) {
        throw new DomainException(ErrorCode.NOT_FOUND, "Customer not found");
      }
      leadId = open.isEmpty() ? null : open.get(0);
      if (leadId == null) {
        customerId = customer;
      }
    } else {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Choose a lead or a customer");
    }

    BookedFor who =
        leadId == null ? new BookedFor(null, customerId, null, null) : bookedFor(leadId);
    return book(me, type, who, responsible(me, request.responsibleUserId(), who.owner()), request);
  }

  /**
   * ADR-145: the viewing or handover a stage move books, in the move's own transaction: the same
   * row Schedule makes, on the lead and its car. It is with the salesperson who has the lead, or
   * with whoever moves it when nobody has it or its salesperson can no longer be booked. The person
   * moving the lead chooses nobody, so {@code diary.book_for_others} (ADR-140) is not asked for.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public CrmDtos.ActivityItem bookForStage(
      long leadId, String typeCode, Instant dueAt, Instant endsAt) {
    IdentityPort.CurrentUser me = me();
    BookedFor who = bookedFor(leadId);
    Long owner = who.owner();
    boolean withOwner =
        owner != null && bookableStaff(me).stream().anyMatch(s -> s.id() == owner.longValue());
    return book(
        me,
        type(typeCode),
        who,
        withOwner ? owner : me.id(),
        new CrmDtos.ScheduleActivityRequest(
            null, null, typeCode, null, dueAt, endsAt, null, null, null, null, null));
  }

  /**
   * ADR-163: a task the system gives a lead's salesperson: in their bell at once, due in an hour.
   * Needs nobody signed in.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void remind(long dealership, long leadId, long responsible, String subject, Instant now) {
    jdbc.queryForList(
            "INSERT INTO crm_activities (dealership_id, lead_id, customer_id, type_id, subject,"
                + " due_at, reminder_lead_minutes, responsible_user_id, created_at, updated_at)"
                + " SELECT l.dealership_id, l.id, l.customer_id, t.id, ?, ?, ?, ?, ?, ?"
                + " FROM leads l CROSS JOIN activity_types t"
                + " WHERE l.id = ? AND l.dealership_id = ? AND t.code = ? RETURNING id",
            Long.class,
            subject,
            Timestamp.from(now.plus(REMIND_FOR)),
            REMIND_FOR.toMinutes(),
            responsible,
            Timestamp.from(now),
            Timestamp.from(now),
            leadId,
            dealership,
            TASK)
        .forEach(
            id ->
                audit.record(
                    AuditAction.ACTIVITY_SCHEDULED,
                    "CRM_ACTIVITY",
                    id,
                    null,
                    null,
                    Map.of("leadId", leadId, "type", TASK, "responsibleUserId", responsible)));
  }

  /**
   * ADR-145: the lead's first booking of this type from this moment on that was not cancelled, if
   * it has one.
   */
  @Transactional(readOnly = true)
  public Optional<CrmDtos.BookedItem> bookedFrom(
      long dealershipId, long leadId, String typeCode, Instant from) {
    return jdbc
        .query(
            "SELECT a.due_at, a.ends_at,"
                + " NULLIF(TRIM(CONCAT(u.first_name, ' ', u.last_name)), '') AS name"
                + " FROM crm_activities a JOIN activity_types t ON t.id = a.type_id"
                + " JOIN users u ON u.id = a.responsible_user_id"
                + " WHERE a.dealership_id = ? AND a.lead_id = ? AND t.code = ?"
                + " AND a.status <> 'CANCELLED' AND a.due_at >= ?"
                + " ORDER BY a.due_at, a.id LIMIT 1",
            (rs, i) ->
                new CrmDtos.BookedItem(
                    rs.getTimestamp("due_at").toInstant(),
                    instant(rs.getTimestamp("ends_at")),
                    rs.getString("name")),
            dealershipId,
            leadId,
            typeCode,
            Timestamp.from(from))
        .stream()
        .findFirst();
  }

  /** Whom a booking is for: a lead with its customer, car and salesperson, or only a customer. */
  private record BookedFor(Long leadId, Long customerId, String vrm, Long owner) {}

  private BookedFor bookedFor(long leadId) {
    return jdbc.queryForObject(
        "SELECT customer_id, vehicle_vrm, assigned_user_id FROM leads WHERE id = ?",
        (rs, i) ->
            new BookedFor(
                leadId,
                rs.getObject("customer_id", Long.class),
                rs.getString("vehicle_vrm"),
                rs.getObject("assigned_user_id", Long.class)),
        leadId);
  }

  private Map<String, Object> type(String code) {
    return jdbc
        .queryForList(
            "SELECT id, label, default_reminder_minutes FROM activity_types"
                + " WHERE code = ? AND is_active",
            code.trim().toUpperCase(Locale.ROOT))
        .stream()
        .findFirst()
        .orElseThrow(
            () -> new DomainException(ErrorCode.VALIDATION_FAILED, "typeCode is not recognised"));
  }

  /** The one place a booking is written: from Schedule, the diary, or a stage move. */
  private CrmDtos.ActivityItem book(
      IdentityPort.CurrentUser me,
      Map<String, Object> type,
      BookedFor who,
      long responsible,
      CrmDtos.ScheduleActivityRequest request) {
    if (request.endsAt() != null && !request.endsAt().isAfter(request.dueAt())) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "The end must be after the start");
    }
    int reminder =
        request.reminderMinutes() != null
            ? request.reminderMinutes()
            : ((Number) type.get("default_reminder_minutes")).intValue();
    String subject =
        request.subject() == null || request.subject().isBlank()
            ? (String) type.get("label")
            : request.subject().trim();
    String vrm = normaliseVrm(request.vehicleRegistration());
    if (vrm == null) {
      vrm = who.vrm();
    }
    Instant now = clock.instant();
    Long id =
        jdbc.queryForObject(
            "INSERT INTO crm_activities (dealership_id, lead_id, customer_id, type_id, subject,"
                + " due_at, ends_at, description, vehicle_registration, vehicle_description,"
                + " reminder_lead_minutes, responsible_user_id, created_by, created_at, updated_at)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
            Long.class,
            me.dealershipId(),
            who.leadId(),
            who.customerId(),
            ((Number) type.get("id")).longValue(),
            subject,
            Timestamp.from(request.dueAt()),
            request.endsAt() == null ? null : Timestamp.from(request.endsAt()),
            blankToNull(request.description()),
            vrm,
            blankToNull(request.vehicleDescription()),
            reminder,
            responsible,
            me.id(),
            Timestamp.from(now),
            Timestamp.from(now));
    Map<String, Object> changes = new LinkedHashMap<>();
    changes.put("leadId", who.leadId());
    changes.put("customerId", who.customerId());
    changes.put("type", request.typeCode());
    changes.put("responsibleUserId", responsible);
    audit.record(AuditAction.ACTIVITY_SCHEDULED, "CRM_ACTIVITY", id, null, null, changes);
    return require(me, id);
  }

  // ---------- EP-ACT-003…005 ----------

  @Transactional
  public CrmDtos.ActivityItem update(long id, CrmDtos.UpdateActivityRequest request) {
    IdentityPort.CurrentUser me = me();
    CrmDtos.ActivityItem current = requireOpen(me, id);
    String reason =
        request.reason() == null || request.reason().isBlank() ? null : request.reason().trim();
    // ADR-139 (client 24 Dec): a vehicle handover is edited only with a reason, and every edit is
    // kept.
    if (reason == null && "HANDOVER".equals(current.typeCode())) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "Give a reason for changing this handover");
    }
    Map<String, Object> before =
        jdbc.queryForMap(
            "SELECT due_at, ends_at, vehicle_registration, subject, description FROM crm_activities"
                + " WHERE id = ? AND dealership_id = ?",
            id,
            me.dealershipId());
    String description =
        request.description() == null
            ? (String) before.get("description")
            : request.description().isBlank() ? null : request.description().trim();
    String vehicle =
        request.vehicleRegistration() == null
            ? (String) before.get("vehicle_registration")
            : normaliseVrm(request.vehicleRegistration());
    Instant endsAt = request.endsAt();
    if (endsAt == null && current.endsAt() != null) {
      // Moving a booking keeps its length.
      endsAt = request.dueAt().plus(Duration.between(current.dueAt(), current.endsAt()));
    }
    if (endsAt != null && !endsAt.isAfter(request.dueAt())) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "The end must be after the start");
    }
    int rows =
        jdbc.update(
            "UPDATE crm_activities SET subject = ?, due_at = ?, ends_at = ?,"
                + " reminder_lead_minutes = ?, description = ?, vehicle_registration = ?,"
                + " version = version + 1, updated_at = ?"
                + " WHERE id = ? AND dealership_id = ? AND version = ?",
            request.subject().trim(),
            Timestamp.from(request.dueAt()),
            endsAt == null ? null : Timestamp.from(endsAt),
            request.reminderMinutes(),
            description,
            vehicle,
            Timestamp.from(clock.instant()),
            id,
            me.dealershipId(),
            request.version());
    if (rows == 0) {
      throw new DomainException(ErrorCode.VERSION_CONFLICT);
    }
    if (reason != null) {
      jdbc.update(
          "INSERT INTO crm_activity_edits (dealership_id, activity_id, edited_by, edited_at, reason,"
              + " old_due_at, new_due_at, old_ends_at, new_ends_at, old_vehicle_registration,"
              + " new_vehicle_registration, old_subject, new_subject, old_description,"
              + " new_description) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
          me.dealershipId(),
          id,
          me.id(),
          Timestamp.from(clock.instant()),
          reason,
          before.get("due_at"),
          Timestamp.from(request.dueAt()),
          before.get("ends_at"),
          endsAt == null ? null : Timestamp.from(endsAt),
          before.get("vehicle_registration"),
          vehicle,
          before.get("subject"),
          request.subject().trim(),
          before.get("description"),
          description);
    }
    audit.record(
        AuditAction.ACTIVITY_UPDATED,
        "CRM_ACTIVITY",
        id,
        null,
        null,
        Map.of(
            "changed",
            true,
            "dueAtChanged",
            !current.dueAt().equals(request.dueAt()),
            "reasonGiven",
            reason != null));
    return require(me, id);
  }

  /**
   * EP-ACT-012 (ADR-139): the recorded edits of a booking the caller may see, newest first: who,
   * when, why, and what changed.
   */
  @Transactional(readOnly = true)
  public List<CrmDtos.ActivityEdit> edits(long id) {
    IdentityPort.CurrentUser me = me();
    require(me, id);
    return jdbc.query(
        "SELECT e.edited_at, NULLIF(TRIM(CONCAT(u.first_name, ' ', u.last_name)), '') AS name,"
            + " e.reason, e.old_due_at, e.new_due_at, e.old_ends_at, e.new_ends_at,"
            + " e.old_vehicle_registration, e.new_vehicle_registration, e.old_subject,"
            + " e.new_subject, e.old_description IS DISTINCT FROM e.new_description AS notes"
            + " FROM crm_activity_edits e LEFT JOIN users u ON u.id = e.edited_by"
            + " WHERE e.dealership_id = ? AND e.activity_id = ?"
            + " ORDER BY e.edited_at DESC, e.id DESC",
        (rs, i) ->
            new CrmDtos.ActivityEdit(
                rs.getTimestamp("edited_at").toInstant(),
                rs.getString("name"),
                rs.getString("reason"),
                rs.getTimestamp("old_due_at").toInstant(),
                rs.getTimestamp("new_due_at").toInstant(),
                instant(rs.getTimestamp("old_ends_at")),
                instant(rs.getTimestamp("new_ends_at")),
                rs.getString("old_vehicle_registration"),
                rs.getString("new_vehicle_registration"),
                rs.getString("old_subject"),
                rs.getString("new_subject"),
                rs.getBoolean("notes")),
        me.dealershipId(),
        id);
  }

  private static Instant instant(Timestamp t) {
    return t == null ? null : t.toInstant();
  }

  @Transactional
  public CrmDtos.ActivityItem complete(long id, CrmDtos.CompleteActivityRequest request) {
    IdentityPort.CurrentUser me = me();
    CrmDtos.ActivityItem current = requireOpen(me, id);
    boolean noAnswer = request != null && Boolean.TRUE.equals(request.noAnswer());
    if (noAnswer && !"CALL".equals(current.typeCode())) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Only a call can end with no answer");
    }
    String outcome =
        request == null || request.outcome() == null || request.outcome().isBlank()
            ? (noAnswer ? "No answer" : null)
            : request.outcome().trim();
    jdbc.update(
        "UPDATE crm_activities SET status = 'COMPLETED', completed_at = ?, completed_by = ?,"
            + " outcome = ?, no_answer = ?, version = version + 1, updated_at = ?"
            + " WHERE id = ? AND dealership_id = ? AND status = 'OPEN'",
        Timestamp.from(clock.instant()),
        me.id(),
        outcome,
        noAnswer,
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

  // ---------- EP-ACT-006…010 (ADR-137) ----------

  /** EP-ACT-006: every booking of the dealership in a window, for the shared diary. */
  @Transactional(readOnly = true)
  public List<CrmDtos.ActivityItem> diary(Instant from, Instant to, String typeCode) {
    IdentityPort.CurrentUser me = me();
    if (from == null || to == null || !to.isAfter(from)) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Give a from and a later to");
    }
    if (Duration.between(from, to).compareTo(DIARY_MAX) > 0) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "The diary shows at most 62 days");
    }
    StringBuilder sql =
        new StringBuilder(SELECT)
            .append(" AND (l.id IS NULL OR NOT l.sandbox) AND a.due_at >= ? AND a.due_at < ?");
    List<Object> args =
        new ArrayList<>(List.of(me.dealershipId(), Timestamp.from(from), Timestamp.from(to)));
    if (typeCode != null && !typeCode.isBlank()) {
      sql.append(" AND t.code = ?");
      args.add(typeCode.trim().toUpperCase(Locale.ROOT));
    }
    sql.append(" ORDER BY a.due_at, a.id LIMIT 2000");
    Instant now = clock.instant();
    return jdbc.query(sql.toString(), (rs, i) -> item(rs, now), args.toArray());
  }

  /**
   * EP-ACT-011: customers of the dealership matching a name, company, phone, email or registration,
   * for booking from the diary. At most ten; at least two characters. A phone is found however it
   * is typed or stored (07…, +44…, with spaces) and on an extra contact too; a registration from
   * its first characters.
   */
  @Transactional(readOnly = true)
  public List<CrmDtos.DiaryCustomer> findCustomers(String q) {
    IdentityPort.CurrentUser me = me();
    String term = q == null ? "" : q.trim().replaceAll("\\s+", " ");
    if (term.length() < 2) {
      return List.of();
    }
    String text = "%" + likeLiteral(term) + "%";
    String phone = LeadCaptureService.phoneTail(term);
    String phoneLike = phone == null ? null : "%" + phone + "%";
    String vrm = normaliseVrm(term.replaceAll("[^A-Za-z0-9 ]", ""));
    String vrmLike = vrm == null ? null : vrm + "%";
    return jdbc.query(
        "SELECT c.public_id::text AS public_id,"
            + " COALESCE(NULLIF(TRIM(CONCAT(c.first_name, ' ', c.last_name)), ''), c.company_name,"
            + "   c.email::text, c.mobile, c.phone, 'Unknown') AS name,"
            + " COALESCE(c.mobile, c.phone, c.telephone) AS phone, c.email::text AS email,"
            + " (SELECT l.vehicle_vrm FROM leads l WHERE l.customer_id = c.id"
            + "   AND l.dealership_id = c.dealership_id AND l.won_at IS NULL AND l.lost_at IS NULL"
            + "   AND NOT l.sandbox ORDER BY l.created_at DESC LIMIT 1) AS vrm"
            + " FROM customers c WHERE c.dealership_id = ? AND c.deleted_at IS NULL"
            + " AND (CONCAT_WS(' ', c.first_name, c.last_name) ILIKE ? OR c.company_name ILIKE ?"
            + "   OR c.email::text ILIKE ?"
            + "   OR regexp_replace(c.mobile, '\\D', '', 'g') LIKE ?"
            + "   OR regexp_replace(c.phone, '\\D', '', 'g') LIKE ?"
            + "   OR regexp_replace(c.telephone, '\\D', '', 'g') LIKE ?"
            + "   OR EXISTS (SELECT 1 FROM customer_contacts k WHERE k.customer_id = c.id"
            + "     AND k.dealership_id = c.dealership_id AND ((k.kind = 'EMAIL' AND k.value ILIKE ?)"
            + "       OR (k.kind = 'PHONE' AND regexp_replace(k.value, '\\D', '', 'g') LIKE ?)))"
            + "   OR EXISTS (SELECT 1 FROM leads l WHERE l.customer_id = c.id"
            + "     AND l.dealership_id = c.dealership_id AND NOT l.sandbox"
            + "     AND (l.vehicle_vrm LIKE ? OR EXISTS (SELECT 1 FROM lead_registrations g"
            + "       WHERE g.lead_id = l.id AND g.dealership_id = l.dealership_id"
            + "       AND g.vrm LIKE ?))))"
            + " ORDER BY c.last_name NULLS LAST, c.first_name NULLS LAST, c.id LIMIT 10",
        (rs, i) ->
            new CrmDtos.DiaryCustomer(
                rs.getString("public_id"),
                rs.getString("name"),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getString("vrm")),
        me.dealershipId(),
        text,
        text,
        text,
        phoneLike,
        phoneLike,
        phoneLike,
        text,
        phoneLike,
        vrmLike,
        vrmLike);
  }

  static String likeLiteral(String text) {
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  /** EP-ACT-007: reception marks the customer arrived. Marking twice keeps the first arrival. */
  @Transactional
  public CrmDtos.ActivityItem arrived(long id) {
    IdentityPort.CurrentUser me = me();
    CrmDtos.ActivityItem item = requireOpen(me, id);
    if (!item.onPremises()) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED,
          "A " + item.typeLabel().toLowerCase(Locale.ROOT) + " has no arrival to record");
    }
    if (item.arrivedAt() != null) {
      return item;
    }
    jdbc.update(
        "UPDATE crm_activities SET arrived_at = ?, arrived_by = ?,"
            + " version = version + 1, updated_at = ?"
            + " WHERE id = ? AND dealership_id = ? AND arrived_at IS NULL",
        Timestamp.from(clock.instant()),
        me.id(),
        Timestamp.from(clock.instant()),
        id,
        me.dealershipId());
    audit.record(
        AuditAction.ACTIVITY_ARRIVAL_RECORDED,
        "CRM_ACTIVITY",
        id,
        null,
        null,
        Map.of("type", item.typeCode()));
    return require(me, id);
  }

  /**
   * EP-ACT-008: other open bookings of the same car that overlap the given times, so the dialog can
   * warn before a double booking. For a viewing ({@code typeCode} TEST_DRIVE) also the car's other
   * viewings that start less than 48 hours before or after it (ADR-150, C-4). A warning, never a
   * refusal (ADR-137).
   */
  @Transactional(readOnly = true)
  public List<CrmDtos.VehicleClash> vehicleClashes(
      String registration, Instant from, Instant to, Long excludeId, String typeCode) {
    IdentityPort.CurrentUser me = me();
    String vrm = normaliseVrm(registration);
    if (vrm == null || from == null) {
      return List.of();
    }
    Instant end = to != null && to.isAfter(from) ? to : from.plus(DEFAULT_LENGTH);
    boolean viewing = StageDetailsService.VIEWING_TYPE.equalsIgnoreCase(typeCode);
    String overlaps = "(a.due_at < ? AND COALESCE(a.ends_at, a.due_at + interval '1 hour') > ?)";
    return jdbc.query(
        "SELECT a.id, t.label, a.due_at, a.ends_at, "
            + overlaps
            + " AS same_time, TRIM(CONCAT(u.first_name, ' ', u.last_name)) AS responsible_name"
            + " FROM crm_activities a JOIN activity_types t ON t.id = a.type_id"
            + " JOIN users u ON u.id = a.responsible_user_id"
            + " WHERE a.dealership_id = ? AND a.status = 'OPEN' AND t.on_premises"
            + " AND a.vehicle_registration = ? AND a.id <> ?"
            + " AND ("
            + overlaps
            + " OR (? AND t.code = ? AND a.due_at > ? AND a.due_at < ?))"
            + " ORDER BY a.due_at LIMIT 20",
        (rs, i) -> {
          Timestamp ends = rs.getTimestamp("ends_at");
          return new CrmDtos.VehicleClash(
              rs.getLong("id"),
              rs.getString("label"),
              rs.getTimestamp("due_at").toInstant(),
              ends == null ? null : ends.toInstant(),
              rs.getString("responsible_name"),
              rs.getBoolean("same_time"));
        },
        Timestamp.from(end),
        Timestamp.from(from),
        me.dealershipId(),
        vrm,
        excludeId == null ? -1L : excludeId,
        Timestamp.from(end),
        Timestamp.from(from),
        viewing,
        StageDetailsService.VIEWING_TYPE,
        Timestamp.from(from.minus(viewingGap)),
        Timestamp.from(from.plus(viewingGap)));
  }

  /**
   * EP-ACT-009: customers who have arrived and whom the caller has not acknowledged yet: bookings
   * they are with, on a lead assigned to them, or every arrival for a holder of
   * diary.arrival_alerts (ADR-138). Each person's "Seen" is their own.
   */
  @Transactional(readOnly = true)
  public List<CrmDtos.ActivityItem> arrivals() {
    IdentityPort.CurrentUser me = me();
    Instant now = clock.instant();
    return jdbc.query(
        SELECT
            + " AND a.status = 'OPEN' AND a.arrived_at >= ?"
            + " AND (? OR a.responsible_user_id = ? OR l.assigned_user_id = ?)"
            + " AND NOT EXISTS (SELECT 1 FROM crm_arrival_seen s"
            + "   WHERE s.activity_id = a.id AND s.user_id = ?)"
            + " ORDER BY a.arrived_at, a.id LIMIT 50",
        (rs, i) -> item(rs, now),
        me.dealershipId(),
        Timestamp.from(now.minus(ARRIVAL_WINDOW)),
        alertedOfEveryArrival(me),
        me.id(),
        me.id(),
        me.id());
  }

  /** EP-ACT-010: the caller has seen the arrival; the others who were told still see it. */
  @Transactional
  public void arrivalSeen(long id) {
    IdentityPort.CurrentUser me = me();
    Integer visible =
        jdbc.queryForObject(
            "SELECT count(*) FROM crm_activities a"
                + " WHERE a.id = ? AND a.dealership_id = ? AND a.arrived_at IS NOT NULL"
                + " AND (? OR a.responsible_user_id = ? OR EXISTS (SELECT 1 FROM leads l"
                + "   WHERE l.id = a.lead_id AND l.assigned_user_id = ?))",
            Integer.class,
            id,
            me.dealershipId(),
            alertedOfEveryArrival(me),
            me.id(),
            me.id());
    if (visible == null || visible == 0) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Booking not found");
    }
    jdbc.update(
        "INSERT INTO crm_arrival_seen (activity_id, user_id, seen_at) VALUES (?, ?, ?)"
            + " ON CONFLICT (activity_id, user_id) DO NOTHING",
        id,
        me.id(),
        Timestamp.from(clock.instant()));
  }

  private static boolean alertedOfEveryArrival(IdentityPort.CurrentUser me) {
    return me.permissions().contains(Permissions.DIARY_ARRIVAL_ALERTS);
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

  // ---------- following the lead (ADR-142) ----------

  /** The reason kept on what closed because its lead was lost; a reopened lead finds it by this. */
  static final String LEAD_LOST = "Lead marked lost";

  /**
   * The lead has a new salesperson: the open follow-ups its last one held go with it. A booking
   * another colleague is responsible for (a handover by Logistics, a manager's own task) stays with
   * them. {@code previous} is null when the lead was unassigned; the follow-ups then come from
   * whoever held it before that.
   */
  void moveToNewOwner(long dealership, long leadId, Long previous, long next, Instant now) {
    Long holder =
        previous != null
            ? previous
            : jdbc
                .queryForList(
                    "SELECT from_user_id FROM lead_assignments WHERE dealership_id = ?"
                        + " AND lead_id = ? AND from_user_id IS NOT NULL"
                        + " ORDER BY assigned_at DESC, id DESC LIMIT 1",
                    Long.class,
                    dealership,
                    leadId)
                .stream()
                .findFirst()
                .orElse(null);
    if (holder == null || holder == next) {
      return;
    }
    int moved =
        jdbc.update(
            "UPDATE crm_activities SET responsible_user_id = ?, version = version + 1,"
                + " updated_at = ? WHERE dealership_id = ? AND lead_id = ? AND status = 'OPEN'"
                + " AND responsible_user_id = ?",
            next,
            Timestamp.from(now),
            dealership,
            leadId,
            holder);
    if (moved > 0) {
      audit.record(
          AuditAction.ACTIVITY_UPDATED,
          "LEAD",
          leadId,
          null,
          "follow-ups moved with the lead",
          Map.of("moved", moved, "from", holder, "to", next));
    }
  }

  /**
   * The lead is lost: its open follow-ups close. A visit whose customer had already arrived did
   * happen, so it is completed; the rest are cancelled.
   */
  void closeForLostLead(long dealership, long leadId, long actor, Instant now) {
    int visits =
        jdbc.update(
            "UPDATE crm_activities SET status = 'COMPLETED', completed_at = ?, completed_by = ?,"
                + " outcome = ?, version = version + 1, updated_at = ?"
                + " WHERE dealership_id = ? AND lead_id = ? AND status = 'OPEN'"
                + " AND arrived_at IS NOT NULL",
            Timestamp.from(now),
            actor,
            LEAD_LOST,
            Timestamp.from(now),
            dealership,
            leadId);
    int cancelled =
        jdbc.update(
            "UPDATE crm_activities SET status = 'CANCELLED', cancel_reason = ?,"
                + " version = version + 1, updated_at = ?"
                + " WHERE dealership_id = ? AND lead_id = ? AND status = 'OPEN'",
            LEAD_LOST,
            Timestamp.from(now),
            dealership,
            leadId);
    if (visits + cancelled > 0) {
      audit.record(
          AuditAction.ACTIVITY_CANCELLED,
          "LEAD",
          leadId,
          null,
          "follow-ups closed with the lost lead",
          Map.of("cancelled", cancelled, "completed", visits));
    }
  }

  /** The loss was a mistake: the follow-ups it cancelled are open again. */
  void reopenAfterLoss(long dealership, long leadId, Instant lostAt, Instant now) {
    int reopened =
        jdbc.update(
            "UPDATE crm_activities SET status = 'OPEN', cancel_reason = NULL,"
                + " version = version + 1, updated_at = ?"
                + " WHERE dealership_id = ? AND lead_id = ? AND status = 'CANCELLED'"
                + " AND cancel_reason = ? AND updated_at >= ?",
            Timestamp.from(now),
            dealership,
            leadId,
            LEAD_LOST,
            Timestamp.from(lostAt));
    if (reopened > 0) {
      audit.record(
          AuditAction.ACTIVITY_UPDATED,
          "LEAD",
          leadId,
          null,
          "follow-ups opened again with the lead",
          Map.of("reopened", reopened));
    }
  }

  // ---------- helpers ----------

  private CrmDtos.ActivityItem item(ResultSet rs, Instant now) throws SQLException {
    Instant due = rs.getTimestamp("due_at").toInstant();
    int reminder = rs.getInt("reminder_lead_minutes");
    String status = rs.getString("status");
    Timestamp completed = rs.getTimestamp("completed_at");
    Timestamp ends = rs.getTimestamp("ends_at");
    Timestamp arrived = rs.getTimestamp("arrived_at");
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
        rs.getLong("version"),
        rs.getString("customer_public_id"),
        ends == null ? null : ends.toInstant(),
        rs.getString("description"),
        rs.getString("vehicle_description"),
        rs.getBoolean("on_premises"),
        arrived == null ? null : arrived.toInstant(),
        rs.getString("arrived_by_name"),
        rs.getString("created_by_name"));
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
    UUID id = uuid(publicId, "Lead not found");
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

  /** The customer's id in the caller's dealership; otherwise 404. */
  private long customerId(IdentityPort.CurrentUser me, String publicId) {
    UUID id = uuid(publicId, "Customer not found");
    return jdbc
        .queryForList(
            "SELECT id FROM customers WHERE dealership_id = ? AND public_id = ?",
            Long.class,
            me.dealershipId(),
            id)
        .stream()
        .findFirst()
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Customer not found"));
  }

  private static UUID uuid(String value, String notFound) {
    try {
      return UUID.fromString(value);
    } catch (IllegalArgumentException e) {
      throw new DomainException(ErrorCode.NOT_FOUND, notFound);
    }
  }

  /**
   * Who the booking is with. A salesperson books for themselves. Someone who sees every booking may
   * choose any colleague who works follow-ups; reception, who works none, defaults to the lead's
   * salesperson and otherwise must choose.
   */
  private long responsible(IdentityPort.CurrentUser me, Long requested, Long leadOwner) {
    boolean worksFollowUps = me.permissions().contains(Permissions.CRM_MANAGE_ACTIVITY);
    boolean usesDiary = me.permissions().contains(Permissions.DIARY_USE);
    boolean forOthers = canBookForOthers(me);
    if (requested == null) {
      if (worksFollowUps || (usesDiary && !forOthers)) {
        // Whoever books without the "With" choice books as themselves (ADR-140).
        return me.id();
      }
      if (leadOwner != null) {
        return leadOwner;
      }
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Choose who the appointment is with");
    }
    if (requested == me.id() && (worksFollowUps || usesDiary)) {
      return me.id();
    }
    if (!forOthers) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "You can only schedule follow-ups for yourself");
    }
    boolean eligible = bookableStaff(me).stream().anyMatch(s -> s.id() == requested);
    if (!eligible) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "That person cannot be given follow-ups");
    }
    return requested;
  }

  /**
   * Who a booking can be with: salespeople who work follow-ups and the diary's users, so a handover
   * can be with Logistics (ADR-138).
   */
  private List<IdentityPort.StaffMember> bookableStaff(IdentityPort.CurrentUser me) {
    Map<Long, IdentityPort.StaffMember> staff = new LinkedHashMap<>();
    for (String permission : List.of(Permissions.CRM_MANAGE_ACTIVITY, Permissions.DIARY_USE)) {
      identity
          .staffWithPermission(me.dealershipId(), permission)
          .forEach(m -> staff.putIfAbsent(m.id(), m));
    }
    return staff.values().stream()
        .sorted(Comparator.comparing(IdentityPort.StaffMember::name))
        .toList();
  }

  /** The booking form's "With" choice: reception and managers only (ADR-140). */
  private static boolean canBookForOthers(IdentityPort.CurrentUser me) {
    return me.permissions().contains(Permissions.DIARY_BOOK_FOR_OTHERS);
  }

  private static boolean canSeeAll(IdentityPort.CurrentUser me) {
    return me.permissions().contains(Permissions.CRM_ASSIGN_LEAD)
        || me.permissions().contains(Permissions.DIARY_USE);
  }

  static String normaliseVrm(String vrm) {
    if (vrm == null) {
      return null;
    }
    String v = vrm.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    return v.isEmpty() ? null : v;
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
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
    Map<Long, Instant> due = new java.util.HashMap<>();
    // One array parameter: a whole board's leads would pass the driver's limit on separate ones.
    jdbc.query(
        con -> {
          var ps =
              con.prepareStatement(
                  "SELECT lead_id, MIN(due_at) AS next_due FROM crm_activities"
                      + " WHERE dealership_id = ? AND status = 'OPEN' AND lead_id = ANY(?)"
                      + " GROUP BY lead_id");
          ps.setLong(1, me().dealershipId());
          ps.setArray(2, con.createArrayOf("bigint", leadIds.toArray()));
          return ps;
        },
        rs -> {
          due.put(rs.getLong("lead_id"), rs.getTimestamp("next_due").toInstant());
        });
    return due;
  }

  private IdentityPort.CurrentUser me() {
    return identity.currentUser().orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }
}
