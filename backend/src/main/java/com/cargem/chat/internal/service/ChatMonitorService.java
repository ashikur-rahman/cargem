package com.cargem.chat.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.chat.api.ChatDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only chat monitoring for {@code chat.monitor} (EP-CHAT-020…025, CHAT-R-10, ADR-127). Nothing
 * here writes chat data. Opening a conversation, reading its messages and searching by keyword are
 * audited in the same transaction, with ids only and never message content.
 */
@Service
public class ChatMonitorService {

  static final int PAGE = 25;
  private static final String ENTITY = "CHAT_CONVERSATION";

  private final JdbcTemplate jdbc;
  private final ChatAccess access;
  private final ChatService chats;
  private final AuditPort audit;

  public ChatMonitorService(
      JdbcTemplate jdbc, ChatAccess access, ChatService chats, AuditPort audit) {
    this.jdbc = jdbc;
    this.access = access;
    this.chats = chats;
    this.audit = audit;
  }

  // --- EP-CHAT-020

  @Transactional(readOnly = true)
  public ChatDtos.MonitorConversations conversations(
      String type, Long personId, String group, LocalDate day, Integer page) {
    long d = access.me().dealershipId();
    StringBuilder where = new StringBuilder(" WHERE c.dealership_id = ?");
    List<Object> args = new ArrayList<>(List.of(d));
    if (type != null && !type.isBlank()) {
      String kind = type.toUpperCase(Locale.ROOT);
      if (!kind.equals("PRIVATE") && !kind.equals("GROUP")) {
        throw new DomainException(ErrorCode.VALIDATION_FAILED, "Type is PRIVATE or GROUP.");
      }
      where.append(" AND c.kind = ?");
      args.add(kind);
    }
    if (personId != null) {
      where.append(
          " AND EXISTS (SELECT 1 FROM chat_participants p WHERE p.conversation_id = c.id"
              + " AND p.user_id = ?)");
      args.add(personId);
    }
    if (group != null && !group.isBlank()) {
      where.append(" AND c.kind = 'GROUP' AND c.name ILIKE ? ESCAPE '\\'");
      args.add("%" + like(group.strip()) + "%");
    }
    if (day != null) {
      where.append(
          " AND EXISTS (SELECT 1 FROM chat_messages m WHERE m.conversation_id = c.id"
              + " AND m.sent_day = ?)");
      args.add(day);
    }
    long total =
        jdbc.queryForObject(
            "SELECT count(*) FROM chat_conversations c" + where, Long.class, args.toArray());
    int p = page == null ? 0 : Math.max(0, page);
    List<Object> pageArgs = new ArrayList<>(args);
    pageArgs.add(PAGE);
    pageArgs.add((long) p * PAGE);
    record Row(long id, String kind, String name, Instant created, Instant last, long messages) {}
    List<Row> rows =
        jdbc.query(
            "SELECT c.id, c.kind, c.name, c.created_at, c.last_message_at,"
                + " (SELECT count(*) FROM chat_messages m WHERE m.conversation_id = c.id) AS messages"
                + " FROM chat_conversations c"
                + where
                + " ORDER BY COALESCE(c.last_message_at, c.created_at) DESC, c.id DESC LIMIT ? OFFSET ?",
            (rs, i) ->
                new Row(
                    rs.getLong(1),
                    rs.getString(2),
                    rs.getString(3),
                    rs.getTimestamp(4).toInstant(),
                    ChatAccess.instant(rs.getTimestamp(5)),
                    rs.getLong(6)),
            pageArgs.toArray());
    Map<Long, List<Long>> members = new HashMap<>();
    Set<Long> ids = new HashSet<>();
    for (Row r : rows) {
      List<Long> people =
          jdbc.queryForList(
              "SELECT user_id FROM chat_participants WHERE conversation_id = ? AND dealership_id = ?"
                  + " ORDER BY left_at NULLS FIRST, joined_at, user_id",
              Long.class,
              r.id(),
              d);
      members.put(r.id(), people);
      ids.addAll(people);
    }
    Map<Long, String> names = access.names(ids, d);
    List<ChatDtos.MonitorConversation> list = new ArrayList<>();
    for (Row r : rows) {
      List<ChatDtos.Person> people =
          members.get(r.id()).stream()
              .map(u -> new ChatDtos.Person(u, names.getOrDefault(u, "")))
              .toList();
      String name =
          "GROUP".equals(r.kind())
              ? r.name()
              : String.join(" and ", people.stream().map(ChatDtos.Person::name).toList());
      list.add(
          new ChatDtos.MonitorConversation(
              r.id(), r.kind(), name, people, r.created(), r.last(), r.messages()));
    }
    return new ChatDtos.MonitorConversations(list, p, pages(total), total);
  }

  // --- EP-CHAT-021

  @Transactional
  public ChatDtos.ConversationDetail detail(long conversationId) {
    long d = access.me().dealershipId();
    String kind = kindOf(conversationId, d);
    audit.record(
        AuditAction.CHAT_CONVERSATION_MONITORED,
        ENTITY,
        conversationId,
        null,
        null,
        Map.of("view", "detail", "kind", kind));
    return chats.describe(conversationId, d, 0L, false, false, null);
  }

  // --- EP-CHAT-022

  @Transactional
  public ChatDtos.Messages messages(long conversationId, LocalDate day, Long before) {
    long d = access.me().dealershipId();
    String kind = kindOf(conversationId, d);
    Map<String, Object> changes = new LinkedHashMap<>();
    changes.put("view", "messages");
    changes.put("kind", kind);
    if (day != null) {
      changes.put("day", day.toString());
    }
    audit.record(
        AuditAction.CHAT_CONVERSATION_MONITORED, ENTITY, conversationId, null, null, changes);
    return chats.read(conversationId, d, 0L, null, before, null, day, ChatService.MAX_PAGE);
  }

  // --- EP-CHAT-023

  @Transactional
  public ChatDtos.SearchResults search(String query, LocalDate day, Integer page) {
    long d = access.me().dealershipId();
    String q = query == null ? "" : query.strip();
    if (q.length() < 2 || q.length() > 100) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Search for 2 to 100 characters.");
    }
    Map<String, Object> changes = new LinkedHashMap<>();
    changes.put("keyword", true);
    if (day != null) {
      changes.put("day", day.toString());
    }
    audit.record(AuditAction.CHAT_MESSAGES_SEARCHED, "CHAT_MESSAGE", null, null, null, changes);
    String where =
        " WHERE m.dealership_id = ? AND m.body ILIKE ? ESCAPE '\\'"
            + (day == null ? "" : " AND m.sent_day = ?");
    List<Object> args = new ArrayList<>(List.of(d, "%" + like(q) + "%"));
    if (day != null) {
      args.add(day);
    }
    long total =
        jdbc.queryForObject(
            "SELECT count(*) FROM chat_messages m" + where, Long.class, args.toArray());
    int p = page == null ? 0 : Math.max(0, page);
    List<Object> pageArgs = new ArrayList<>(args);
    pageArgs.add(PAGE);
    pageArgs.add((long) p * PAGE);
    record Row(
        long id, long conv, String kind, String name, long sender, String body, Instant at) {}
    List<Row> rows =
        jdbc.query(
            "SELECT m.id, m.conversation_id, c.kind, c.name, m.sender_id, m.body, m.sent_at"
                + " FROM chat_messages m JOIN chat_conversations c ON c.id = m.conversation_id"
                + where
                + " ORDER BY m.id DESC LIMIT ? OFFSET ?",
            (rs, i) ->
                new Row(
                    rs.getLong(1),
                    rs.getLong(2),
                    rs.getString(3),
                    rs.getString(4),
                    rs.getLong(5),
                    rs.getString(6),
                    rs.getTimestamp(7).toInstant()),
            pageArgs.toArray());
    Set<Long> ids = new HashSet<>();
    rows.forEach(r -> ids.add(r.sender()));
    Map<Long, List<Long>> privatePeople = new HashMap<>();
    for (Row r : rows) {
      if ("PRIVATE".equals(r.kind()) && !privatePeople.containsKey(r.conv())) {
        List<Long> people =
            jdbc.queryForList(
                "SELECT user_id FROM chat_participants WHERE conversation_id = ? ORDER BY user_id",
                Long.class,
                r.conv());
        privatePeople.put(r.conv(), people);
        ids.addAll(people);
      }
    }
    Map<Long, String> names = access.names(ids, d);
    List<ChatDtos.SearchHit> hits =
        rows.stream()
            .map(
                r ->
                    new ChatDtos.SearchHit(
                        r.id(),
                        r.conv(),
                        r.kind(),
                        "GROUP".equals(r.kind())
                            ? r.name()
                            : String.join(
                                " and ",
                                privatePeople.get(r.conv()).stream()
                                    .map(u -> names.getOrDefault(u, ""))
                                    .toList()),
                        names.getOrDefault(r.sender(), ""),
                        r.body(),
                        r.at()))
            .toList();
    return new ChatDtos.SearchResults(hits, p, pages(total), total);
  }

  // --- EP-CHAT-024

  @Transactional(readOnly = true)
  public ChatDtos.Archives archives(Integer page) {
    long d = access.me().dealershipId();
    long total =
        jdbc.queryForObject(
            "SELECT count(DISTINCT day) FROM chat_daily_archives WHERE dealership_id = ?",
            Long.class,
            d);
    int p = page == null ? 0 : Math.max(0, page);
    List<ChatDtos.ArchiveDay> days =
        jdbc.query(
            "SELECT day, count(*), sum(message_count), max(archived_at) FROM chat_daily_archives"
                + " WHERE dealership_id = ? GROUP BY day ORDER BY day DESC LIMIT ? OFFSET ?",
            (rs, i) ->
                new ChatDtos.ArchiveDay(
                    rs.getObject(1, LocalDate.class),
                    rs.getLong(2),
                    rs.getLong(3),
                    rs.getTimestamp(4).toInstant()),
            d,
            30,
            (long) p * 30);
    return new ChatDtos.Archives(days, p, (int) Math.max(1, (total + 29) / 30), total);
  }

  // --- EP-CHAT-025

  @Transactional(readOnly = true)
  public ChatDtos.MonitorPeople people() {
    IdentityPort.CurrentUser me = access.me();
    List<Long> ids =
        jdbc.queryForList(
            "SELECT DISTINCT user_id FROM chat_participants WHERE dealership_id = ?",
            Long.class,
            me.dealershipId());
    Map<Long, String> names = access.names(ids, me.dealershipId());
    return new ChatDtos.MonitorPeople(
        names.entrySet().stream()
            .map(e -> new ChatDtos.Person(e.getKey(), e.getValue()))
            .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
            .toList());
  }

  private String kindOf(long conversationId, long d) {
    return jdbc
        .queryForList(
            "SELECT kind FROM chat_conversations WHERE id = ? AND dealership_id = ?",
            String.class,
            conversationId,
            d)
        .stream()
        .findFirst()
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND));
  }

  private static int pages(long total) {
    return (int) Math.max(1, (total + PAGE - 1) / PAGE);
  }

  private static String like(String s) {
    return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
