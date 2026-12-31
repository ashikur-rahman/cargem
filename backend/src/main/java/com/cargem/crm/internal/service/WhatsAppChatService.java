package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppCandidate;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppChat;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppFile;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppMatch;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppMessage;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppNotDelivered;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppOtherLead;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppPlaced;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppSend;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppTemplate;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppUnread;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppUnreadChat;
import com.cargem.crm.api.WhatsAppGateway;
import com.cargem.crm.internal.domain.Customer;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadMessage;
import com.cargem.crm.internal.domain.LeadSourceTouch;
import com.cargem.crm.internal.domain.WhatsAppConversation;
import com.cargem.crm.internal.domain.WhatsAppConversation.Hold;
import com.cargem.crm.internal.domain.WhatsAppConversation.Intake;
import com.cargem.crm.internal.repo.CustomerRepository;
import com.cargem.crm.internal.repo.LeadMessageRepository;
import com.cargem.crm.internal.repo.LeadRepository;
import com.cargem.crm.internal.repo.WhatsAppConversationRepository;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The WhatsApp chat as staff use it (ADR-161), on a lead they may open. The chat follows the lead:
 * whoever the lead is given to sees all of it, and the previous owner no longer does. Chats that
 * are on no lead yet are in {@link WhatsAppIntakeService}.
 */
@Service
public class WhatsAppChatService {

  private static final int PAGE = 100;

  private final LeadService leads;
  private final WhatsAppInboxService inbox;
  private final WhatsAppGateway gateway;
  private final WhatsAppConversationRepository conversations;
  private final LeadMessageRepository messages;
  private final LeadRepository leadRows;
  private final CustomerRepository customers;
  private final LeadCaptureService capture;
  private final LeadReturnService returns;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final JdbcTemplate jdbc;
  private final Clock clock;

  public WhatsAppChatService(
      LeadService leads,
      WhatsAppInboxService inbox,
      WhatsAppGateway gateway,
      WhatsAppConversationRepository conversations,
      LeadMessageRepository messages,
      LeadRepository leadRows,
      CustomerRepository customers,
      LeadCaptureService capture,
      LeadReturnService returns,
      IdentityPort identity,
      AuditPort audit,
      JdbcTemplate jdbc,
      Clock clock) {
    this.leads = leads;
    this.inbox = inbox;
    this.gateway = gateway;
    this.conversations = conversations;
    this.messages = messages;
    this.leadRows = leadRows;
    this.customers = customers;
    this.capture = capture;
    this.returns = returns;
    this.identity = identity;
    this.audit = audit;
    this.jdbc = jdbc;
    this.clock = clock;
  }

  // ------------------------------------------------------------------ reading

  /**
   * EP-WA-004: the chat with the lead's customer, oldest first; {@code before} asks for the page
   * above that id.
   */
  @Transactional(readOnly = true)
  public WhatsAppChat chat(String leadPublicId, Long before) {
    Lead lead = leads.requireVisibleLead(leadPublicId);
    WhatsAppConversation chat = chatFor(lead).orElse(null);
    boolean here = chat != null && WhatsAppInboxService.same(chat.getLead(), lead);
    Lead other = otherLead(chat, lead);
    long whole = other != null || foundNow(chat, lead) ? chat.getId() : -1;
    List<WhatsAppMessage> rows =
        read(
            "(m.lead_id = ? OR m.conversation_id = ? OR m.conversation_id IN"
                + " (SELECT c.id FROM whatsapp_conversations c WHERE c.lead_id = ?))"
                + (before == null ? "" : " AND m.id < ?"),
            before == null
                ? new Object[] {lead.getId(), whole, lead.getId()}
                : new Object[] {lead.getId(), whole, lead.getId(), before},
            PAGE + 1);
    boolean earlier = rows.size() > PAGE;
    if (earlier) {
      long oldest = rows.stream().mapToLong(WhatsAppMessage::id).min().orElseThrow();
      rows = rows.stream().filter(m -> m.id() != oldest).toList();
    }
    WhatsAppGateway.Recipient to = recipient(chat, lead);
    String blocked = blocked(lead, chat, to);
    return new WhatsAppChat(
        here ? chat.getPublicId().toString() : null,
        gateway.sending(),
        here || other != null ? chat.getProfileName() : null,
        to == null ? null : to.phone(),
        blocked,
        chat != null && blocked == null ? chat.textUntil(clock.instant()) : null,
        !lead.isOpen(),
        here && leads.visibilityScope() == null,
        other == null
            ? null
            : new WhatsAppOtherLead(other.getPublicId().toString(), other.getVehicleVrm()),
        earlier,
        rows);
  }

  /**
   * The customer's other lead their chat is on, when the person may open that one too. A customer
   * has one chat, so each of their leads shows all of it and never a part that looks complete.
   */
  private Lead otherLead(WhatsAppConversation chat, Lead lead) {
    Lead other = chat == null ? null : chat.getLead();
    if (other == null
        || WhatsAppInboxService.same(other, lead)
        || chat.getCustomer() == null
        || lead.getCustomer() == null
        || !chat.getCustomer().getId().equals(lead.getCustomer().getId())) {
      return null;
    }
    Long scope = leads.visibilityScope();
    return scope == null || scope.equals(other.getAssignedUserId()) ? other : null;
  }

  /** Staff wrote on the phone before the number was a customer's; now it is this lead's alone. */
  private boolean foundNow(WhatsAppConversation chat, Lead lead) {
    return chat != null
        && chat.isNobodys()
        && lead.getCustomer() != null
        && capture
            .matchIds(null, chat.getCustomerPhone())
            .equals(Set.of(lead.getCustomer().getId()));
  }

  /**
   * The newest {@code limit} messages the condition finds, in the order they were written: one that
   * arrived late still stands where it belongs.
   */
  List<WhatsAppMessage> read(String where, Object[] args, int limit) {
    record Row(WhatsAppMessage message, Long actor) {}
    List<Object> all = new ArrayList<>(List.of(leads.currentDealershipId()));
    all.addAll(List.of(args));
    all.add(limit);
    List<Row> rows =
        new ArrayList<>(
            jdbc.query(
                "SELECT m.id, m.direction, COALESCE(d.message_type, 'text') AS type, m.body,"
                    + " m.send_status, m.failure_reason, m.occurred_at, d.delivered_at, d.read_at,"
                    + " m.actor_user_id, d.template_name, f.state AS file_state,"
                    + " COALESCE(s.original_filename, f.file_name) AS file_name,"
                    + " COALESCE(s.mime_detected, f.mime_declared) AS file_mime, s.size_bytes"
                    + " FROM lead_messages m"
                    + " LEFT JOIN whatsapp_message_details d ON d.message_id = m.id"
                    + " LEFT JOIN whatsapp_media f ON f.message_id = m.id"
                    + " LEFT JOIN stored_files s ON s.id = f.stored_file_id"
                    + " WHERE m.dealership_id = ? AND m.channel = 'WHATSAPP' AND "
                    + where
                    + " ORDER BY m.id DESC LIMIT ?",
                (rs, i) -> new Row(message(rs), rs.getObject("actor_user_id", Long.class)),
                all.toArray()));
    rows.sort(
        java.util.Comparator.comparing((Row r) -> r.message().at())
            .thenComparing(r -> r.message().id()));
    Map<Long, String> names =
        leads.displayNames(rows.stream().map(Row::actor).filter(Objects::nonNull).toList());
    return rows.stream()
        .map(
            r ->
                named(
                    r.message(),
                    LeadConversationService.writer(
                        "WHATSAPP", r.message().direction(), r.actor(), names)))
        .toList();
  }

  private static WhatsAppMessage message(ResultSet rs) throws SQLException {
    return new WhatsAppMessage(
        rs.getLong("id"),
        rs.getString("direction"),
        rs.getString("type"),
        rs.getString("body"),
        rs.getString("send_status"),
        rs.getString("failure_reason"),
        instant(rs, "occurred_at"),
        instant(rs, "delivered_at"),
        instant(rs, "read_at"),
        null,
        rs.getString("template_name"),
        rs.getString("file_state") == null
            ? null
            : new WhatsAppFile(
                rs.getString("file_state"),
                rs.getString("file_name"),
                rs.getString("file_mime"),
                rs.getObject("size_bytes", Long.class)));
  }

  private static WhatsAppMessage named(WhatsAppMessage m, String actor) {
    return new WhatsAppMessage(
        m.id(),
        m.direction(),
        m.type(),
        m.text(),
        m.status(),
        m.failureReason(),
        m.at(),
        m.deliveredAt(),
        m.readAt(),
        actor,
        m.templateName(),
        m.file());
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp value = rs.getTimestamp(column);
    return value == null ? null : value.toInstant();
  }

  /**
   * The chat a message from this lead goes to: the lead's own, otherwise the one on the profile's
   * number. Within 24 hours an answer goes to whoever wrote; after that a number that was taken off
   * the profile is not written to any more.
   */
  private Optional<WhatsAppConversation> chatFor(Lead lead) {
    String number = gateway.phoneNumberId();
    if (number == null) {
      return Optional.empty();
    }
    Optional<WhatsAppConversation> own =
        conversations
            .findFirstByPhoneNumberIdAndLeadIdOrderByLastMessageAtDesc(number, lead.getId())
            .filter(this::stillTheirs);
    if (own.isPresent()) {
      return own;
    }
    String phone = phoneOf(lead);
    if (phone != null) {
      Optional<WhatsAppConversation> onPhone =
          conversations.findByPhoneNumberIdAndCustomerPhone(number, phone);
      if (onPhone.isPresent()) {
        return onPhone;
      }
    }
    // A number nobody wrote to yet starts a chat of its own.
    return phone != null || lead.getCustomer() == null
        ? Optional.empty()
        : conversations
            .findFirstByPhoneNumberIdAndCustomerIdOrderByLastMessageAtDesc(
                number, lead.getCustomer().getId())
            .filter(this::stillTheirs);
  }

  private boolean stillTheirs(WhatsAppConversation chat) {
    return chat.textUntil(clock.instant()) != null || inbox.numberStands(chat);
  }

  private static String phoneOf(Lead lead) {
    Customer c = lead.getCustomer();
    if (c == null) {
      return null;
    }
    String typed = c.getMobile() != null && !c.getMobile().isBlank() ? c.getMobile() : c.getPhone();
    try {
      String phone = LeadCaptureService.toE164(LeadCaptureService.normalisePhone(typed));
      return phone != null && phone.matches("\\+\\d{8,15}") ? phone : null;
    } catch (DomainException ex) {
      return null;
    }
  }

  private static WhatsAppGateway.Recipient recipient(WhatsAppConversation chat, Lead lead) {
    if (chat != null) {
      return new WhatsAppGateway.Recipient(chat.getCustomerPhone(), chat.getWaUserId());
    }
    String phone = phoneOf(lead);
    return phone == null ? null : new WhatsAppGateway.Recipient(phone, null);
  }

  /** Why nothing can be sent from this lead, in words for the screen; null when it can. */
  private String blocked(Lead lead, WhatsAppConversation chat, WhatsAppGateway.Recipient to) {
    if (!gateway.sending()) {
      return "Sending on WhatsApp is not switched on yet.";
    }
    if (lead.isDoNotContact()) {
      return "This lead is marked do not contact.";
    }
    if (lead.isSandbox()) {
      return "This is a test lead, so nothing is sent from it.";
    }
    if (to == null) {
      return "This lead has no mobile number WhatsApp can use.";
    }
    if (chat != null && !chat.isNobodys() && !WhatsAppInboxService.same(chat.getLead(), lead)) {
      if (chat.isBlocked()) {
        return "This number is blocked. A manager can unblock it in WhatsApp Intake.";
      }
      if (chat.getHold() == Hold.NUMBER_REUSED && chat.getIntake() != Intake.NEW) {
        return "WhatsApp gave this number to somebody else. Ask the customer for their new one.";
      }
      if (chat.getHold() != null) {
        return "A chat from this number waits in WhatsApp Intake for a manager to say whose it is.";
      }
      if (chat.getCustomer() == null
          || lead.getCustomer() == null
          || !chat.getCustomer().getId().equals(lead.getCustomer().getId())) {
        return "The chat with this number belongs to another customer. A manager can move it.";
      }
      Lead other = chat.getLead();
      Long scope = leads.visibilityScope();
      if (other != null
          && other.isOpen()
          && scope != null
          && !scope.equals(other.getAssignedUserId())) {
        return "This customer's chat is on another open lead that is not yours.";
      }
    }
    if (!gateway.mayWriteTo(to)) {
      return "This server writes only to the approved test phones.";
    }
    return null;
  }

  // ------------------------------------------------------------------ sending

  /**
   * A saved message on its way to Meta; {@code to} is null when this {@code clientRef} was saved
   * before and nothing is to be sent.
   */
  record Outgoing(
      WhatsAppMessage message,
      WhatsAppGateway.Recipient to,
      WhatsAppGateway.Template template,
      List<WhatsAppGateway.Value> values) {}

  /**
   * EP-WA-005, before Meta is asked: checks and saves the message. The same {@code clientRef} twice
   * is one message.
   */
  @Transactional
  public Outgoing queue(
      String leadPublicId, WhatsAppSend request, WhatsAppGateway.Template template) {
    Lead lead = leads.requireVisibleLead(leadPublicId);
    long dealership = leads.currentDealershipId();
    long actor = actor();
    inbox.oneAtATime(dealership);
    List<WhatsAppMessage> already =
        read(
            "m.client_ref = ? AND m.actor_user_id = ? AND m.lead_id = ?",
            new Object[] {request.clientRef(), actor, lead.getId()},
            1);
    if (!already.isEmpty()) {
      return new Outgoing(already.get(0), null, null, List.of());
    }
    WhatsAppConversation chat = chatFor(lead).orElse(null);
    WhatsAppGateway.Recipient to = recipient(chat, lead);
    String blocked = blocked(lead, chat, to);
    if (blocked != null) {
      throw invalid(blocked);
    }
    Instant now = clock.instant();
    List<WhatsAppGateway.Value> values = List.of();
    String text;
    if (template == null) {
      text = request.text() == null ? "" : request.text().replace("\0", "").strip();
      if (text.isEmpty()) {
        throw invalid("Write a message first.");
      }
      if (chat == null || chat.textUntil(now) == null) {
        throw invalid(
            "WhatsApp allows free text only within 24 hours of the customer's last message."
                + " Choose a template instead.");
      }
    } else {
      values = values(template, request.values());
      text = fill(template, values);
    }
    if (chat == null) {
      chat = new WhatsAppConversation(gateway.phoneNumberId(), to.phone(), null, now);
    }
    chat.touched(now);
    chat = conversations.saveAndFlush(chat);
    inbox.putOn(chat, lead);
    LeadMessage saved =
        messages.save(
            LeadMessage.toWhatsApp(lead, chat.getId(), request.clientRef(), text, actor, now));
    jdbc.update(
        "INSERT INTO whatsapp_message_details (message_id, dealership_id, message_type,"
            + " template_name) VALUES (?, ?, ?, ?)",
        saved.getId(),
        dealership,
        template == null ? "text" : "template",
        template == null ? null : template.name());
    audit.record(
        AuditAction.LEAD_MESSAGE_SENT,
        "LEAD",
        lead.getId(),
        null,
        "WHATSAPP",
        Map.of("channel", "WHATSAPP", "type", template == null ? "text" : "template"));
    return new Outgoing(message(saved.getId()), to, template, values);
  }

  /** EP-WA-005, after Meta answered. Meta's statuses may have come first; none is set back. */
  @Transactional
  public WhatsAppMessage answered(long messageId, WhatsAppGateway.Sent sent) {
    String status =
        switch (sent.outcome()) {
          case ACCEPTED -> "ACCEPTED";
          case REFUSED -> "FAILED";
          case UNCONFIRMED -> "UNCONFIRMED";
        };
    // The message row first, as a status does, so the two never wait for each other.
    jdbc.update(
        "UPDATE lead_messages SET send_status = ?, failure_reason = ?"
            + " WHERE id = ? AND dealership_id = ? AND send_status IN ('QUEUED', 'UNCONFIRMED')",
        status,
        "FAILED".equals(status) ? WhatsAppInboxService.reason(sent.reason()) : null,
        messageId,
        leads.currentDealershipId());
    jdbc.update(
        "UPDATE whatsapp_message_details SET wa_message_id = COALESCE(wa_message_id, ?),"
            + " error_code = COALESCE(?, error_code) WHERE message_id = ? AND dealership_id = ?",
        sent.messageId(),
        sent.errorCode(),
        messageId,
        leads.currentDealershipId());
    return message(messageId);
  }

  private WhatsAppMessage message(long id) {
    return read("m.id = ?", new Object[] {id}, 1).get(0);
  }

  /** EP-WA-011. Asks Meta now and then, so no transaction waits for it. */
  public List<WhatsAppTemplate> templates() {
    return approved().stream()
        .map(
            t ->
                new WhatsAppTemplate(
                    t.name(),
                    t.language(),
                    t.category(),
                    t.header(),
                    t.body(),
                    t.footer(),
                    t.placeholders()))
        .toList();
  }

  private List<WhatsAppGateway.Template> approved() {
    return gateway
        .templates()
        .orElseThrow(() -> new DomainException(ErrorCode.WHATSAPP_UNAVAILABLE));
  }

  /** The template a request names; null for free text. Outside a transaction, as above. */
  WhatsAppGateway.Template template(WhatsAppSend request) {
    if (request.templateName() == null || request.templateName().isBlank()) {
      return null;
    }
    return approved().stream()
        .filter(
            t ->
                t.name().equals(request.templateName())
                    && t.language().equals(request.templateLanguage()))
        .findFirst()
        .orElseThrow(() -> invalid("That template is not approved on WhatsApp."));
  }

  private static List<WhatsAppGateway.Value> values(
      WhatsAppGateway.Template template, List<String> given) {
    List<String> names = template.placeholders();
    List<String> texts = given == null ? List.of() : given;
    if (texts.size() != names.size()) {
      throw invalid("Fill in every part of the template.");
    }
    List<WhatsAppGateway.Value> values = new ArrayList<>();
    for (int i = 0; i < names.size(); i++) {
      // Meta refuses line breaks, tabs and long runs of spaces in a value.
      String text = texts.get(i) == null ? "" : texts.get(i).replaceAll("\\s+", " ").strip();
      if (text.isEmpty()) {
        throw invalid("Fill in every part of the template.");
      }
      values.add(new WhatsAppGateway.Value(names.get(i), text));
    }
    return values;
  }

  /** What the customer reads, as kept on the lead. */
  static String fill(WhatsAppGateway.Template template, List<WhatsAppGateway.Value> values) {
    StringBuilder body = new StringBuilder();
    var matcher = java.util.regex.Pattern.compile("\\{\\{([^{}]+)}}").matcher(template.body());
    while (matcher.find()) {
      String name = matcher.group(1).trim();
      String value =
          values.stream()
              .filter(v -> v.name().equals(name))
              .map(WhatsAppGateway.Value::text)
              .findFirst()
              .orElse(matcher.group());
      matcher.appendReplacement(body, java.util.regex.Matcher.quoteReplacement(value));
    }
    matcher.appendTail(body);
    StringBuilder text = new StringBuilder();
    if (template.header() != null) {
      text.append(template.header()).append("\n\n");
    }
    text.append(body);
    if (template.footer() != null) {
      text.append("\n\n").append(template.footer());
    }
    return text.toString();
  }

  // ------------------------------------------------------------------ unread

  /**
   * EP-WA-006: everything in the chat the lead shows is read. Returns Meta's ids of the newest
   * messages the customer may be told of: only the owner's reading shows them blue ticks.
   */
  @Transactional
  public List<String> markRead(String leadPublicId) {
    Lead lead = leads.requireVisibleLead(leadPublicId);
    long actor = actor();
    WhatsAppConversation shown = chatFor(lead).orElse(null);
    long whole = otherLead(shown, lead) == null ? -1 : shown.getId();
    record Last(long chat, long message, String inbound, Long owner) {}
    List<Last> chats =
        jdbc.query(
            "SELECT c.id, max(m.id), (SELECT d.wa_message_id FROM lead_messages x"
                + "   JOIN whatsapp_message_details d ON d.message_id = x.id"
                + "   WHERE x.conversation_id = c.id AND x.direction = 'INBOUND'"
                + "     AND x.id > COALESCE((SELECT max(r.last_message_id)"
                + "       FROM whatsapp_read_positions r"
                + "       WHERE r.conversation_id = c.id AND r.user_id = ?), 0)"
                + "   ORDER BY x.occurred_at DESC, x.id DESC LIMIT 1), l.assigned_user_id"
                + " FROM whatsapp_conversations c JOIN lead_messages m ON m.conversation_id = c.id"
                + " JOIN leads l ON l.id = c.lead_id"
                + " WHERE c.dealership_id = ? AND (c.lead_id = ? OR c.id = ?)"
                + " GROUP BY c.id, l.assigned_user_id",
            (rs, i) ->
                new Last(
                    rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getObject(4, Long.class)),
            actor,
            leads.currentDealershipId(),
            lead.getId(),
            whole);
    List<String> tell = new ArrayList<>();
    for (Last last : chats) {
      jdbc.update(
          "INSERT INTO whatsapp_read_positions (conversation_id, user_id, dealership_id,"
              + " last_message_id, read_at) VALUES (?, ?, ?, ?, ?)"
              + " ON CONFLICT (conversation_id, user_id) DO UPDATE SET"
              + " last_message_id = GREATEST(whatsapp_read_positions.last_message_id,"
              + "   EXCLUDED.last_message_id), read_at = EXCLUDED.read_at",
          last.chat(),
          actor,
          leads.currentDealershipId(),
          last.message(),
          Timestamp.from(clock.instant()));
      if (last.inbound() != null && gateway.sending() && Long.valueOf(actor).equals(last.owner())) {
        tell.add(last.inbound());
      }
    }
    return tell;
  }

  /**
   * EP-WA-007: the caller's unread chats: on their own leads and, for those who may assign leads,
   * on leads nobody has. With it, what of their own was not delivered in the last three days.
   */
  @Transactional(readOnly = true)
  public WhatsAppUnread unread() {
    boolean all = leads.visibilityScope() == null;
    long dealership = leads.currentDealershipId();
    long actor = actor();
    record Row(String leadId, String body, Instant at, long unread) {}
    List<Row> rows =
        jdbc.query(
            "SELECT l.public_id::text, LEFT(m.body, 200), m.occurred_at, u.total"
                + " FROM whatsapp_conversations c"
                + " JOIN leads l ON l.id = c.lead_id"
                + " LEFT JOIN whatsapp_read_positions r"
                + "   ON r.conversation_id = c.id AND r.user_id = ?"
                + " JOIN LATERAL (SELECT count(*) AS total, max(x.id) AS last FROM lead_messages x"
                + "   WHERE x.conversation_id = c.id AND x.direction = 'INBOUND'"
                + "     AND x.id > COALESCE(r.last_message_id, 0)) u ON u.total > 0"
                + " JOIN lead_messages m ON m.id = u.last"
                + " WHERE c.dealership_id = ? AND (l.assigned_user_id = ?"
                + (all ? " OR l.assigned_user_id IS NULL" : "")
                + ") ORDER BY m.occurred_at DESC LIMIT 100",
            (rs, i) ->
                new Row(
                    rs.getString(1),
                    rs.getString(2),
                    rs.getTimestamp(3).toInstant(),
                    rs.getLong(4)),
            actor,
            dealership,
            actor);
    record Waiting(int chats, Timestamp newest) {}
    Waiting waiting =
        all
            ? jdbc.queryForObject(
                "SELECT count(*), max(COALESCE(last_inbound_at, last_message_at))"
                    + " FROM whatsapp_conversations"
                    + " WHERE dealership_id = ? AND intake_state = 'NEW'",
                (rs, i) -> new Waiting(rs.getInt(1), rs.getTimestamp(2)),
                dealership)
            : new Waiting(0, null);
    boolean administrator =
        identity
            .currentUser()
            .filter(u -> u.permissions().contains(Permissions.INTEGRATIONS_VIEW))
            .isPresent();
    return new WhatsAppUnread(
        gateway.sending(),
        rows.size(),
        waiting.chats(),
        waiting.newest() == null ? null : waiting.newest().toInstant(),
        administrator ? gateway.accessRefusedAt() : null,
        administrator ? gateway.disconnectedAt() : null,
        rows.stream()
            .limit(5)
            .map(
                r ->
                    new WhatsAppUnreadChat(
                        r.leadId(),
                        leads.requireVisibleLead(r.leadId()).displayName(),
                        r.body().replaceAll("\\s+", " ").strip(),
                        r.at(),
                        r.unread()))
            .toList(),
        notDelivered(dealership, actor));
  }

  /** A message refused at once is seen in the chat; one that fails later needs telling. */
  private List<WhatsAppNotDelivered> notDelivered(long dealership, long actor) {
    record Row(long id, String leadId, String reason, Instant at) {}
    Long scope = leads.visibilityScope();
    return jdbc
        .query(
            "SELECT m.id, l.public_id::text, m.failure_reason, d.failed_at"
                + " FROM lead_messages m"
                + " JOIN whatsapp_message_details d ON d.message_id = m.id"
                + " JOIN leads l ON l.id = m.lead_id"
                + " WHERE m.dealership_id = ? AND m.actor_user_id = ? AND m.send_status = 'FAILED'"
                + " AND m.conversation_id IS NOT NULL AND m.occurred_at > ? AND d.failed_at IS NOT NULL"
                + (scope == null ? "" : " AND l.assigned_user_id = m.actor_user_id")
                + " ORDER BY d.failed_at DESC LIMIT 5",
            (rs, i) ->
                new Row(
                    rs.getLong(1),
                    rs.getString(2),
                    rs.getString(3),
                    rs.getTimestamp(4).toInstant()),
            dealership,
            actor,
            Timestamp.from(clock.instant().minus(Duration.ofDays(3))))
        .stream()
        .map(
            r ->
                new WhatsAppNotDelivered(
                    r.id(),
                    r.leadId(),
                    leads.requireVisibleLead(r.leadId()).displayName(),
                    r.reason(),
                    r.at()))
        .toList();
  }

  // ------------------------------------------------------------------ matching and moving

  /** The customers who have the chat's number. */
  List<WhatsAppCandidate> candidates(WhatsAppConversation chat) {
    if (chat.getCustomerPhone() == null) {
      return List.of();
    }
    Set<Long> ids = capture.matchIds(null, chat.getCustomerPhone());
    return customers.findAllById(ids).stream()
        .limit(10)
        .map(
            c ->
                new WhatsAppCandidate(
                    c.getPublicId().toString(),
                    c.displayName(),
                    leadRows.findOpenByCustomer(c.getId(), false).size()))
        .toList();
  }

  /**
   * EP-WA-009: puts a waiting chat on its customer, or moves a chat that is on the wrong one. All
   * its messages go along to another customer; between leads of one customer they stay where they
   * are and only new ones follow. A new customer is refused while another one has the number or the
   * email, unless the person says that they share it (ADR-170).
   */
  @Transactional
  public WhatsAppPlaced match(String conversationId, WhatsAppMatch request) {
    requireAll();
    long dealership = leads.currentDealershipId();
    inbox.oneAtATime(dealership);
    WhatsAppConversation chat =
        conversations
            .findByPublicId(uuid(conversationId))
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Chat not found"));
    boolean toLead = request.leadPublicId() != null && !request.leadPublicId().isBlank();
    boolean toCustomer =
        request.customerPublicId() != null && !request.customerPublicId().isBlank();
    boolean toNew = Boolean.TRUE.equals(request.newCustomer());
    if ((toLead ? 1 : 0) + (toCustomer ? 1 : 0) + (toNew ? 1 : 0) != 1) {
      throw invalid("Choose one: a lead, a customer or a new customer.");
    }
    if (chat.isBlocked()) {
      throw invalid("This person is blocked. Unblock them first.");
    }
    PersonNames.require(request.firstName(), request.lastName());
    Instant now = clock.instant();
    Long before = chat.getCustomer() == null ? null : chat.getCustomer().getId();
    Lead lead;
    if (toLead) {
      lead = leads.requireVisibleLead(request.leadPublicId());
      if (lead.getCustomer() == null) {
        throw invalid("That lead has no customer yet. Add the customer first.");
      }
    } else {
      LeadCaptureService.Enquiry enquiry =
          filledIn(inbox.enquiry(chat, dealership, actor(), now), request);
      if (toNew && !Boolean.TRUE.equals(request.sharesNumber())) {
        requireUnknown(enquiry, before);
      }
      LeadCaptureService.Result result =
          toNew
              ? capture.captureAsNewCustomer(enquiry)
              : capture.captureFor(
                  customers
                      .findByPublicIdAndDeletedAtIsNull(uuid(request.customerPublicId()))
                      .orElseThrow(
                          () -> new DomainException(ErrorCode.NOT_FOUND, "Customer not found")),
                  enquiry);
      lead = result.lead();
      if (result.outcome() == LeadCaptureService.Outcome.CREATED) {
        inbox.opened(lead, now, actor());
        if (request.assignTo() != null) {
          leads.assign(
              lead.getPublicId().toString(),
              new CrmDtos.AssignLeadRequest(request.assignTo(), "From WhatsApp Intake"));
        }
      }
    }
    if (WhatsAppInboxService.same(chat.getLead(), lead)) {
      return new WhatsAppPlaced(lead.getPublicId().toString());
    }
    inbox.putOn(chat, lead);
    chat.matchedTo(lead, actor());
    if (before != null && !before.equals(lead.getCustomer().getId())) {
      jdbc.update(
          "UPDATE lead_messages SET lead_id = ? WHERE conversation_id = ?",
          lead.getId(),
          chat.getId());
    }
    conversations.save(chat);
    placed(lead, now, before == null ? "matched to a customer" : "moved to another lead");
    return new WhatsAppPlaced(lead.getPublicId().toString());
  }

  /** What the person typed in the form, over what the chat says. */
  private static LeadCaptureService.Enquiry filledIn(
      LeadCaptureService.Enquiry chat, WhatsAppMatch typed) {
    boolean named = typed.firstName() != null || typed.lastName() != null;
    return new LeadCaptureService.Enquiry(
        named ? typed.firstName() : chat.firstName(),
        named ? typed.lastName() : chat.lastName(),
        LeadCaptureService.normaliseEmail(typed.email()),
        chat.phone(),
        LeadCaptureService.normaliseVrm(typed.vehicleRegistration()),
        chat.source(),
        chat.dealershipId(),
        chat.siteId(),
        chat.sandbox(),
        chat.now(),
        chat.staffUserId());
  }

  private void requireUnknown(LeadCaptureService.Enquiry enquiry, Long already) {
    customers
        .findAllById(capture.matchIds(enquiry.email(), LeadCaptureService.toE164(enquiry.phone())))
        .stream()
        .filter(c -> !c.getId().equals(already))
        .findFirst()
        .ifPresent(
            c -> {
              throw new DomainException(
                  ErrorCode.DUPLICATE_CUSTOMER,
                  c.displayName() + " already has this number or email.");
            });
  }

  /**
   * EP-WA-010: a new lead for the customer of a won or lost one whose chat goes on; the chat moves
   * there. Their open lead, when they have one after all.
   */
  @Transactional
  public WhatsAppPlaced newLead(String leadPublicId) {
    Lead closed = leads.requireVisibleLead(leadPublicId);
    long dealership = leads.currentDealershipId();
    inbox.oneAtATime(dealership);
    WhatsAppConversation chat = chatFor(closed).orElse(null);
    if (closed.isOpen() || chat == null || !WhatsAppInboxService.same(chat.getLead(), closed)) {
      throw invalid("A new lead starts from the chat on a won or lost lead.");
    }
    Instant now = clock.instant();
    LeadCaptureService.Result result =
        capture.captureFor(chat.getCustomer(), inbox.enquiry(chat, dealership, actor(), now));
    Lead lead = result.lead();
    if (result.outcome() == LeadCaptureService.Outcome.CREATED) {
      inbox.opened(lead, now, actor());
      // It stays with whoever had the closed lead, like the chat itself (decision 4).
      leads.giveNewLeadTo(lead, closed.getAssignedUserId(), now);
    }
    inbox.putOn(chat, lead);
    conversations.save(chat);
    placed(lead, now, "new lead from a closed one");
    return new WhatsAppPlaced(lead.getPublicId().toString());
  }

  private void placed(Lead lead, Instant now, String how) {
    returns.customerBack(lead, now);
    capture.touch(lead, inbox.source(), LeadSourceTouch.Channel.WHATSAPP, null, null, actor(), now);
    audit.record(AuditAction.WHATSAPP_CHAT_MATCHED, "LEAD", lead.getId(), null, how, null);
  }

  void requireAll() {
    if (leads.visibilityScope() != null) {
      throw new DomainException(ErrorCode.FORBIDDEN);
    }
  }

  long actor() {
    return identity
        .currentUser()
        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED))
        .id();
  }

  static UUID uuid(String value) {
    try {
      return UUID.fromString(value);
    } catch (IllegalArgumentException ex) {
      throw new DomainException(ErrorCode.NOT_FOUND);
    }
  }

  static DomainException invalid(String text) {
    return new DomainException(ErrorCode.VALIDATION_FAILED, text);
  }
}
