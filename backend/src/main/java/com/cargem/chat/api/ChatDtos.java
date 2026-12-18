package com.cargem.chat.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Requests and responses of the internal chat (EP-CHAT-001…024, ADR-125…127). */
public final class ChatDtos {

  private ChatDtos() {}

  // --- requests

  public record StartPrivate(@NotNull Long userId) {}

  public record CreateGroup(
      @NotBlank @Size(max = 120) String name,
      @Size(max = 500) String description,
      @NotNull @Size(max = 200) List<Long> memberIds) {}

  public record UpdateGroup(
      @Size(max = 120) String name, @Size(max = 500) String description, @NotNull Long version) {}

  public record SendMessage(@NotBlank @Size(max = 4000) String body, @NotNull UUID clientId) {}

  public record MarkRead(@NotNull Long lastMessageId) {}

  // --- responses

  public record Person(long id, String name) {}

  public record People(List<Person> people) {}

  /** One row of the caller's conversation list. */
  public record ConversationSummary(
      long id,
      String kind,
      String name,
      Long otherUserId,
      String lastSender,
      String lastMessage,
      Instant lastMessageAt,
      long unread,
      boolean left) {}

  public record Conversations(List<ConversationSummary> conversations) {}

  public record Participant(
      long userId, String name, boolean manager, Instant joinedAt, Instant leftAt) {}

  public record HistoryEntry(
      String event, long userId, String userName, long actorId, String actorName, Instant at) {}

  public record ConversationDetail(
      long id,
      String kind,
      String name,
      String description,
      Instant createdAt,
      long createdById,
      String createdByName,
      long version,
      List<Participant> participants,
      List<HistoryEntry> history,
      boolean canManage,
      boolean canPost,
      Instant leftAt) {}

  /**
   * A message as its reader sees it. {@code readBy} counts the other participants who have read up
   * to it, so a private message is read when it is 1.
   */
  public record Message(
      long id,
      long senderId,
      String senderName,
      String body,
      Instant sentAt,
      LocalDate day,
      boolean mine,
      int readBy,
      List<Attachment> attachments) {}

  /**
   * A file sent with a message (ADR-131). {@code originalSizeBytes} is the size as uploaded, {@code
   * sizeBytes} as stored after the server's re-encoding.
   */
  public record Attachment(
      UUID id,
      String fileName,
      String mimeType,
      long sizeBytes,
      long originalSizeBytes,
      boolean image) {}

  public record Messages(List<Message> messages, boolean hasEarlier) {}

  public record Day(LocalDate day, long messages) {}

  public record Days(List<Day> days) {}

  public record ConversationUnread(long id, long unread) {}

  public record Unread(long total, List<ConversationUnread> conversations) {}

  // --- monitoring (chat.monitor)

  public record MonitorConversation(
      long id,
      String kind,
      String name,
      List<Person> participants,
      Instant createdAt,
      Instant lastMessageAt,
      long messages) {}

  public record MonitorConversations(
      List<MonitorConversation> conversations, int page, int totalPages, long total) {}

  public record SearchHit(
      long messageId,
      long conversationId,
      String conversationKind,
      String conversationName,
      String senderName,
      String body,
      Instant sentAt) {}

  public record SearchResults(List<SearchHit> hits, int page, int totalPages, long total) {}

  public record ArchiveDay(LocalDate day, long conversations, long messages, Instant archivedAt) {}

  public record Archives(List<ArchiveDay> days, int page, int totalPages, long total) {}

  /** Everyone who ever took part in a conversation of the dealership, for the monitor's filter. */
  public record MonitorPeople(List<Person> people) {}
}
