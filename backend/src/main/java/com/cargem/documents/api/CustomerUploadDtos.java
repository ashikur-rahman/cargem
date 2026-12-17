package com.cargem.documents.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/**
 * Document requests and customer uploads (M-CUSTOMER-DOCUMENTS §7; ADR-124; EP-DOC-023…026, 029,
 * 030; EP-FILE-005).
 */
public final class CustomerUploadDtos {

  private CustomerUploadDtos() {}

  // ---------------------------------------------------------------- requests

  /** EP-DOC-023. Asks the lead's customer for documents and sends the upload link. */
  public record RequestDocuments(
      @NotBlank @Size(max = 40) String leadPublicId,
      @NotEmpty @Size(max = 8) List<@NotBlank @Size(max = 40) String> types,
      @Size(max = 500) String message,
      @NotBlank @Pattern(regexp = "EMAIL|LINK|WHATSAPP") String channel) {}

  /** EP-DOC-026. */
  public record Review(
      @NotBlank @Pattern(regexp = "ACCEPT|REJECT|RECLASSIFY") String action,
      @Pattern(regexp = "UNREADABLE|EXPIRED|WRONG_DOCUMENT|NAME_MISMATCH|ADDRESS_MISMATCH|OTHER")
          String reason,
      @Size(max = 500) String note,
      @Size(max = 40) String typeCode,
      @NotNull Long version) {}

  /** EP-DOC-030. */
  public record CancelRequest(@NotBlank @Size(max = 300) String reason) {}

  // ---------------------------------------------------------------- staff views

  public record RequestType(String code, String label) {}

  public record RequestItem(
      String publicId, String typeCode, String label, String status, int filesReceived) {}

  public record DocumentRequest(
      String publicId,
      String status,
      String message,
      Instant createdAt,
      String createdByName,
      Instant linkExpiresAt,
      List<RequestItem> items) {}

  /** {@code fileId} is the stored file, opened through {@code GET /api/v1/files/{fileId}}. */
  public record CustomerFile(
      String publicId,
      String fileId,
      String typeCode,
      String typeLabel,
      String status,
      String fileName,
      String mimeType,
      long sizeBytes,
      String uploadedVia,
      Instant uploadedAt,
      String reviewedByName,
      Instant reviewedAt,
      String rejectReason,
      String rejectNote,
      long version) {}

  /**
   * EP-DOC-029. {@code files} is absent without {@code documents.view_customer_files}, and {@code
   * filesRestricted} says so, so the screen shows a 403 state rather than an empty list (PROF-R-3).
   */
  public record Uploads(
      String customerPublicId,
      List<DocumentRequest> requests,
      List<CustomerFile> files,
      boolean filesRestricted,
      boolean canVerify,
      List<RequestType> types) {}

  /** EP-DOC-023 result. The link only for LINK and WHATSAPP, shown once (LINK-R-2). */
  public record RequestIssued(DocumentRequest request, String link, String whatsappText) {}

  // ---------------------------------------------------------------- public (upload link)

  /** One requested item as the customer sees it: never a file name or another customer. */
  public record PublicItem(
      String publicId, String label, String status, int filesReceived, String rejectReason) {}

  /** EP-DOC-024. */
  public record PublicRequest(
      String dealershipName,
      String customerFirstName,
      String message,
      boolean open,
      Instant expiresAt,
      int filesRemaining,
      List<PublicItem> items) {}
}
