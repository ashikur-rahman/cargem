package com.cargem.documents.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Issued customer documents, their links and evidence, template messages and the finance tracker
 * (M-CUSTOMER-DOCUMENTS §3, §5, §6, §10; EP-DOC-013…021).
 */
public final class CustomerDocumentDtos {

  private CustomerDocumentDtos() {}

  // ---------------------------------------------------------------- staff requests

  /**
   * EP-DOC-013. {@code EMAIL} sends the link from the salesperson's address; {@code LINK} and
   * {@code WHATSAPP} return the link once, to copy or to open in WhatsApp on the salesperson's
   * phone.
   */
  public record SendIdd(@NotBlank @Pattern(regexp = "EMAIL|LINK|WHATSAPP") String channel) {}

  /** EP-DOC-015. A message template with the salesperson's fields. */
  public record SendMessage(
      @NotBlank @Size(max = 40) String templateCode, Map<String, String> values) {}

  /**
   * EP-DOC-017. Issue a document template (reservation confirmation, deposit receipt, collection)
   * with the salesperson's fields and deliver its link; or, with {@code documentPublicId}, send an
   * outstanding one again on a new link.
   */
  public record IssueDocument(
      @Size(max = 40) String templateCode,
      Map<String, String> values,
      @NotBlank @Pattern(regexp = "EMAIL|LINK|WHATSAPP") String channel,
      @Size(max = 40) String documentPublicId) {}

  /** EP-DOC-016. */
  public record Cancel(@NotBlank @Size(max = 300) String reason) {}

  /** EP-DOC-019. */
  public record ChangeFinanceStatus(
      @NotBlank @Pattern(regexp = "IN_PROGRESS|APPROVED|DECLINED|WITHDRAWN|NOT_STARTED")
          String status,
      @Size(max = 500) String note,
      @NotNull Long version) {}

  // ---------------------------------------------------------------- staff views

  /** The customer's acknowledgement or signature, as evidence (IDD-R-8). */
  public record Evidence(
      String kind,
      Instant at,
      String ipAddress,
      String userAgent,
      int templateVersionNo,
      String bodySha256,
      String consentText,
      String signerName,
      List<List<List<Integer>>> signature) {}

  public record Delivery(
      String channel,
      String templateCode,
      String recipient,
      String subject,
      String status,
      String failure,
      Instant sentAt,
      String sentByName) {}

  public record Document(
      String publicId,
      String reference,
      String templateCode,
      String title,
      String status,
      int templateVersionNo,
      boolean acknowledgementRequired,
      boolean signatureRequired,
      Instant createdAt,
      Instant sentAt,
      Instant firstViewedAt,
      Instant completedAt,
      Instant expiresAt,
      Instant cancelledAt,
      String cancelReason,
      String issuedByName,
      Evidence evidence,
      List<Delivery> deliveries) {}

  /**
   * The customer's IDD state (IDD-R-9): {@code NOT_SENT}, {@code SENT}, {@code VIEWED}, {@code
   * ACKNOWLEDGED}, {@code EXPIRED} or {@code CANCELLED}. {@code validUntil} is when an
   * acknowledgement stops counting for finance (OD-CDOC-1).
   */
  public record Idd(
      String status, String documentPublicId, Instant acknowledgedAt, Instant validUntil) {}

  public record FinanceHistory(
      String fromStatus, String toStatus, String note, String actorName, Instant changedAt) {}

  /**
   * The lead's finance application (FIN-R-1…5). {@code canStart} is false while no valid IDD
   * acknowledgement exists; {@code next} lists the statuses this one may move to.
   */
  public record Finance(
      String publicId,
      String status,
      long version,
      boolean canStart,
      List<String> next,
      List<FinanceHistory> history) {}

  /** A message template the salesperson may send from the lead, with its fields. */
  public record MessageOption(
      String code, String name, String subject, List<TemplateDtos.Field> fields) {}

  /**
   * A document template the salesperson may issue from the lead; {@code unavailableReason} is shown
   * instead of hiding one that cannot be issued yet (TPL-R-11).
   */
  public record DocumentOption(
      String code,
      String name,
      List<TemplateDtos.Field> fields,
      boolean acknowledgementRequired,
      boolean signatureRequired,
      String unavailableReason) {}

  /** EP-DOC-031: the IDD and finance markers of one board card. */
  public record BoardMarker(
      String leadPublicId, String idd, Instant iddAt, String finance, Instant financeAt) {}

  /** EP-DOC-031 request: the board's lead ids (at most 500). */
  public record BoardMarkersRequest(
      @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Size(max = 500)
          List<String> leads) {}

  /** EP-DOC-018 and the lead's documents card. */
  public record LeadDocuments(
      String customerPublicId,
      String customerName,
      boolean hasEmail,
      boolean hasMobile,
      boolean doNotContact,
      Idd idd,
      List<Document> documents,
      List<Delivery> messages,
      Finance finance,
      List<MessageOption> messageOptions,
      List<DocumentOption> documentOptions) {}

  /**
   * EP-DOC-013 result. {@code link} is present only for {@code LINK} and {@code WHATSAPP}: it is
   * shown once and never stored (LINK-R-2).
   */
  public record Issued(Document document, String link, String whatsappText) {}

  /** EP-DOC-028: the frozen copy staff open from the lead or the profile (PROF-R-2). */
  public record DocumentCopy(
      Document document,
      String dealershipName,
      List<TemplateDtos.Block> blocks,
      String consentText,
      String leadPublicId) {}

  /** EP-DOC-014: the customer's document repository. */
  public record CustomerDocuments(
      String customerPublicId,
      Idd idd,
      List<Document> documents,
      List<Delivery> messages,
      List<Finance> financeApplications) {}

  // ---------------------------------------------------------------- public (customer link)

  /** EP-DOC-021. The consent box must be ticked; nothing is pre-ticked (IDD-R-6). */
  public record Acknowledge(@NotNull Boolean consent) {}

  /**
   * EP-DOC-022 (ADR-123). The customer types their name, draws a signature (pen strokes of [x, y]
   * points in a 600 x 200 box) and ticks both boxes; nothing is pre-filled (SIG-R-2).
   */
  public record Sign(
      Boolean consent,
      @NotNull Boolean electronicSignature,
      @NotBlank @Size(max = 160) String signerName,
      @NotNull @Size(min = 1, max = 80) List<List<List<Integer>>> strokes) {}

  /**
   * What the customer's page shows after acknowledging or signing, and on the printed copy
   * (IDD-R-5, SIG-R-5). The signer and strokes only for a signature.
   */
  public record Receipt(
      Instant at,
      String reference,
      int templateVersionNo,
      String bodySha256,
      String signerName,
      List<List<List<Integer>>> signature) {}

  /** EP-DOC-020. No staff names, ids or other documents: one document only (LINK-R-3). */
  public record PublicDocument(
      String dealershipName,
      String reference,
      String title,
      List<TemplateDtos.Block> blocks,
      String status,
      boolean acknowledgementRequired,
      boolean signatureRequired,
      String consentText,
      Instant expiresAt,
      Receipt receipt) {}
}
