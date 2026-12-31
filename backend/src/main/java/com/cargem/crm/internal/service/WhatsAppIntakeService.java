package com.cargem.crm.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppCandidate;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppIntakeChat;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppIntakeDecided;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppIntakeItem;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppIntakeList;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppMatch;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppMessage;
import com.cargem.crm.api.WhatsAppChatDtos.WhatsAppPlaced;
import com.cargem.crm.api.WhatsAppGateway;
import com.cargem.crm.api.WhatsAppKeptCalls;
import com.cargem.crm.internal.domain.WhatsAppConversation;
import com.cargem.crm.internal.domain.WhatsAppConversation.Hold;
import com.cargem.crm.internal.domain.WhatsAppConversation.Intake;
import com.cargem.crm.internal.repo.WhatsAppConversationRepository;
import com.cargem.platform.api.FileStorage;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * WhatsApp Intake (ADR-170): chats of people Cargem does not know wait here for someone who may
 * assign leads, who makes a lead of one, puts it in junk, blocks the person or erases it. Only a
 * stranger's chat is put away or erased, never one of a customer.
 */
@Service
public class WhatsAppIntakeService {

  private static final int PAGE = 30;
  private static final int MESSAGES = 100;

  /**
   * Registrations since 2001; older kinds look too much like words to offer them. "SE10 and" is
   * where somebody lives.
   */
  private static final Pattern REGISTRATION =
      Pattern.compile(
          "(?i)\\b([a-z]{2}[0-9]{2})"
              + "(?: ?(?!(?:and|are|but|can|for|has|near|not|now|the|was|you)\\b))([a-z]{3})\\b");

  private static final Pattern EMAIL =
      Pattern.compile("[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}");

  /** A message nobody has put on a lead: what the chat said before, on a lead, is not shown. */
  private static final String WAITING = "m.conversation_id = ? AND m.lead_id IS NULL";

  private final WhatsAppChatService chats;
  private final WhatsAppInboxService inbox;
  private final WhatsAppGateway gateway;
  private final WhatsAppKeptCalls keptCalls;
  private final WhatsAppConversationRepository conversations;
  private final LeadService leads;
  private final FileStorage storage;
  private final AuditPort audit;
  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final Clock clock;

  public WhatsAppIntakeService(
      WhatsAppChatService chats,
      WhatsAppInboxService inbox,
      WhatsAppGateway gateway,
      WhatsAppKeptCalls keptCalls,
      WhatsAppConversationRepository conversations,
      LeadService leads,
      FileStorage storage,
      AuditPort audit,
      JdbcTemplate jdbc,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.chats = chats;
    this.inbox = inbox;
    this.gateway = gateway;
    this.keptCalls = keptCalls;
    this.conversations = conversations;
    this.leads = leads;
    this.storage = storage;
    this.audit = audit;
    this.jdbc = jdbc;
    this.tx = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  // ------------------------------------------------------------------ reading

  private record Row(WhatsAppIntakeItem item, Long reviewer) {}

  private static final String ITEM =
      "SELECT c.public_id::text, c.intake_state, c.profile_name, c.customer_phone, c.hold_reason,"
          + " (SELECT min(m.occurred_at) FROM lead_messages m WHERE m.conversation_id = c.id"
          + "   AND m.lead_id IS NULL AND m.direction = 'INBOUND') AS since,"
          + " COALESCE(l.occurred_at, c.last_message_at) AS last_at, l.body, l.direction,"
          + " c.reviewed_by, c.reviewed_at,"
          + " c.meta_blocked_at"
          + " FROM whatsapp_conversations c"
          + " LEFT JOIN LATERAL (SELECT LEFT(m.body, 200) AS body, m.direction, m.occurred_at"
          + "   FROM lead_messages m WHERE m.conversation_id = c.id AND m.lead_id IS NULL"
          + "   ORDER BY m.occurred_at DESC, m.id DESC LIMIT 1) l ON true"
          + " WHERE c.dealership_id = ? AND c.intake_state = ?";

  /** EP-WA-015: one tab, newest first; {@code search} looks at name, number and every message. */
  @Transactional(readOnly = true)
  public WhatsAppIntakeList list(String state, String search, int page) {
    chats.requireAll();
    long dealership = leads.currentDealershipId();
    List<Object> args = new ArrayList<>(List.of(dealership, tab(state).name()));
    String words = search == null ? "" : search.trim();
    if (words.length() > 100) {
      throw WhatsAppChatService.invalid("Search for at most 100 characters");
    }
    StringBuilder sql = new StringBuilder(ITEM);
    if (words.length() >= 2) {
      String like = "%" + ActivityService.likeLiteral(words) + "%";
      String tail = LeadCaptureService.phoneTail(words);
      sql.append(" AND (c.profile_name ILIKE ? OR c.customer_phone LIKE ?")
          .append(" OR EXISTS (SELECT 1 FROM lead_messages s WHERE s.conversation_id = c.id")
          .append("   AND s.lead_id IS NULL AND s.body ILIKE ?))");
      args.add(like);
      args.add(tail == null ? null : "%" + tail + "%");
      args.add(like);
    }
    sql.append(" ORDER BY last_at DESC, c.id DESC LIMIT ? OFFSET ?");
    args.add(PAGE + 1);
    args.add((long) Math.max(0, page) * PAGE);
    List<WhatsAppIntakeItem> items =
        named(jdbc.query(sql.toString(), (rs, i) -> row(rs), args.toArray()));
    boolean more = items.size() > PAGE;
    Map<String, Integer> counts = new java.util.HashMap<>();
    jdbc.query(
        "SELECT intake_state, count(*) FROM whatsapp_conversations"
            + " WHERE dealership_id = ? AND intake_state IS NOT NULL GROUP BY intake_state",
        rs -> {
          counts.put(rs.getString(1), rs.getInt(2));
        },
        dealership);
    return new WhatsAppIntakeList(
        more ? items.subList(0, PAGE) : items,
        more,
        counts.getOrDefault("NEW", 0),
        counts.getOrDefault("JUNK", 0),
        counts.getOrDefault("BLOCKED", 0));
  }

  /** EP-WA-016: one chat, its newest messages, and what they offer for the lead. */
  @Transactional(readOnly = true)
  public WhatsAppIntakeChat chat(String conversationId) {
    chats.requireAll();
    WhatsAppConversation chat = require(conversationId);
    WhatsAppIntakeItem item =
        named(
                jdbc.query(
                    ITEM + " AND c.id = ?",
                    (rs, i) -> row(rs),
                    leads.currentDealershipId(),
                    chat.getIntake().name(),
                    chat.getId()))
            .get(0);
    List<WhatsAppMessage> messages = chats.read(WAITING, new Object[] {chat.getId()}, MESSAGES + 1);
    boolean earlier = messages.size() > MESSAGES;
    List<WhatsAppCandidate> candidates = chats.candidates(chat);
    LeadCaptureService.Enquiry known =
        inbox.enquiry(chat, leads.currentDealershipId(), chats.actor(), clock.instant());
    return new WhatsAppIntakeChat(
        chat.getHold() == Hold.AMBIGUOUS && candidates.size() < 2 ? noLongerShared(item) : item,
        stranger(chat, candidates),
        known.firstName(),
        known.lastName(),
        found(REGISTRATION, messages, m -> (m.group(1) + m.group(2)).toUpperCase(Locale.ROOT)),
        found(EMAIL, messages, m -> m.group().toLowerCase(Locale.ROOT)),
        earlier,
        earlier ? messages.subList(1, messages.size()) : messages,
        candidates);
  }

  /** A number was corrected since the chat was held: at most one customer has it now. */
  private static WhatsAppIntakeItem noLongerShared(WhatsAppIntakeItem i) {
    return new WhatsAppIntakeItem(
        i.conversationId(),
        i.state(),
        i.person(),
        i.phone(),
        null,
        i.since(),
        i.lastAt(),
        i.snippet(),
        i.reviewedBy(),
        i.reviewedAt(),
        i.atMeta());
  }

  /** The last one the customer wrote; what staff wrote is not theirs. */
  private static String found(
      Pattern what,
      List<WhatsAppMessage> messages,
      java.util.function.Function<Matcher, String> as) {
    for (int i = messages.size() - 1; i >= 0; i--) {
      Matcher m = what.matcher(messages.get(i).text());
      if ("INBOUND".equals(messages.get(i).direction()) && m.find()) {
        return as.apply(m);
      }
    }
    return null;
  }

  private static Row row(ResultSet rs) throws SQLException {
    String state = rs.getString("intake_state");
    String body = rs.getString("body");
    return new Row(
        new WhatsAppIntakeItem(
            rs.getString("public_id"),
            state,
            rs.getString("profile_name"),
            rs.getString("customer_phone"),
            rs.getString("hold_reason"),
            instant(rs, "since"),
            instant(rs, "last_at"),
            body == null
                ? null
                : ("OUTBOUND".equals(rs.getString("direction")) ? "Staff: " : "")
                    + body.replaceAll("\\s+", " ").strip(),
            null,
            instant(rs, "reviewed_at"),
            "BLOCKED".equals(state) ? rs.getTimestamp("meta_blocked_at") != null : null),
        rs.getObject("reviewed_by", Long.class));
  }

  private List<WhatsAppIntakeItem> named(List<Row> rows) {
    Map<Long, String> names =
        leads.displayNames(
            rows.stream().map(Row::reviewer).filter(Objects::nonNull).distinct().toList());
    return rows.stream()
        .map(
            r ->
                new WhatsAppIntakeItem(
                    r.item().conversationId(),
                    r.item().state(),
                    r.item().person(),
                    r.item().phone(),
                    r.item().reason(),
                    r.item().since(),
                    r.item().lastAt(),
                    r.item().snippet(),
                    r.reviewer() == null ? null : names.get(r.reviewer()),
                    r.item().reviewedAt(),
                    r.item().atMeta()))
        .toList();
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp value = rs.getTimestamp(column);
    return value == null ? null : value.toInstant();
  }

  // ------------------------------------------------------------------ deciding

  /**
   * EP-WA-019: makes a lead of the chat or puts it on a customer, as EP-WA-009, but only while it
   * is here: when two people decide at once, the second is told instead of making a second
   * customer.
   */
  @Transactional
  public WhatsAppPlaced place(String conversationId, WhatsAppMatch request) {
    chats.requireAll();
    locked(conversationId);
    return chats.match(conversationId, request);
  }

  /** EP-WA-017: to junk, blocked, or back to new. Meta is asked outside a transaction. */
  public WhatsAppIntakeDecided decide(String conversationId, String state) {
    chats.requireAll();
    return switch (tab(state)) {
      case NEW -> takeBack(conversationId);
      case JUNK -> {
        putAway(conversationId, Intake.JUNK, "put in junk");
        yield new WhatsAppIntakeDecided(state, null);
      }
      case BLOCKED -> {
        WhatsAppGateway.Blocking answer =
            inbox.blockAtMeta(putAway(conversationId, Intake.BLOCKED, "blocked"));
        yield new WhatsAppIntakeDecided(
            state,
            switch (answer.outcome()) {
              case DONE -> null;
              case OFF -> "Blocked in Cargem only. " + answer.reason();
              case NOT_NOW ->
                  "Blocked in Cargem only. " + answer.reason() + " Cargem tries again by itself.";
              case REFUSED ->
                  "Blocked in Cargem only. "
                      + answer.reason()
                      + " Cargem asks again when they write.";
            });
      }
    };
  }

  private WhatsAppInboxService.Blocked putAway(String conversationId, Intake to, String what) {
    return tx.execute(
        s -> {
          WhatsAppConversation chat = locked(conversationId);
          if (chat.isBlocked() && to != Intake.BLOCKED) {
            throw WhatsAppChatService.invalid("This person is blocked. Unblock them first.");
          }
          requireStranger(chat);
          if (chat.getIntake() != to) {
            chat.reviewed(to, chats.actor(), clock.instant());
            conversations.save(chat);
            audited(chat, what);
          }
          return new WhatsAppInboxService.Blocked(chat.getId(), person(chat));
        });
  }

  /** Out of junk, or unblocked: at Meta first, so that nobody is called unblocked who is not. */
  private WhatsAppIntakeDecided takeBack(String conversationId) {
    record Before(WhatsAppGateway.Recipient person, boolean blocked, boolean atMeta) {}
    Before before =
        tx.execute(
            s -> {
              WhatsAppConversation chat = locked(conversationId);
              return new Before(person(chat), chat.isBlocked(), chat.getMetaBlockedAt() != null);
            });
    String note = null;
    if (before.blocked()) {
      // Asked also when Meta is not known to block them: its answer may have been lost.
      WhatsAppGateway.Blocking answer = gateway.block(before.person(), false);
      if (before.atMeta() && answer.outcome() != WhatsAppGateway.Block.DONE) {
        if (answer.outcome() != WhatsAppGateway.Block.REFUSED) {
          throw WhatsAppChatService.invalid(
              "They are still blocked. " + answer.reason() + " Try again later.");
        }
        // Meta does not say what it answers for somebody it does not block any more, for example
        // because they were unblocked on the phone. Nobody stays stuck here for that.
        note =
            "Unblocked in Cargem. " + answer.reason() + " They may still be blocked on WhatsApp.";
      }
    }
    tx.executeWithoutResult(
        s -> {
          WhatsAppConversation chat = locked(conversationId);
          if (chat.getIntake() == Intake.NEW) {
            return;
          }
          audited(chat, chat.isBlocked() ? "unblocked" : "taken out of junk");
          if (messagesOf(chat, " AND lead_id IS NULL") == 0) {
            // Its messages were deleted, so there is nothing to look at.
            leaveIntake(chat);
            return;
          }
          chat.reviewed(Intake.NEW, chats.actor(), clock.instant());
          conversations.save(chat);
        });
    return new WhatsAppIntakeDecided(Intake.NEW.name(), note);
  }

  /**
   * EP-WA-018: erases the messages and files of a chat in junk or blocked, also from the calls kept
   * as Meta sent them. A blocked person stays blocked. What is on a lead is not touched.
   */
  @Transactional
  public void delete(String conversationId) {
    chats.requireAll();
    WhatsAppConversation chat = locked(conversationId);
    if (chat.getIntake() == Intake.NEW) {
      throw new DomainException(
          ErrorCode.DELETE_NOT_PERMITTED, "Put the chat in junk or block the person first.");
    }
    requireStranger(chat);
    // The files' rows first: one that is being fetched just now is waited for, and erased as well.
    jdbc
        .queryForList(
            "DELETE FROM whatsapp_media f USING lead_messages m WHERE m.id = f.message_id AND "
                + WAITING
                + " RETURNING f.stored_file_id",
            Long.class,
            chat.getId())
        .stream()
        .filter(Objects::nonNull)
        .forEach(storage::erase);
    record Written(String metaId, Instant at) {}
    List<Written> written =
        jdbc.query(
            "SELECT d.wa_message_id, m.occurred_at FROM lead_messages m"
                + " LEFT JOIN whatsapp_message_details d ON d.message_id = m.id WHERE "
                + WAITING,
            (rs, i) -> new Written(rs.getString(1), rs.getTimestamp(2).toInstant()),
            chat.getId());
    jdbc.update("DELETE FROM lead_messages m WHERE " + WAITING, chat.getId());
    written.stream()
        .map(Written::at)
        .min(Instant::compareTo)
        .ifPresent(
            first ->
                keptCalls.forget(
                    leads.currentDealershipId(),
                    person(chat),
                    written.stream().map(Written::metaId).filter(Objects::nonNull).toList(),
                    first));
    audit.record(
        AuditAction.WHATSAPP_CHAT_DELETED,
        "WHATSAPP_CHAT",
        chat.getId(),
        null,
        "messages deleted",
        Map.of("messages", written.size()));
    if (!chat.isBlocked()) {
      leaveIntake(chat);
    }
  }

  /**
   * Nothing of it waits any more. The chat goes too, unless earlier messages of it are on a lead,
   * or WhatsApp gave the number to this person: without it, what they write next would go to the
   * customer who had the number before.
   */
  private void leaveIntake(WhatsAppConversation chat) {
    if (messagesOf(chat, "") == 0 && chat.getHold() != Hold.NUMBER_REUSED) {
      conversations.delete(chat);
      return;
    }
    chat.leaveIntake();
    conversations.save(chat);
  }

  private static WhatsAppGateway.Recipient person(WhatsAppConversation chat) {
    return new WhatsAppGateway.Recipient(chat.getCustomerPhone(), chat.getWaUserId());
  }

  private int messagesOf(WhatsAppConversation chat, String which) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM lead_messages WHERE conversation_id = ?" + which,
        Integer.class,
        chat.getId());
  }

  private void audited(WhatsAppConversation chat, String what) {
    audit.record(
        AuditAction.WHATSAPP_CHAT_REVIEWED, "WHATSAPP_CHAT", chat.getId(), null, what, null);
  }

  private WhatsAppConversation locked(String conversationId) {
    inbox.oneAtATime(leads.currentDealershipId());
    return require(conversationId);
  }

  private WhatsAppConversation require(String conversationId) {
    return conversations
        .findByPublicId(WhatsAppChatService.uuid(conversationId))
        .filter(c -> c.getIntake() != null)
        .orElseThrow(
            () -> new DomainException(ErrorCode.NOT_FOUND, "This chat is not in intake any more"));
  }

  /** No customer has the number, or WhatsApp gave it to somebody else. */
  private static boolean stranger(WhatsAppConversation chat, List<WhatsAppCandidate> candidates) {
    return candidates.isEmpty() || chat.getHold() == Hold.NUMBER_REUSED;
  }

  private void requireStranger(WhatsAppConversation chat) {
    List<WhatsAppCandidate> candidates = chats.candidates(chat);
    if (!stranger(chat, candidates)) {
      throw WhatsAppChatService.invalid(
          "This is the number of "
              + candidates.get(0).name()
              + ", a customer. Put the chat on their lead.");
    }
  }

  private static Intake tab(String state) {
    try {
      return state == null || state.isBlank() ? Intake.NEW : Intake.valueOf(state);
    } catch (IllegalArgumentException ex) {
      throw WhatsAppChatService.invalid("Unknown tab");
    }
  }
}
