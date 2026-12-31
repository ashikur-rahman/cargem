package com.cargem.crm.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotNull;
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
   * {@code connected}: staff can answer here. {@code waiting}: chats a person must match, for those
   * who may. {@code accessRefusedAt} and {@code disconnectedAt}: since when Meta refuses Cargem's
   * access token, or our number is cut off; only for administrators and only while it is so.
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppUnread(
      boolean connected,
      int chats,
      int waiting,
      Instant accessRefusedAt,
      Instant disconnectedAt,
      List<WhatsAppUnreadChat> latest,
      List<WhatsAppNotDelivered> notDelivered) {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppCandidate(String customerPublicId, String name, int openLeads) {}

  /** A chat whose customer is not certain, and who it may be. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record WhatsAppWaiting(
      String conversationId,
      String person,
      String phone,
      String reason,
      Instant lastAt,
      List<WhatsAppMessage> messages,
      List<WhatsAppCandidate> candidates) {}

  /** One of the three: a lead, a customer, or a new customer. */
  public record WhatsAppMatch(String leadPublicId, String customerPublicId, Boolean newCustomer) {}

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
