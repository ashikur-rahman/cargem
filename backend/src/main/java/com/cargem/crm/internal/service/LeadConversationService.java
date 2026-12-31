package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.domain.Customer;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadMessage;
import com.cargem.crm.internal.repo.LeadMessageRepository;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A lead's conversation (EP-LBC-009, EP-LBC-010): comments, emails sent from the salesperson's own
 * address (ADR-085), and SMS or WhatsApp messages, which are recorded but not sent until a provider
 * is chosen. Every entry goes to {@code lead_messages}, the one conversation store (M-CRM §7).
 *
 * <p>An email is stored {@code QUEUED} in the caller's transaction and sent only after it commits
 * ({@link LeadEmailSender}), so a rolled-back request never sends mail (AGENTS §5.6).
 */
@Service
public class LeadConversationService {

  static final Set<String> CHANNELS = Set.of("NOTE", "EMAIL", "SMS", "WHATSAPP");

  private final LeadService leads;
  private final LeadMessageRepository messages;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final ApplicationEventPublisher events;
  private final Clock clock;
  private final JdbcTemplate jdbc;

  /** Whether the lead {@code l}, apart from its messages, is what a search is after. */
  private static final String LEAD_MATCHES =
      "CONCAT_WS(' ', l.intake_first_name, l.intake_last_name) ILIKE ? OR l.vehicle_vrm LIKE ?"
          + " OR EXISTS (SELECT 1 FROM lead_registrations g WHERE g.lead_id = l.id"
          + "   AND g.dealership_id = l.dealership_id AND g.vrm LIKE ?)"
          + " OR EXISTS (SELECT 1 FROM customers k WHERE k.id = l.customer_id"
          + "   AND k.dealership_id = l.dealership_id"
          + "   AND (CONCAT_WS(' ', k.first_name, k.last_name) ILIKE ? OR k.company_name ILIKE ?"
          + "     OR k.email::text ILIKE ? OR regexp_replace(k.mobile, '\\D', '', 'g') LIKE ?"
          + "     OR regexp_replace(k.phone, '\\D', '', 'g') LIKE ?"
          + "     OR regexp_replace(k.telephone, '\\D', '', 'g') LIKE ?"
          + "     OR EXISTS (SELECT 1 FROM customer_contacts e WHERE e.customer_id = k.id"
          + "       AND e.dealership_id = k.dealership_id"
          + "       AND ((e.kind = 'EMAIL' AND e.value ILIKE ?) OR (e.kind = 'PHONE'"
          + "         AND regexp_replace(e.value, '\\D', '', 'g') LIKE ?)))))";

  public LeadConversationService(
      LeadService leads,
      LeadMessageRepository messages,
      IdentityPort identity,
      AuditPort audit,
      ApplicationEventPublisher events,
      Clock clock,
      JdbcTemplate jdbc) {
    this.leads = leads;
    this.messages = messages;
    this.identity = identity;
    this.audit = audit;
    this.events = events;
    this.clock = clock;
    this.jdbc = jdbc;
  }

  @Transactional(readOnly = true)
  public List<CrmDtos.MessageItem> conversation(String publicId) {
    Lead lead = leads.requireVisibleLead(publicId);
    List<LeadMessage> rows = messages.findByLeadIdOrderByOccurredAtAscIdAsc(lead.getId());
    Map<Long, String> names =
        leads.displayNames(rows.stream().map(LeadMessage::getActorUserId).toList());
    return rows.stream().map(m -> item(m, names)).toList();
  }

  /**
   * EP-LBC-023: the leads with a conversation, newest message first, each with its latest message.
   * A salesperson sees only their own leads, as on the board. {@code channel} narrows to one
   * channel. {@code search} looks in every message, and at the customer's name, email and numbers
   * and the lead's registrations; a lead found by words shows the latest message that has them.
   */
  @Transactional(readOnly = true)
  public List<CrmDtos.InboxItem> inbox(String channel, String search) {
    String only = null;
    if (channel != null && !channel.isBlank()) {
      only = channel.trim().toUpperCase(Locale.ROOT);
      if (!CHANNELS.contains(only)) {
        throw new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown channel");
      }
    }
    String words = search == null ? "" : search.trim();
    boolean searching = words.length() >= 2;
    if (words.length() > 100) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Search for at most 100 characters");
    }
    String like = "%" + ActivityService.likeLiteral(words) + "%";
    Long scope = leads.visibilityScope();
    List<Object> args = new java.util.ArrayList<>();
    StringBuilder sql =
        new StringBuilder("SELECT l.id, l.public_id::text AS public_id, l.vehicle_vrm,")
            .append(" l.assigned_user_id, m.channel, m.direction, m.subject, m.send_status,")
            .append(" m.occurred_at, m.actor_user_id, c.total,");
    if (searching) {
      // From a little before the words, so that a long email shows why it was found.
      sql.append(" SUBSTRING(m.body FROM GREATEST(1, strpos(lower(m.body), lower(?)) - 60)")
          .append("   FOR 600) AS body, strpos(lower(m.body), lower(?)) > 61 AS cut,");
      args.add(words);
      args.add(words);
    } else {
      sql.append(" LEFT(m.body, 600) AS body, false AS cut,");
    }
    // ADR-161: the caller's own unread WhatsApp messages on each lead.
    sql.append(" (SELECT count(*) FROM lead_messages u")
        .append("   JOIN whatsapp_conversations w ON w.id = u.conversation_id")
        .append("   LEFT JOIN whatsapp_read_positions r")
        .append("     ON r.conversation_id = w.id AND r.user_id = ?")
        .append("   WHERE w.lead_id = l.id AND u.direction = 'INBOUND'")
        .append("     AND u.id > COALESCE(r.last_message_id, 0)) AS unread")
        .append(" FROM leads l");
    args.add(identity.currentUser().map(IdentityPort.CurrentUser::id).orElse(0L));
    if (searching) {
      // OFFSET 0 keeps this to once a lead, not once a message.
      sql.append(" JOIN LATERAL (SELECT (")
          .append(LEAD_MATCHES)
          .append(") AS hit OFFSET 0) f")
          .append(" ON true");
      String tail = LeadCaptureService.phoneTail(words);
      String phone = tail == null ? null : "%" + tail + "%";
      String vrm = ActivityService.normaliseVrm(words.replaceAll("[^A-Za-z0-9 ]", ""));
      String vrmLike = vrm == null ? null : vrm + "%";
      args.addAll(
          java.util.Arrays.asList(
              like, vrmLike, vrmLike, like, like, like, phone, phone, phone, like, phone));
    }
    sql.append(" JOIN LATERAL (SELECT x.channel, x.direction, x.subject, x.body, x.send_status,")
        .append(" x.occurred_at, x.actor_user_id FROM lead_messages x WHERE x.lead_id = l.id");
    if (only != null) {
      sql.append(" AND x.channel = ?");
      args.add(only);
    }
    if (searching) {
      sql.append(" AND (x.body ILIKE ? OR x.subject ILIKE ? OR f.hit)")
          .append(" ORDER BY (x.body ILIKE ? OR COALESCE(x.subject, '') ILIKE ?) DESC,");
      args.addAll(List.of(like, like, like, like));
    } else {
      sql.append(" ORDER BY");
    }
    sql.append(" x.occurred_at DESC, x.id DESC LIMIT 1) m ON true");
    sql.append(
        " JOIN LATERAL (SELECT count(*) AS total FROM lead_messages y WHERE y.lead_id = l.id");
    if (only != null) {
      sql.append(" AND y.channel = ?");
      args.add(only);
    }
    sql.append(") c ON true WHERE l.dealership_id = ? AND l.sandbox = false");
    args.add(leads.currentDealershipId());
    if (scope != null) {
      sql.append(" AND l.assigned_user_id = ?");
      args.add(scope);
    }
    sql.append(" ORDER BY m.occurred_at DESC LIMIT 200");

    record Row(
        long id,
        String publicId,
        String vrm,
        Long assigned,
        String channel,
        String direction,
        String subject,
        String body,
        String status,
        Instant at,
        Long actor,
        long total,
        long unread) {}
    List<Row> rows =
        jdbc.query(
            sql.toString(),
            (rs, i) ->
                new Row(
                    rs.getLong("id"),
                    rs.getString("public_id"),
                    rs.getString("vehicle_vrm"),
                    (Long) rs.getObject("assigned_user_id", Long.class),
                    rs.getString("channel"),
                    rs.getString("direction"),
                    rs.getString("subject"),
                    (rs.getBoolean("cut") ? "… " : "") + rs.getString("body"),
                    rs.getString("send_status"),
                    rs.getTimestamp("occurred_at").toInstant(),
                    (Long) rs.getObject("actor_user_id", Long.class),
                    rs.getLong("total"),
                    rs.getLong("unread")),
            args.toArray());
    java.util.Set<Long> people = new java.util.HashSet<>();
    rows.forEach(
        r -> {
          if (r.assigned() != null) people.add(r.assigned());
          if (r.actor() != null) people.add(r.actor());
        });
    Map<Long, String> names = leads.displayNames(people);
    Map<Long, String> leadNames = leads.leadNames(rows.stream().map(Row::id).toList());
    return rows.stream()
        .map(
            r ->
                new CrmDtos.InboxItem(
                    r.publicId(),
                    leadNames.get(r.id()),
                    r.vrm(),
                    r.assigned() == null ? null : names.get(r.assigned()),
                    r.channel(),
                    r.direction(),
                    r.subject(),
                    snippet(r.channel(), r.body()),
                    r.status(),
                    r.at(),
                    writer(r.channel(), r.direction(), r.actor(), names),
                    r.total(),
                    r.unread()))
        .toList();
  }

  /** The first words of a message, as plain text; emails are stored as markup (ADR-085). */
  private static String snippet(String channel, String body) {
    String text = "EMAIL".equals(channel) ? EmailMarkup.toPlain(body) : body;
    text = text.replaceAll("\\s+", " ").trim();
    return text.length() > 160 ? text.substring(0, 159) + "…" : text;
  }

  @Transactional
  public CrmDtos.MessageItem add(String publicId, CrmDtos.NewMessageRequest request) {
    Lead lead = leads.requireVisibleLead(publicId);
    String channel = request.channel().trim().toUpperCase(Locale.ROOT);
    if (!CHANNELS.contains(channel)) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Unknown channel");
    }
    IdentityPort.CurrentUser actor =
        identity.currentUser().orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
    Instant now = clock.instant();
    Customer customer = lead.getCustomer();
    String subject = request.subject() == null ? null : request.subject().trim();

    LeadMessage message;
    String to = null;
    String from = null;
    switch (channel) {
      case "NOTE" ->
          message =
              LeadMessage.outbound(lead, "NOTE", null, request.body(), actor.id(), "LOGGED", now);
      case "EMAIL" -> {
        requireContactAllowed(lead);
        from =
            identity
                .emailOf(actor.id(), actor.dealershipId())
                .orElseThrow(
                    () ->
                        new DomainException(
                            ErrorCode.VALIDATION_FAILED,
                            "Add your email address in My profile before sending email"));
        to = customer == null ? null : customer.getEmail();
        if (to == null || to.isBlank()) {
          throw new DomainException(
              ErrorCode.VALIDATION_FAILED, "This lead has no customer email address");
        }
        if (subject == null || subject.isEmpty()) {
          throw new DomainException(ErrorCode.VALIDATION_FAILED, "An email needs a subject");
        }
        message =
            LeadMessage.outbound(lead, "EMAIL", subject, request.body(), actor.id(), "QUEUED", now);
      }
      default -> {
        // SMS and WHATSAPP: no provider is chosen (OD), so the message is recorded, not sent.
        requireContactAllowed(lead);
        String phone =
            customer == null
                ? null
                : (customer.getMobile() != null && !customer.getMobile().isBlank()
                    ? customer.getMobile()
                    : customer.getPhone());
        if (phone == null || phone.isBlank()) {
          throw new DomainException(
              ErrorCode.VALIDATION_FAILED, "This lead has no customer phone number");
        }
        message =
            LeadMessage.outbound(lead, channel, null, request.body(), actor.id(), "LOGGED", now);
      }
    }
    LeadMessage saved = messages.save(message);
    audit.record(
        AuditAction.LEAD_MESSAGE_SENT,
        "LEAD",
        lead.getId(),
        null,
        channel,
        Map.of("channel", channel, "status", saved.getSendStatus()));
    if ("EMAIL".equals(channel)) {
      String fromName = (actor.firstName() + " " + actor.lastName()).trim();
      events.publishEvent(
          new LeadEmailSender.Queued(saved.getId(), from, fromName, to, subject, request.body()));
    }
    return item(saved, leads.displayNames(List.of(actor.id())));
  }

  private static void requireContactAllowed(Lead lead) {
    if (lead.isDoNotContact()) {
      // CRM-R-110: the screen hides the send actions; the server refuses them as well.
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "This lead is marked do not contact");
    }
  }

  static CrmDtos.MessageItem item(LeadMessage m, Map<Long, String> names) {
    return new CrmDtos.MessageItem(
        m.getId(),
        m.getChannel(),
        m.getDirection(),
        m.getSubject(),
        m.getBody(),
        m.getSendStatus(),
        m.getFailureReason(),
        m.getOccurredAt(),
        writer(m.getChannel(), m.getDirection(), m.getActorUserId(), names));
  }

  /** Who wrote it. WhatsApp Business on the phone (ADR-165) does not say who of the staff. */
  static String writer(String channel, String direction, Long actor, Map<Long, String> names) {
    if (actor == null && "WHATSAPP".equals(channel) && "OUTBOUND".equals(direction)) {
      return "From the phone";
    }
    return actor == null ? null : names.get(actor);
  }
}
