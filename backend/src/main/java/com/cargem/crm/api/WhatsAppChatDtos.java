package com.cargem.crm.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The WhatsApp chats on leads (EP-WA-004 to EP-WA-012, ADR-161). */
public final class WhatsAppChatDtos {

  private WhatsAppChatDtos() {}

  /**
   * The file in a message. {@code state}: SAVED (EP-WA-012 opens it), WAITING, REFUSED (a kind or
   * size Cargem does not keep) or LOST (Meta no longer has it).
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppFile(String state, String name, String mimeType, Long sizeBytes) {}

  /** One message; {@code status} as in lead_messages. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppMessage(
      long id,
      String direction,
      String type,
      String text,
      String status,
      String failureReason,
      Instant at,
      Instant deliveredAt,
      Instant readAt,
      String actorName,
      String templateName,
      WhatsAppFile file) {}

  /**
   * The chat with a lead's customer. {@code blocked} says why nothing can be sent; {@code
   * textUntil} is until when free text may be sent, absent when only a template may. {@code
   * otherLead} is set when new messages arrive on another of the customer's leads.
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppChat(
      String conversationId,
      boolean connected,
      String person,
      String phone,
      String blocked,
      Instant textUntil,
      boolean leadClosed,
      boolean canMove,
      WhatsAppOtherLead otherLead,
      boolean earlier,
      List<WhatsAppMessage> messages) {}

  /** The customer's lead that new messages arrive on, when it is not the one that was opened. */
  public record WhatsAppOtherLead(String leadPublicId, String vehicle) {}

  /**
   * Free text, or a template with its values in order. {@code clientRef} is new for each message.
   */
  public record WhatsAppSend(
      @NotNull UUID clientRef,
      @Size(max = 4096) String text,
      @Size(max = 512) String templateName,
      @Size(max = 20) String templateLanguage,
      @Size(max = 20) List<@Size(max = 1000) String> values) {}

  /** An unread chat. */
  public record WhatsAppUnreadChat(
      String leadPublicId, String person, String snippet, Instant at, long unread) {}

  /** A message of the caller's that WhatsApp took and then did not deliver. */
  public record WhatsAppNotDelivered(
      long messageId, String leadPublicId, String person, String reason, Instant at) {}

  /**
   * {@code connected}: staff can answer here. {@code waiting}: chats in intake nobody has decided
   * on, for those who may, and {@code waitingAt} the newest message in them. {@code
   * accessRefusedAt} and {@code disconnectedAt}: since when Meta refuses Cargem's access token, or
   * our number is cut off; only for administrators and only while it is so.
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppUnread(
      boolean connected,
      int chats,
      int waiting,
      Instant waitingAt,
      Instant accessRefusedAt,
      Instant disconnectedAt,
      List<WhatsAppUnreadChat> latest,
      List<WhatsAppNotDelivered> notDelivered) {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppCandidate(String customerPublicId, String name, int openLeads) {}

  /**
   * A chat in intake (ADR-170). {@code reason}: why Cargem could not tell whose it is (AMBIGUOUS,
   * NO_NUMBER, NUMBER_REUSED); absent for a number no customer has. {@code since}: when they first
   * wrote. {@code atMeta}: for a blocked person, whether Meta blocks them too.
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppIntakeItem(
      String conversationId,
      String state,
      String person,
      String phone,
      String reason,
      Instant since,
      Instant lastAt,
      String snippet,
      String reviewedBy,
      Instant reviewedAt,
      Boolean atMeta) {}

  /** One page of a tab, newest first, and how many chats each tab holds. */
  public record WhatsAppIntakeList(
      List<WhatsAppIntakeItem> items, boolean more, int fresh, int junk, int blocked) {}

  /**
   * One chat to decide on. {@code stranger}: it may be put in junk or blocked, as no customer has
   * the number. {@code registration} and {@code email} are found in the messages and only offered.
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppIntakeChat(
      WhatsAppIntakeItem chat,
      boolean stranger,
      String firstName,
      String lastName,
      String registration,
      String email,
      boolean earlier,
      List<WhatsAppMessage> messages,
      List<WhatsAppCandidate> candidates) {}

  /** {@code state}: NEW, JUNK or BLOCKED. */
  public record WhatsAppIntakeState(@NotNull @Pattern(regexp = "NEW|JUNK|BLOCKED") String state) {}

  /** {@code note}: what WhatsApp did not do, and why, in our words; absent when all is done. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppIntakeDecided(String state, String note) {}

  /**
   * One of the three: a lead, a customer, or a new customer. The rest is for the lead that is made:
   * who it is about, and the salesperson who gets it. {@code sharesNumber}: a new customer although
   * another one has the number or email.
   */
  public record WhatsAppMatch(
      String leadPublicId,
      String customerPublicId,
      Boolean newCustomer,
      @Size(max = 80) String firstName,
      @Size(max = 80) String lastName,
      @Size(max = 254) String email,
      @Size(max = 20) String vehicleRegistration,
      Long assignTo,
      Boolean sharesNumber) {}

  public record WhatsAppPlaced(String leadPublicId) {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppTemplate(
      String name,
      String language,
      String category,
      String header,
      String body,
      String footer,
      List<String> placeholders) {}
}
