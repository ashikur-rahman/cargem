package com.cargem.integration.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/** Email intake contract (EP-MAIL). No item carries the sender, subject or body: customer data. */
public final class EmailIntakeDtos {

  private EmailIntakeDtos() {}

  /** One .eml, base64-encoded; at most 2 MB once decoded (checked in the service). */
  public record MockEmailRequest(
      @Size(max = 200) String fileName, @NotBlank @Size(max = 2_900_000) String contentBase64) {}

  public record IngestionItemView(
      long id,
      String state,
      String reason,
      String parserSource,
      String formatKey,
      String leadSourceCode,
      String leadPublicId,
      String leadOutcome,
      String customerMatch,
      Instant receivedAt,
      boolean replayed) {}

  public record IngestionList(boolean mockEnabled, List<IngestionItemView> items) {}

  /**
   * One received email in full (EP-MAIL-003): what was received and what the parser found. Customer
   * data, so behind integrations.view and never in the list.
   */
  public record IngestionDetail(
      IngestionItemView item,
      String fileName,
      String sender,
      String subject,
      Instant sentAt,
      boolean forwarded,
      String originalSender,
      Extracted extracted,
      String text,
      int attempts) {}

  /** The values the parser took from the message; absent when it found none. */
  public record Extracted(
      String firstName,
      String lastName,
      String email,
      String phone,
      String vehicleRegistration,
      String reference) {}
}
