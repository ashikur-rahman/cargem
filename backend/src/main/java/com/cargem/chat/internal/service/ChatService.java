package com.cargem.chat.internal.service;

import com.cargem.chat.api.ChatDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A person's own chat: colleagues, conversations, messages, reading and history by day
 * (EP-CHAT-001…009, EP-CHAT-014; M-CHAT CHAT-R-1…12). Messages are only ever inserted (ADR-127).
 */
@Service
public class ChatService {

  static final int DEFAULT_PAGE = 50;
  static final int MAX_PAGE = 100;
  static final int MAX_DAY = 500;
  private static final int PREVIEW = 140;

  private final JdbcTemplate jdbc;
  private final ChatAccess access;
  private final Clock clock;
  private final ChatAttachmentService attachments;

  public ChatService(
      JdbcTemplate jdbc, ChatAccess access, ChatAttachmentService attachments, Clock clock) {
    this.attachments = attachments;
    this.jdbc = jdbc;
    this.access = access;
    this.clock = clock;
  }

  // --- EP-CHAT-001

  @Transactional(readOnly = true)
  public ChatDtos.People people(String query) {
    IdentityPort.CurrentUser me = access.me();
    String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
    return new ChatDtos.People(
        access.chatters(me.dealershipId()).stream()
            .filter(s -> s.id() != me.id())
            .filter(s -> q.isEmpty() || s.name().toLowerCase(Locale.ROOT).contains(q))
            .map(s -> new ChatDtos.Person(s.id(), s.name()))
            .toList());
  }

  // --- EP-CHAT-002

  @Transactional(readOnly = true)
  public ChatDtos.Conversations conversations(String filter) {
    IdentityPort.CurrentUser me = access.me();
    long d = me.dealershipId();
    record Row(
        long id,
        String kind,
        String name,
        Long other,
        Long lastSenderId,
        String lastBody,
        Instant lastAt,
        Instant createdAt,
        long unread,
        boolean left) {}
    List<Row> rows =
        jdbc.query(
            """
            SELECT c.id, c.kind, c.name, c.created_at, p.left_at,
                   (SELECT o.user_id FROM chat_participants o
                     WHERE o.conversation_id = c.id AND o.user_id <> p.user_id LIMIT 1) AS other,
                   lm.sender_id, lm.body, lm.sent_at,
                   CASE WHEN p.left_at IS NULL THEN
                     (SELECT count(*) FROM chat_messages m
                       WHERE m.conversation_id = c.id AND m.id > p.last_read_message_id
                         AND m.sender_id <> p.user_id)
                   ELSE 0 END AS unread
            FROM chat_participants p
              JOIN chat_conversations c ON c.id = p.conversation_id AND c.dealership_id = p.dealership_id
              LEFT JOIN LATERAL (
                SELECT m.sender_id, m.body, m.sent_at FROM chat_messages m
                WHERE m.conversation_id = c.id AND (p.left_at IS NULL OR m.sent_at <= p.left_at)
                ORDER BY m.id DESC LIMIT 1) lm ON TRUE
            WHERE p.user_id = ? AND p.dealership_id = ?
            ORDER BY COALESCE(lm.sent_at, c.created_at) DESC, c.id DESC
            """,
            (rs, i) ->
                new Row(
                    rs.getLong("id"),
                    rs.getString("kind"),
                    rs.getString("name"),
                    rs.getObject("other") == null ? null : rs.getLong("other"),
                    rs.getObject("sender_id") == null ? null : rs.getLong("sender_id"),
                    rs.getString("body"),
                    ChatAccess.instant(rs.getTimestamp("sent_at")),
                    rs.getTimestamp("created_at").toInstant(),
                    rs.getLong("unread"),
                    rs.getTimestamp("left_at") != null),
            me.id(),
            d);
    Set<Long> ids = new HashSet<>();
    for (Row r : rows) {
      if (r.other() != null) {
        ids.add(r.other());
      }
      if (r.lastSenderId() != null) {
        ids.add(r.lastSenderId());
      }
    }
    Map<Long, String> names = access.names(ids, d);
    String f = filter == null ? "ALL" : filter.toUpperCase(Locale.ROOT);
    List<ChatDtos.ConversationSummary> list = new ArrayList<>();
    for (Row r : rows) {
      boolean keep =
          switch (f) {
            case "PRIVATE" -> "PRIVATE".equals(r.kind());
            case "GROUP" -> "GROUP".equals(r.kind());
            case "UNREAD" -> r.unread() > 0;
            default -> true;
          };
      if (!keep) {
        continue;
      }
      String name =
          "GROUP".equals(r.kind()) ? r.name() : names.getOrDefault(r.other(), "Colleague");
      String sender =
          r.lastSenderId() == null
              ? null
              : r.lastSenderId() == me.id() ? "You" : names.getOrDefault(r.lastSenderId(), "");
      list.add(
          new ChatDtos.ConversationSummary(
              r.id(),
              r.kind(),
              name,
              "PRIVATE".equals(r.kind()) ? r.other() : null,
              sender,
              preview(r.lastBody()),
              r.lastAt(),
              r.unread(),
              r.left()));
    }
    return new ChatDtos.Conversations(list);
  }

  private static String preview(String body) {
    if (body == null) {
      return null;
    }
    String flat = body.replaceAll("\\s+", " ").trim();
    return flat.length() <= PREVIEW ? flat : flat.substring(0, PREVIEW - 1) + "…";
  }

  // --- EP-CHAT-003

  @Transactional
  public ChatDtos.ConversationDetail startPrivate(long userId) {
    IdentityPort.CurrentUser me = access.me();
    long d = me.dealershipId();
    if (userId == me.id() || !access.canChat(userId, d)) {
      throw new DomainException(ErrorCode.CHAT_PERSON_UNAVAILABLE);
    }
    String key = Math.min(me.id(), userId) + ":" + Math.max(me.id(), userId);
    Instant now = clock.instant();
    jdbc.update(
        """
        INSERT INTO chat_conversations (dealership_id, kind, private_key, created_by, created_at, updated_at)
        VALUES (?, 'PRIVATE', ?, ?, ?, ?)
        ON CONFLICT (dealership_id, private_key) DO NOTHING
        """,
        d,
        key,
        me.id(),
        ChatAccess.ts(now),
        ChatAccess.ts(now));
    long id =
        jdbc.queryForObject(
            "SELECT id FROM chat_conversations WHERE dealership_id = ? AND private_key = ?",
            Long.class,
            d,
            key);
    for (long person : new long[] {me.id(), userId}) {
      jdbc.update(
          """
          INSERT INTO chat_participants (conversation_id, dealership_id, user_id, joined_at)
          VALUES (?, ?, ?, ?) ON CONFLICT (conversation_id, user_id) DO NOTHING
          """,
          id,
          d,
          person,
          ChatAccess.ts(now));
    }
    return detail(id);
  }

  // --- EP-CHAT-005

  @Transactional(readOnly = true)
  public ChatDtos.ConversationDetail detail(long conversationId) {
    IdentityPort.CurrentUser me = access.me();
    ChatAccess.Membership mine =
        access.requireMembership(conversationId, me.id(), me.dealershipId());
    boolean canManage =
        "GROUP".equals(mine.kind())
            && mine.current()
            && mine.manager()
            && access.mayCreateGroups(me);
    return describe(conversationId, me.dealershipId(), me.id(), canManage, mine.current(), mine);
  }

  /** The detail of any conversation of the dealership; the caller has already been checked. */
  ChatDtos.ConversationDetail describe(
      long conversationId,
      long d,
      long viewerId,
      boolean canManage,
      boolean canPost,
      ChatAccess.Membership viewer) {
    record Head(
        String kind,
        String name,
        String description,
        Instant createdAt,
        long createdBy,
        long version) {}
    Head head =
        jdbc.queryForObject(
            "SELECT kind, name, description, created_at, created_by, version"
                + " FROM chat_conversations WHERE id = ? AND dealership_id = ?",
            (rs, i) ->
                new Head(
                    rs.getString(1),
                    rs.getString(2),
                    rs.getString(3),
                    rs.getTimestamp(4).toInstant(),
                    rs.getLong(5),
                    rs.getLong(6)),
            conversationId,
            d);
    record P(long userId, boolean manager, Instant joined, Instant left) {}
    List<P> ps =
        jdbc.query(
            "SELECT user_id, is_manager, joined_at, left_at FROM chat_participants"
                + " WHERE conversation_id = ? AND dealership_id = ?"
                + " ORDER BY left_at NULLS FIRST, joined_at, user_id",
            (rs, i) ->
                new P(
                    rs.getLong(1),
                    rs.getBoolean(2),
                    rs.getTimestamp(3).toInstant(),
                    ChatAccess.instant(rs.getTimestamp(4))),
            conversationId,
            d);
    record H(String event, long user, long actor, Instant at) {}
    List<H> hs =
        jdbc.query(
            "SELECT event, user_id, actor_id, occurred_at FROM chat_membership_history"
                + " WHERE conversation_id = ? AND dealership_id = ? ORDER BY occurred_at, id",
            (rs, i) ->
                new H(
                    rs.getString(1), rs.getLong(2), rs.getLong(3), rs.getTimestamp(4).toInstant()),
            conversationId,
            d);
    Set<Long> ids = new HashSet<>();
    ids.add(head.createdBy());
    ps.forEach(p -> ids.add(p.userId()));
    hs.forEach(
        h -> {
          ids.add(h.user());
          ids.add(h.actor());
        });
    Map<Long, String> names = access.names(ids, d);
    String name = head.name();
    if ("PRIVATE".equals(head.kind())) {
      name =
          ps.stream()
              .filter(p -> p.userId() != viewerId)
              .map(p -> names.getOrDefault(p.userId(), "Colleague"))
              .reduce((a, b) -> a + " and " + b)
              .orElse("Conversation");
    }
    return new ChatDtos.ConversationDetail(
        conversationId,
        head.kind(),
        name,
        head.description(),
        head.createdAt(),
        head.createdBy(),
        names.getOrDefault(head.createdBy(), ""),
        head.version(),
        ps.stream()
            .map(
                p ->
                    new ChatDtos.Participant(
                        p.userId(),
                        names.getOrDefault(p.userId(), ""),
                        p.manager(),
                        p.joined(),
                        p.left()))
            .toList(),
        hs.stream()
            .map(
                h ->
                    new ChatDtos.HistoryEntry(
                        h.event(),
                        h.user(),
                        names.getOrDefault(h.user(), ""),
                        h.actor(),
                        names.getOrDefault(h.actor(), ""),
                        h.at()))
            .toList(),
        canManage,
        canPost,
        viewer == null ? null : viewer.leftAt());
  }

  // --- EP-CHAT-006

  @Transactional(readOnly = true)
  public ChatDtos.Messages messages(
      long conversationId, Long before, Long after, LocalDate day, Integer limit) {
    IdentityPort.CurrentUser me = access.me();
    ChatAccess.Membership mine =
        access.requireMembership(conversationId, me.id(), me.dealershipId());
    return read(
        conversationId, me.dealershipId(), me.id(), mine.leftAt(), before, after, day, limit);
  }

  /**
   * Messages of a conversation the caller may read; {@code cutoff} hides what came after leaving.
   */
  ChatDtos.Messages read(
      long conversationId,
      long d,
      long viewerId,
      Instant cutoff,
      Long before,
      Long after,
      LocalDate day,
      Integer limit) {
    int size = limit == null ? DEFAULT_PAGE : Math.max(1, Math.min(MAX_PAGE, limit));
    StringBuilder sql =
        new StringBuilder(
            "SELECT id, sender_id, body, sent_at, sent_day FROM chat_messages"
                + " WHERE conversation_id = ? AND dealership_id = ?");
    List<Object> args = new ArrayList<>(List.of(conversationId, d));
    if (cutoff != null) {
      sql.append(" AND sent_at <= ?");
      args.add(ChatAccess.ts(cutoff));
    }
    boolean ascending;
    int take;
    if (after != null) {
      sql.append(" AND id > ? ORDER BY id ASC LIMIT ?");
      args.add(after);
      take = size;
      ascending = true;
    } else if (day != null) {
      sql.append(" AND sent_day = ? ORDER BY id ASC LIMIT ?");
      args.add(day);
      take = MAX_DAY;
      ascending = true;
    } else {
      if (before != null) {
        sql.append(" AND id < ?");
        args.add(before);
      }
      sql.append(" ORDER BY id DESC LIMIT ?");
      take = size + 1;
      ascending = false;
    }
    args.add(take);
    record M(long id, long sender, String body, Instant at, LocalDate day) {}
    List<M> rows =
        new ArrayList<>(
            jdbc.query(
                sql.toString(),
                (rs, i) ->
                    new M(
                        rs.getLong(1),
                        rs.getLong(2),
                        rs.getString(3),
                        rs.getTimestamp(4).toInstant(),
                        rs.getObject(5, LocalDate.class)),
                args.toArray()));
    boolean hasEarlier = false;
    if (!ascending) {
      if (rows.size() > size) {
        hasEarlier = true;
        rows = new ArrayList<>(rows.subList(0, size));
      }
      Collections.reverse(rows);
    } else if (day != null && !rows.isEmpty()) {
      Long first = rows.get(0).id();
      hasEarlier =
          Boolean.TRUE.equals(
              jdbc.queryForObject(
                  "SELECT EXISTS (SELECT 1 FROM chat_messages WHERE conversation_id = ? AND id < ?)",
                  Boolean.class,
                  conversationId,
                  first));
    }
    Map<Long, Long> readPositions = new HashMap<>();
    jdbc.query(
        "SELECT user_id, last_read_message_id FROM chat_participants"
            + " WHERE conversation_id = ? AND dealership_id = ?",
        rs -> {
          readPositions.put(rs.getLong(1), rs.getLong(2));
        },
        conversationId,
        d);
    Set<Long> ids = new HashSet<>();
    rows.forEach(m -> ids.add(m.sender()));
    Map<Long, String> names = access.names(ids, d);
    Map<Long, List<ChatDtos.Attachment>> files =
        attachments.forMessages(rows.stream().map(M::id).toList());
    List<ChatDtos.Message> out = new ArrayList<>(rows.size());
    for (M m : rows) {
      int readBy = 0;
      for (Map.Entry<Long, Long> e : readPositions.entrySet()) {
        if (e.getKey() != m.sender() && e.getValue() >= m.id()) {
          readBy++;
        }
      }
      out.add(
          new ChatDtos.Message(
              m.id(),
              m.sender(),
              names.getOrDefault(m.sender(), ""),
              m.body(),
              m.at(),
              m.day(),
              m.sender() == viewerId,
              readBy,
              files.getOrDefault(m.id(), List.of())));
    }
    return new ChatDtos.Messages(out, hasEarlier);
  }

  // --- EP-CHAT-007

  @Transactional
  public ChatDtos.Message send(long conversationId, ChatDtos.SendMessage body) {
    return send(conversationId, body.body(), body.clientId(), List.of());
  }

  // --- EP-CHAT-015 (ADR-131)

  /**
   * Sends a message with files in one transaction: the message and every file are stored, or
   * nothing is. Text is optional when files are attached. The same clientId twice stores the
   * message and its files once.
   */
  @Transactional
  public ChatDtos.Message send(
      long conversationId,
      String rawText,
      UUID clientId,
      List<ChatAttachmentService.Upload> files) {
    IdentityPort.CurrentUser me = access.me();
    long d = me.dealershipId();
    ChatAccess.Membership mine = access.requireMembership(conversationId, me.id(), d);
    if (!mine.current()) {
      throw new DomainException(ErrorCode.CHAT_NOT_A_MEMBER);
    }
    String text = rawText == null ? "" : rawText.strip();
    if (text.isEmpty() && files.isEmpty()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Type a message.");
    }
    if (text.length() > 4000) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "A message can be at most 4,000 characters.");
    }
    if (clientId == null) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "clientId is required.");
    }
    attachments.check(files);
    if ("PRIVATE".equals(mine.kind())) {
      Long other =
          jdbc.queryForObject(
              "SELECT user_id FROM chat_participants WHERE conversation_id = ? AND user_id <> ?",
              Long.class,
              conversationId,
              me.id());
      if (other == null || !access.canChat(other, d)) {
        throw new DomainException(ErrorCode.CHAT_PERSON_UNAVAILABLE);
      }
    }
    Instant now = clock.instant();
    int inserted =
        jdbc.update(
            """
        INSERT INTO chat_messages (dealership_id, conversation_id, sender_id, body, client_id, sent_at, sent_day)
        VALUES (?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT (conversation_id, sender_id, client_id) DO NOTHING
        """,
            d,
            conversationId,
            me.id(),
            text,
            clientId,
            ChatAccess.ts(now),
            ChatAccess.londonDay(now));
    record Stored(long id, String body, Instant at, LocalDate day) {}
    Stored stored =
        jdbc.queryForObject(
            "SELECT id, body, sent_at, sent_day FROM chat_messages"
                + " WHERE conversation_id = ? AND sender_id = ? AND client_id = ?",
            (rs, i) ->
                new Stored(
                    rs.getLong(1),
                    rs.getString(2),
                    rs.getTimestamp(3).toInstant(),
                    rs.getObject(4, LocalDate.class)),
            conversationId,
            me.id(),
            clientId);
    if (inserted == 1 && !files.isEmpty()) {
      attachments.store(d, conversationId, stored.id(), me.id(), files);
    }
    jdbc.update(
        "UPDATE chat_conversations SET last_message_at = GREATEST(COALESCE(last_message_at, ?), ?)"
            + " WHERE id = ? AND dealership_id = ?",
        ChatAccess.ts(stored.at()),
        ChatAccess.ts(stored.at()),
        conversationId,
        d);
    // The sender has read what they wrote.
    jdbc.update(
        "UPDATE chat_participants SET last_read_message_id = GREATEST(last_read_message_id, ?)"
            + " WHERE conversation_id = ? AND user_id = ?",
        stored.id(),
        conversationId,
        me.id());
    return new ChatDtos.Message(
        stored.id(),
        me.id(),
        (me.firstName() + " " + me.lastName()).trim(),
        stored.body(),
        stored.at(),
        stored.day(),
        true,
        0,
        attachments.forMessages(List.of(stored.id())).getOrDefault(stored.id(), List.of()));
  }

  // --- EP-CHAT-008

  @Transactional
  public ChatDtos.Unread markRead(long conversationId, long lastMessageId) {
    IdentityPort.CurrentUser me = access.me();
    ChatAccess.Membership mine =
        access.requireMembership(conversationId, me.id(), me.dealershipId());
    if (mine.current()) {
      jdbc.update(
          """
          UPDATE chat_participants SET last_read_message_id = GREATEST(last_read_message_id,
            LEAST(?, (SELECT COALESCE(max(id), 0) FROM chat_messages WHERE conversation_id = ?)))
          WHERE conversation_id = ? AND user_id = ? AND dealership_id = ?
          """,
          lastMessageId,
          conversationId,
          conversationId,
          me.id(),
          me.dealershipId());
    }
    return unread();
  }

  // --- EP-CHAT-009

  @Transactional(readOnly = true)
  public ChatDtos.Days days(long conversationId) {
    IdentityPort.CurrentUser me = access.me();
    ChatAccess.Membership mine =
        access.requireMembership(conversationId, me.id(), me.dealershipId());
    return daysOf(conversationId, me.dealershipId(), mine.leftAt());
  }

  ChatDtos.Days daysOf(long conversationId, long d, Instant cutoff) {
    String sql =
        "SELECT sent_day, count(*) FROM chat_messages WHERE conversation_id = ? AND dealership_id = ?"
            + (cutoff == null ? "" : " AND sent_at <= ?")
            + " GROUP BY sent_day ORDER BY sent_day DESC";
    Object[] args =
        cutoff == null
            ? new Object[] {conversationId, d}
            : new Object[] {conversationId, d, ChatAccess.ts(cutoff)};
    return new ChatDtos.Days(
        jdbc.query(
            sql,
            (rs, i) -> new ChatDtos.Day(rs.getObject(1, LocalDate.class), rs.getLong(2)),
            args));
  }

  // --- EP-CHAT-014

  @Transactional(readOnly = true)
  public ChatDtos.Unread unread() {
    IdentityPort.CurrentUser me = access.me();
    List<ChatDtos.ConversationUnread> list =
        jdbc.query(
            """
            SELECT p.conversation_id,
                   (SELECT count(*) FROM chat_messages m
                     WHERE m.conversation_id = p.conversation_id AND m.id > p.last_read_message_id
                       AND m.sender_id <> p.user_id) AS unread
            FROM chat_participants p
            WHERE p.user_id = ? AND p.dealership_id = ? AND p.left_at IS NULL
            """,
            (rs, i) -> new ChatDtos.ConversationUnread(rs.getLong(1), rs.getLong(2)),
            me.id(),
            me.dealershipId());
    List<ChatDtos.ConversationUnread> withUnread =
        list.stream().filter(c -> c.unread() > 0).toList();
    return new ChatDtos.Unread(
        withUnread.stream().mapToLong(ChatDtos.ConversationUnread::unread).sum(), withUnread);
  }
}
