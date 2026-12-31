package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.WhatsAppGateway;
import com.cargem.crm.api.WhatsAppInbox;
import com.cargem.crm.internal.domain.Customer;
import com.cargem.crm.internal.domain.Lead;
import com.cargem.crm.internal.domain.LeadMessage;
import com.cargem.crm.internal.domain.LeadSource;
import com.cargem.crm.internal.domain.LeadSourceTouch;
import com.cargem.crm.internal.domain.LeadStageHistory;
import com.cargem.crm.internal.domain.WhatsAppConversation;
import com.cargem.crm.internal.domain.WhatsAppConversation.Hold;
import com.cargem.crm.internal.repo.CustomerRepository;
import com.cargem.crm.internal.repo.LeadMessageRepository;
import com.cargem.crm.internal.repo.LeadRepository;
import com.cargem.crm.internal.repo.LeadSourceRepository;
import com.cargem.crm.internal.repo.LeadStageHistoryRepository;
import com.cargem.crm.internal.repo.WhatsAppConversationRepository;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.api.tenancy.CurrentDealership;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Puts WhatsApp messages on the right customer and lead (ADR-161). The rule above all others: a
 * message never goes to a customer Cargem is not certain of.
 *
 * <ul>
 *   <li>The person is found by Meta's id first, then by phone number.
 *   <li>A chat that has a customer keeps it. A number WhatsApp gave to someone else starts a new
 *       chat that waits for a person.
 *   <li>Staff wrote first and the number was then taken off the customer, as with a wrong digit:
 *       whoever answers is not assumed to be that customer.
 *   <li>Exactly one customer with the number: their lead. None, more than one, or a hidden number
 *       nobody knows: the message waits in intake for a person (ADR-170). Junk stays in junk and
 *       rings nobody; a blocked person stays blocked.
 *   <li>Which lead: the open one the chat used last, otherwise the newest open one; otherwise the
 *       one closed in the last 30 days, so a "thank you" makes no lead; otherwise a new one.
 *   <li>An open lead hidden from the board is back on it (ADR-163).
 *   <li>What staff write on the phone (ADR-165) goes on a lead the customer has, and never opens
 *       one: somebody Cargem does not know goes to intake when they answer.
 * </ul>
 */
@Service
public class WhatsAppInboxService implements WhatsAppInbox {

  static final Duration CLOSED_LEAD_KEEPS_CHAT = Duration.ofDays(30);
  private static final String SOURCE = "WHATSAPP";

  /** Meta's name for a message taken back. */
  private static final String DELETED = "revoke";

  private final WhatsAppConversationRepository conversations;
  private final LeadMessageRepository messages;
  private final LeadRepository leads;
  private final CustomerRepository customers;
  private final LeadSourceRepository sources;
  private final LeadStageHistoryRepository history;
  private final LeadCaptureService capture;
  private final LeadReturnService returns;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final WhatsAppMediaService media;
  private final WhatsAppGateway gateway;
  private final JdbcTemplate jdbc;
  private final Clock clock;

  public WhatsAppInboxService(
      WhatsAppConversationRepository conversations,
      LeadMessageRepository messages,
      LeadRepository leads,
      CustomerRepository customers,
      LeadSourceRepository sources,
      LeadStageHistoryRepository history,
      LeadCaptureService capture,
      LeadReturnService returns,
      IdentityPort identity,
      AuditPort audit,
      WhatsAppMediaService media,
      WhatsAppGateway gateway,
      JdbcTemplate jdbc,
      Clock clock) {
    this.conversations = conversations;
    this.messages = messages;
    this.leads = leads;
    this.customers = customers;
    this.sources = sources;
    this.history = history;
    this.capture = capture;
    this.returns = returns;
    this.identity = identity;
    this.audit = audit;
    this.media = media;
    this.gateway = gateway;
    this.jdbc = jdbc;
    this.clock = clock;
  }

  @Override
  @Transactional
  public Placed receive(Incoming in) {
    long dealership = dealership();
    oneAtATime(dealership);
    if (held(dealership, in)) {
      return Placed.ALREADY_HELD;
    }
    Instant now = clock.instant();
    Instant at = when(in, now);
    WhatsAppConversation chat = chatOf(in, now);
    // Taking a message back is no enquiry: it opens no lead and gives us no 24 hours to answer.
    boolean deleted = DELETED.equals(in.type());
    boolean opened = !deleted && place(chat, dealership, at, now);
    String text = text(dealership, in);
    save(in, LeadMessage.fromWhatsApp(chat.getLead(), chat.getId(), text, at), now);
    if (deleted) {
      chat.touched(at);
    } else {
      chat.received(at);
    }
    conversations.save(chat);
    return chat.getIntake() != null ? Placed.WAITING : opened ? Placed.NEW_LEAD : Placed.ON_LEAD;
  }

  @Override
  @Transactional
  public Placed writtenOnPhone(Incoming in) {
    long dealership = dealership();
    oneAtATime(dealership);
    if (held(dealership, in)) {
      return Placed.ALREADY_HELD;
    }
    Instant now = clock.instant();
    Instant at = when(in, now);
    WhatsAppConversation chat = chatOf(in, now);
    placeOurs(chat);
    String text = text(dealership, in);
    save(in, LeadMessage.fromOurPhone(chat.getLead(), chat.getId(), text, at), now);
    chat.touched(at);
    conversations.save(chat);
    return chat.getIntake() != null
        ? Placed.WAITING
        : chat.getLead() == null ? Placed.KEPT : Placed.ON_LEAD;
  }

  /** Held before; or a deletion of a message Cargem never had, which says nothing. */
  private boolean held(long dealership, Incoming in) {
    return exists(dealership, in.messageId())
        || (DELETED.equals(in.type()) && !exists(dealership, in.replyTo()));
  }

  /** A deletion also says which message it was: that one stays on the lead. */
  private String text(long dealership, Incoming in) {
    if (!DELETED.equals(in.type())) {
      return in.text();
    }
    String was =
        jdbc.queryForObject(
            "SELECT LEFT(m.body, 200) FROM lead_messages m"
                + " JOIN whatsapp_message_details d ON d.message_id = m.id"
                + " WHERE d.dealership_id = ? AND d.wa_message_id = ?",
            String.class,
            dealership,
            in.replyTo());
    return in.text() + " " + was;
  }

  private static Instant when(Incoming in, Instant now) {
    return in.sentAt() == null || in.sentAt().isAfter(now) ? now : in.sentAt();
  }

  private void save(Incoming in, LeadMessage message, Instant now) {
    long dealership = dealership();
    LeadMessage saved = messages.save(message);
    jdbc.update(
        "INSERT INTO whatsapp_message_details (message_id, dealership_id, wa_message_id,"
            + " message_type, reply_to) VALUES (?, ?, ?, ?, ?)",
        saved.getId(),
        dealership,
        in.messageId(),
        in.type(),
        in.replyTo());
    if (in.file() != null) {
      media.expect(saved.getId(), dealership, in.file(), now);
    }
  }

  /** The person's chat with this business number, new when there is none. */
  private WhatsAppConversation chatOf(Incoming in, Instant now) {
    String phone = e164(in.phone());
    String user = in.userId();
    WhatsAppConversation chat =
        user == null
            ? null
            : conversations.findByPhoneNumberIdAndWaUserId(in.phoneNumberId(), user).orElse(null);
    WhatsAppConversation onPhone =
        phone == null
            ? null
            : conversations
                .findByPhoneNumberIdAndCustomerPhone(in.phoneNumberId(), phone)
                .orElse(null);
    if (chat != null) {
      // A number another chat already has is left there: two chats are never joined by themselves.
      chat.knownAs(onPhone == null ? phone : null, user, in.profileName());
      return conversations.saveAndFlush(chat);
    }
    boolean reused =
        onPhone != null
            && user != null
            && onPhone.getWaUserId() != null
            && !user.equals(onPhone.getWaUserId());
    if (onPhone != null && !reused) {
      onPhone.knownAs(null, user, in.profileName());
      return conversations.saveAndFlush(onPhone);
    }
    if (reused) {
      onPhone.releasePhone();
      conversations.saveAndFlush(onPhone);
    }
    WhatsAppConversation created = new WhatsAppConversation(in.phoneNumberId(), phone, user, now);
    created.knownAs(null, null, in.profileName());
    if (reused) {
      created.hold(Hold.NUMBER_REUSED);
    }
    return conversations.saveAndFlush(created);
  }

  /** Staff wrote first, and the number was then taken off the customer: it is not theirs. */
  private void forgetIfCorrected(WhatsAppConversation chat) {
    if (chat.getCustomer() != null && chat.getLastInboundAt() == null && !numberStands(chat)) {
      chat.forgetCustomer();
    }
  }

  /** Puts a chat our side wrote in on a lead its customer has, however long that is closed. */
  private void placeOurs(WhatsAppConversation chat) {
    forgetIfCorrected(chat);
    Customer customer = chat.getCustomer();
    if (customer == null) {
      if (chat.isBlocked()
          || chat.getHold() == Hold.NUMBER_REUSED
          || chat.getCustomerPhone() == null) {
        return;
      }
      Set<Long> ids = capture.matchIds(null, chat.getCustomerPhone());
      if (ids.size() > 1) {
        chat.hold(Hold.AMBIGUOUS);
      }
      if (ids.size() != 1) {
        return;
      }
      customer = customers.findById(ids.iterator().next()).orElseThrow();
    }
    Lead lead = existingLead(chat, customer, Instant.EPOCH);
    if (lead != null) {
      putOn(chat, lead);
    }
  }

  /** Finds the chat's lead, or leaves it to a person. True when a lead was opened. */
  private boolean place(WhatsAppConversation chat, long dealership, Instant at, Instant now) {
    forgetIfCorrected(chat);
    Customer customer = chat.getCustomer();
    if (customer == null) {
      if (chat.isBlocked()) {
        return false;
      }
      if (chat.getHold() == Hold.NUMBER_REUSED) {
        chat.hold(Hold.NUMBER_REUSED);
        return false;
      }
      if (chat.getCustomerPhone() == null) {
        chat.hold(Hold.NO_NUMBER);
        return false;
      }
      Set<Long> ids = capture.matchIds(null, chat.getCustomerPhone());
      if (ids.size() > 1) {
        chat.hold(Hold.AMBIGUOUS);
        return false;
      }
      if (ids.isEmpty()) {
        chat.waitForReview();
        return false;
      }
      customer = customers.findById(ids.iterator().next()).orElseThrow();
    }
    boolean opened = false;
    Lead lead = existingLead(chat, customer, at.minus(CLOSED_LEAD_KEEPS_CHAT));
    boolean joined = lead != null && (chat.getLead() == null || !same(chat.getLead(), lead));
    if (lead == null) {
      lead = capture.captureFor(customer, enquiry(chat, dealership, null, now)).lead();
      opened(lead, now, null);
      opened = true;
    }
    if (opened || joined) {
      capture.touch(lead, source(), LeadSourceTouch.Channel.WHATSAPP, null, null, null, now);
    }
    returns.customerBack(lead, now);
    putOn(chat, lead);
    return opened;
  }

  /** The open lead the chat used last, else the newest; else the last one closed since then. */
  private Lead existingLead(WhatsAppConversation chat, Customer customer, Instant closedSince) {
    Lead current = chat.getLead();
    if (current != null && current.isOpen()) {
      return current;
    }
    List<Lead> open = leads.findOpenByCustomer(customer.getId(), false);
    if (!open.isEmpty()) {
      return open.get(0);
    }
    return leads.findByCustomer(customer.getId()).stream()
        .filter(l -> closedAt(l) != null && !closedAt(l).isBefore(closedSince))
        .max(Comparator.comparing(WhatsAppInboxService::closedAt))
        .orElse(null);
  }

  private static Instant closedAt(Lead lead) {
    return lead.getWonAt() != null ? lead.getWonAt() : lead.getLostAt();
  }

  // ------------------------------------------------------------------ shared with the staff side

  /** One chat change at a time in a dealership, so two messages never open two leads. */
  @Transactional(propagation = Propagation.MANDATORY)
  void oneAtATime(long dealership) {
    jdbc.queryForList("SELECT pg_advisory_xact_lock(161, ?::int)", dealership);
  }

  /** Whether the chat's customer still has its number, or a person said that the chat is theirs. */
  boolean numberStands(WhatsAppConversation chat) {
    return chat.getCustomerPhone() == null
        || chat.getMatchedBy() != null
        || (chat.getCustomer() != null
            && capture
                .matchIds(null, chat.getCustomerPhone())
                .contains(chat.getCustomer().getId()));
  }

  /** The chat goes on this lead, with the messages that were waiting. */
  void putOn(WhatsAppConversation chat, Lead lead) {
    chat.placeOn(lead);
    jdbc.update(
        "UPDATE lead_messages SET lead_id = ? WHERE conversation_id = ? AND lead_id IS NULL",
        lead.getId(),
        chat.getId());
  }

  LeadCaptureService.Enquiry enquiry(
      WhatsAppConversation chat, long dealership, Long staff, Instant now) {
    String name = chat.getProfileName();
    String[] parts = name == null ? new String[0] : name.trim().split("\\s+", 2);
    return new LeadCaptureService.Enquiry(
        parts.length > 0 ? cut(parts[0]) : null,
        parts.length > 1 ? cut(parts[1]) : null,
        null,
        chat.getCustomerPhone(),
        null,
        source(),
        dealership,
        identity.siteForNewRecords(dealership, staff),
        false,
        now,
        staff);
  }

  /** The first line of a new lead's history, and its audit row. */
  void opened(Lead lead, Instant now, Long staff) {
    history.save(
        new LeadStageHistory(lead.getId(), null, lead.getStage().getId(), now, staff, "whatsapp")
            .in(null, lead.getSiteId()));
    audit.record(
        AuditAction.LEAD_CREATED, "LEAD", lead.getId(), null, "lead created from WhatsApp", null);
  }

  LeadSource source() {
    return sources
        .findByCodeAndActiveTrue(SOURCE)
        .or(() -> sources.findByCodeAndActiveTrue("OTHER"))
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "No WhatsApp lead source"));
  }

  static boolean same(Lead a, Lead b) {
    return a != null && b != null && a.getId().equals(b.getId());
  }

  private static String cut(String value) {
    return value.length() > 80 ? value.substring(0, 80) : value;
  }

  private static String e164(String digits) {
    return digits == null || !digits.matches("\\+?\\d{7,15}")
        ? null
        : digits.startsWith("+") ? digits : "+" + digits;
  }

  // ------------------------------------------------------------------ what became of our messages

  /** A later step never goes back to an earlier one, in whatever order Meta reports them. */
  private static final Map<String, Integer> STEP =
      Map.of(
          "QUEUED",
          0,
          "UNCONFIRMED",
          0,
          "ACCEPTED",
          1,
          "SENT",
          2,
          "FAILED",
          3,
          "DELIVERED",
          4,
          "READ",
          5);

  @Override
  @Transactional
  public boolean progress(Progress p) {
    record Held(long id, String status, boolean ours) {}
    long dealership = dealership();
    List<Held> found =
        jdbc.query(
            "SELECT m.id, m.send_status, m.direction = 'OUTBOUND' AS ours FROM lead_messages m"
                + " JOIN whatsapp_message_details d ON d.message_id = m.id"
                + " WHERE m.dealership_id = ? AND (d.wa_message_id = ?"
                + " OR (d.wa_message_id IS NULL AND m.client_ref::text = ?))"
                + " FOR UPDATE OF m",
            (rs, i) -> new Held(rs.getLong(1), rs.getString(2), rs.getBoolean(3)),
            dealership,
            p.messageId(),
            p.clientRef());
    if (found.isEmpty() || !found.get(0).ours()) {
      return false;
    }
    Held message = found.get(0);
    String next =
        switch (p.status()) {
          case "sent" -> "SENT";
          case "delivered" -> "DELIVERED";
          case "read", "played" -> "READ";
          case "failed" -> "FAILED";
          default -> null;
        };
    if (next == null) {
      return true;
    }
    Timestamp at = Timestamp.from(p.at() == null ? clock.instant() : p.at());
    String column =
        switch (next) {
          case "SENT" -> "sent_at";
          case "DELIVERED" -> "delivered_at";
          case "READ" -> "read_at";
          default -> "failed_at";
        };
    jdbc.update(
        "UPDATE whatsapp_message_details SET wa_message_id = COALESCE(wa_message_id, ?),"
            + " error_code = COALESCE(?, error_code), "
            + column
            + " = COALESCE("
            + column
            + ", ?) WHERE message_id = ?",
        p.messageId(),
        p.errorCode(),
        at,
        message.id());
    if (STEP.get(next) > STEP.getOrDefault(message.status(), 0)) {
      jdbc.update(
          "UPDATE lead_messages SET send_status = ?, failure_reason = ? WHERE id = ?",
          next,
          "FAILED".equals(next) ? reason(p.reason()) : null,
          message.id());
    }
    return true;
  }

  /** Somebody blocked in Cargem; {@code id} is the chat's. */
  record Blocked(long id, WhatsAppGateway.Recipient person) {}

  @Override
  public int blockWaiting() {
    if (!gateway.sending()) {
      return 0;
    }
    int done = 0;
    for (Blocked chat :
        jdbc.query(
            "SELECT id, customer_phone, wa_user_id FROM whatsapp_conversations"
                + " WHERE dealership_id = ? AND phone_number_id = ? AND intake_state = 'BLOCKED'"
                + " AND meta_blocked_at IS NULL AND last_inbound_at > ?"
                + " AND (meta_refused_at IS NULL OR last_inbound_at > meta_refused_at)"
                + " ORDER BY id LIMIT 20",
            (rs, i) ->
                new Blocked(
                    rs.getLong(1), new WhatsAppGateway.Recipient(rs.getString(2), rs.getString(3))),
            dealership(),
            gateway.phoneNumberId(),
            Timestamp.from(clock.instant().minus(Duration.ofHours(24))))) {
      done += blockAtMeta(chat).outcome() == WhatsAppGateway.Block.DONE ? 1 : 0;
    }
    return done;
  }

  /** Asks Meta, outside a transaction, to block somebody, and notes the answer. */
  WhatsAppGateway.Blocking blockAtMeta(Blocked chat) {
    WhatsAppGateway.Blocking answer = gateway.block(chat.person(), true);
    boolean done = answer.outcome() == WhatsAppGateway.Block.DONE;
    if (done || answer.outcome() == WhatsAppGateway.Block.REFUSED) {
      int noted =
          jdbc.update(
              "UPDATE whatsapp_conversations SET "
                  + (done ? "meta_blocked_at" : "meta_refused_at")
                  + " = ?, version = version + 1 WHERE id = ? AND intake_state = 'BLOCKED'",
              Timestamp.from(clock.instant()),
              chat.id());
      if (done && noted == 0) {
        // Somebody unblocked them while Meta was being asked.
        gateway.block(chat.person(), false);
      }
    }
    return answer;
  }

  @Override
  public int fetchFiles() {
    return media.fetchWaiting(dealership());
  }

  @Override
  public long filesWaiting() {
    return media.waiting(dealership());
  }

  @Override
  @Transactional
  public int expireUnanswered() {
    return jdbc.update(
        "UPDATE lead_messages SET send_status = 'UNCONFIRMED' WHERE dealership_id = ?"
            + " AND conversation_id IS NOT NULL AND send_status = 'QUEUED' AND occurred_at < ?",
        dealership(),
        Timestamp.from(clock.instant().minus(Duration.ofMinutes(2))));
  }

  static String reason(String text) {
    String value = text == null || text.isBlank() ? "WhatsApp did not deliver it" : text;
    return value.length() > 255 ? value.substring(0, 255) : value;
  }

  private boolean exists(long dealership, String messageId) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM whatsapp_message_details"
                + " WHERE dealership_id = ? AND wa_message_id = ?)",
            Boolean.class,
            dealership,
            messageId));
  }

  private static long dealership() {
    return CurrentDealership.get()
        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }
}
