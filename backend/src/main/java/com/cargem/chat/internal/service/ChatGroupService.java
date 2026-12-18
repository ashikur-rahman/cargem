package com.cargem.chat.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.chat.api.ChatDtos;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chat groups (EP-CHAT-004, EP-CHAT-010…013; CHAT-R-3, CHAT-R-4, CHAT-R-5). Creating needs {@code
 * chat.create_group}; changing a group needs that and being its manager. Every change is appended
 * to {@code chat_membership_history} and audited in the same transaction, ids only.
 */
@Service
public class ChatGroupService {

  private static final String ENTITY = "CHAT_CONVERSATION";

  private final JdbcTemplate jdbc;
  private final ChatAccess access;
  private final ChatService chats;
  private final AuditPort audit;
  private final Clock clock;

  public ChatGroupService(
      JdbcTemplate jdbc, ChatAccess access, ChatService chats, AuditPort audit, Clock clock) {
    this.jdbc = jdbc;
    this.access = access;
    this.chats = chats;
    this.audit = audit;
    this.clock = clock;
  }

  // --- EP-CHAT-004

  @Transactional
  public ChatDtos.ConversationDetail create(ChatDtos.CreateGroup body) {
    IdentityPort.CurrentUser me = access.me();
    long d = me.dealershipId();
    if (!access.mayCreateGroups(me)) {
      throw new DomainException(ErrorCode.FORBIDDEN);
    }
    String name = body.name().strip();
    if (name.isEmpty()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Give the group a name.");
    }
    Set<Long> members = new LinkedHashSet<>(body.memberIds());
    members.remove(me.id());
    for (Long m : members) {
      if (m == null || !access.canChat(m, d)) {
        throw new DomainException(ErrorCode.CHAT_PERSON_UNAVAILABLE);
      }
    }
    Instant now = clock.instant();
    Long id =
        jdbc.queryForObject(
            """
            INSERT INTO chat_conversations (dealership_id, kind, name, description, created_by, created_at, updated_at)
            VALUES (?, 'GROUP', ?, ?, ?, ?, ?) RETURNING id
            """,
            Long.class,
            d,
            name,
            blankToNull(body.description()),
            me.id(),
            ChatAccess.ts(now),
            ChatAccess.ts(now));
    insertParticipant(id, d, me.id(), true, now);
    history(id, d, me.id(), "CREATED", me.id(), now);
    for (Long m : members) {
      insertParticipant(id, d, m, false, now);
      history(id, d, m, "ADDED", me.id(), now);
    }
    audit.record(
        AuditAction.CHAT_GROUP_CREATED,
        ENTITY,
        id,
        null,
        null,
        Map.of("members", members.size() + 1));
    return chats.detail(id);
  }

  // --- EP-CHAT-010

  @Transactional
  public ChatDtos.ConversationDetail update(long groupId, ChatDtos.UpdateGroup body) {
    IdentityPort.CurrentUser me = requireManager(groupId);
    long d = me.dealershipId();
    record Head(String name, String description, long version) {}
    Head head =
        jdbc.queryForObject(
            "SELECT name, description, version FROM chat_conversations"
                + " WHERE id = ? AND dealership_id = ? FOR UPDATE",
            (rs, i) -> new Head(rs.getString(1), rs.getString(2), rs.getLong(3)),
            groupId,
            d);
    if (head.version() != body.version()) {
      throw new DomainException(ErrorCode.VERSION_CONFLICT);
    }
    String name = body.name() == null ? head.name() : body.name().strip();
    if (name.isEmpty()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Give the group a name.");
    }
    String description =
        body.description() == null ? head.description() : blankToNull(body.description());
    Map<String, Object> changes = new LinkedHashMap<>();
    if (!name.equals(head.name())) {
      changes.put("name", true);
    }
    if (!Objects.equals(description, head.description())) {
      changes.put("description", true);
    }
    if (!changes.isEmpty()) {
      jdbc.update(
          "UPDATE chat_conversations SET name = ?, description = ?, version = version + 1,"
              + " updated_at = ? WHERE id = ? AND dealership_id = ?",
          name,
          description,
          ChatAccess.ts(clock.instant()),
          groupId,
          d);
      audit.record(AuditAction.CHAT_GROUP_CHANGED, ENTITY, groupId, null, null, changes);
    }
    return chats.detail(groupId);
  }

  // --- EP-CHAT-011

  @Transactional
  public ChatDtos.ConversationDetail addMember(long groupId, long userId) {
    IdentityPort.CurrentUser me = requireManager(groupId);
    long d = me.dealershipId();
    lock(groupId, d);
    if (!access.canChat(userId, d)) {
      throw new DomainException(ErrorCode.CHAT_PERSON_UNAVAILABLE);
    }
    Instant now = clock.instant();
    var existing = access.membership(groupId, userId, d);
    if (existing.isPresent() && existing.get().current()) {
      return chats.detail(groupId);
    }
    if (existing.isPresent()) {
      jdbc.update(
          "UPDATE chat_participants SET left_at = NULL, joined_at = ?, is_manager = FALSE"
              + " WHERE conversation_id = ? AND user_id = ? AND dealership_id = ?",
          ChatAccess.ts(now),
          groupId,
          userId,
          d);
    } else {
      insertParticipant(groupId, d, userId, false, now);
    }
    history(groupId, d, userId, "ADDED", me.id(), now);
    audit.record(
        AuditAction.CHAT_MEMBER_ADDED, ENTITY, groupId, null, null, Map.of("userId", userId));
    return chats.detail(groupId);
  }

  // --- EP-CHAT-012

  /** Removes a member (a manager's act) or, when the caller names themselves, leaves the group. */
  @Transactional
  public ChatDtos.ConversationDetail removeMember(long groupId, long userId) {
    IdentityPort.CurrentUser me = access.me();
    long d = me.dealershipId();
    ChatAccess.Membership mine = access.requireMembership(groupId, me.id(), d);
    if (!"GROUP".equals(mine.kind())) {
      throw new DomainException(ErrorCode.NOT_FOUND);
    }
    boolean leaving = userId == me.id();
    if (!leaving) {
      requireManager(groupId);
    } else if (!mine.current()) {
      return chats.detail(groupId);
    }
    lock(groupId, d);
    ChatAccess.Membership target =
        access
            .membership(groupId, userId, d)
            .filter(ChatAccess.Membership::current)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND));
    if (target.manager()) {
      Integer managers =
          jdbc.queryForObject(
              "SELECT count(*) FROM chat_participants WHERE conversation_id = ? AND dealership_id = ?"
                  + " AND is_manager AND left_at IS NULL",
              Integer.class,
              groupId,
              d);
      Integer others =
          jdbc.queryForObject(
              "SELECT count(*) FROM chat_participants WHERE conversation_id = ? AND dealership_id = ?"
                  + " AND left_at IS NULL AND user_id <> ?",
              Integer.class,
              groupId,
              d,
              userId);
      if (managers != null && managers <= 1 && others != null && others > 0) {
        throw new DomainException(ErrorCode.CHAT_LAST_MANAGER);
      }
    }
    Instant now = clock.instant();
    jdbc.update(
        "UPDATE chat_participants SET left_at = ?, is_manager = FALSE"
            + " WHERE conversation_id = ? AND user_id = ? AND dealership_id = ?",
        ChatAccess.ts(now),
        groupId,
        userId,
        d);
    history(groupId, d, userId, leaving ? "LEFT" : "REMOVED", me.id(), now);
    audit.record(
        leaving ? AuditAction.CHAT_MEMBER_LEFT : AuditAction.CHAT_MEMBER_REMOVED,
        ENTITY,
        groupId,
        null,
        null,
        Map.of("userId", userId));
    return chats.detail(groupId);
  }

  // --- EP-CHAT-013

  @Transactional
  public ChatDtos.ConversationDetail makeManager(long groupId, long userId) {
    IdentityPort.CurrentUser me = requireManager(groupId);
    long d = me.dealershipId();
    lock(groupId, d);
    ChatAccess.Membership target =
        access
            .membership(groupId, userId, d)
            .filter(ChatAccess.Membership::current)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND));
    if (target.manager()) {
      return chats.detail(groupId);
    }
    if (!access.canCreateGroups(userId, d)) {
      throw new DomainException(
          ErrorCode.CHAT_PERSON_UNAVAILABLE, "Only someone who may create groups can manage one.");
    }
    Instant now = clock.instant();
    jdbc.update(
        "UPDATE chat_participants SET is_manager = TRUE"
            + " WHERE conversation_id = ? AND user_id = ? AND dealership_id = ?",
        groupId,
        userId,
        d);
    history(groupId, d, userId, "MADE_MANAGER", me.id(), now);
    audit.record(
        AuditAction.CHAT_MANAGER_ADDED, ENTITY, groupId, null, null, Map.of("userId", userId));
    return chats.detail(groupId);
  }

  // --- shared

  /** The caller, when they are a current manager of the group and may create groups. */
  private IdentityPort.CurrentUser requireManager(long groupId) {
    IdentityPort.CurrentUser me = access.me();
    ChatAccess.Membership mine = access.requireMembership(groupId, me.id(), me.dealershipId());
    if (!"GROUP".equals(mine.kind())) {
      throw new DomainException(ErrorCode.NOT_FOUND);
    }
    if (!mine.current() || !mine.manager() || !access.mayCreateGroups(me)) {
      throw new DomainException(ErrorCode.FORBIDDEN);
    }
    return me;
  }

  private void lock(long groupId, long d) {
    jdbc.queryForObject(
        "SELECT id FROM chat_conversations WHERE id = ? AND dealership_id = ? FOR UPDATE",
        Long.class,
        groupId,
        d);
  }

  private void insertParticipant(long id, long d, long userId, boolean manager, Instant now) {
    jdbc.update(
        "INSERT INTO chat_participants (conversation_id, dealership_id, user_id, is_manager, joined_at)"
            + " VALUES (?, ?, ?, ?, ?)",
        id,
        d,
        userId,
        manager,
        ChatAccess.ts(now));
  }

  private void history(long id, long d, long userId, String event, long actorId, Instant now) {
    jdbc.update(
        "INSERT INTO chat_membership_history (dealership_id, conversation_id, user_id, event,"
            + " actor_id, occurred_at) VALUES (?, ?, ?, ?, ?, ?)",
        d,
        id,
        userId,
        event,
        actorId,
        ChatAccess.ts(now));
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.strip();
  }
}
