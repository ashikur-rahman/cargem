package com.cargem.chat.internal.service;

import com.cargem.identity.api.IdentityPort;
import com.cargem.identity.api.Permissions;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * What every chat operation shares: the caller and their dealership, who may chat, a participant's
 * row, and the London day. Every statement names the dealership (ADR-045, ADR-125).
 */
@Component
public class ChatAccess {

  static final ZoneId LONDON = ZoneId.of("Europe/London");

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;

  public ChatAccess(JdbcTemplate jdbc, IdentityPort identity) {
    this.jdbc = jdbc;
    this.identity = identity;
  }

  IdentityPort.CurrentUser me() {
    return identity.currentUser().orElseThrow(() -> new DomainException(ErrorCode.UNAUTHENTICATED));
  }

  boolean mayCreateGroups(IdentityPort.CurrentUser me) {
    return me.permissions().contains(Permissions.CHAT_CREATE_GROUP);
  }

  /** Active colleagues in the dealership holding chat.use, by name. */
  List<IdentityPort.StaffMember> chatters(long dealershipId) {
    return identity.staffWithPermission(dealershipId, Permissions.CHAT_USE);
  }

  /** True when the user is an active member of the dealership who may chat now. */
  boolean canChat(long userId, long dealershipId) {
    return chatters(dealershipId).stream().anyMatch(s -> s.id() == userId);
  }

  boolean canCreateGroups(long userId, long dealershipId) {
    return identity.staffWithPermission(dealershipId, Permissions.CHAT_CREATE_GROUP).stream()
        .anyMatch(s -> s.id() == userId);
  }

  Map<Long, String> names(Collection<Long> userIds, long dealershipId) {
    return identity.historicalNames(userIds, dealershipId);
  }

  /** A participant's row: current or former. */
  record Membership(
      long conversationId, String kind, boolean manager, Instant joinedAt, Instant leftAt) {
    boolean current() {
      return leftAt == null;
    }
  }

  /** The caller's participation in a conversation of their dealership, if any. */
  Optional<Membership> membership(long conversationId, long userId, long dealershipId) {
    return jdbc
        .query(
            """
            SELECT c.id, c.kind, p.is_manager, p.joined_at, p.left_at
            FROM chat_conversations c
              JOIN chat_participants p ON p.conversation_id = c.id AND p.dealership_id = c.dealership_id
            WHERE c.id = ? AND c.dealership_id = ? AND p.user_id = ?
            """,
            (rs, i) ->
                new Membership(
                    rs.getLong(1),
                    rs.getString(2),
                    rs.getBoolean(3),
                    rs.getTimestamp(4).toInstant(),
                    rs.getTimestamp(5) == null ? null : rs.getTimestamp(5).toInstant()),
            conversationId,
            dealershipId,
            userId)
        .stream()
        .findFirst();
  }

  /** The caller's participation, or 404 as if the conversation did not exist. */
  Membership requireMembership(long conversationId, long userId, long dealershipId) {
    return membership(conversationId, userId, dealershipId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND));
  }

  static LocalDate londonDay(Instant instant) {
    return LocalDate.ofInstant(instant, LONDON);
  }

  static Timestamp ts(Instant instant) {
    return instant == null ? null : Timestamp.from(instant);
  }

  static Instant instant(Timestamp t) {
    return t == null ? null : t.toInstant();
  }
}
