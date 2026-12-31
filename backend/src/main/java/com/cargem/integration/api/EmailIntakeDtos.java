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
      boolean replayed,
      String sender,
      String subject,
      // ADR-150: deleted by the system after 7 days without a review, not by a person.
      boolean clearedBySystem) {}

  /** One page of the list (ADR-109): 30 items, newest first, and the total. */
  public record IngestionList(
      boolean mockEnabled, List<IngestionItemView> items, long total, int page, int pageSize) {}

  /** EP-MAIL-008: the lead a reviewer makes from an email; at least a name, email or phone. */
  public record AddLeadRequest(
      @Size(max = 80) String firstName,
      @Size(max = 80) String lastName,
      @Size(max = 160) String email,
      @Size(max = 40) String phone,
      @Size(max = 12) String vehicleRegistration,
      @NotBlank @Size(max = 32) String sourceCode) {}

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
      int attempts,
      List<KnownCustomer> existingCustomers) {}

  /** A customer the email's address or phone already belongs to (ADR-111). */
  public record KnownCustomer(String publicId, String name) {}

  /**
   * The Microsoft 365 mailbox reader (EP-MAIL-005, ADR-102). Names the environment variables that
   * are missing, never their values. Another dealership sees {@code connected=false} and nothing
   * else.
   */
  public record MailboxStatus(
      boolean connected,
      boolean enabled,
      List<String> missingSettings,
      String mailbox,
      String folder,
      long checkEveryMinutes,
      Instant lastCheckedAt,
      Instant lastSuccessfulAt,
      Instant nextCheckAt,
      String lastError,
      LastCheck lastCheck,
      boolean manualUploadEnabled) {}

  /**
   * What the most recent check found; {@code putAside} could not be stored in several checks and is
   * kept as FAILED for a person (INT-R-53).
   */
  public record LastCheck(int listed, int added, int alreadyHeld, int tooLarge, int putAside) {}

  /** The values the parser took from the message; absent when it found none. */
  public record Extracted(
      String firstName,
      String lastName,
      String email,
      String phone,
      String vehicleRegistration,
      String reference) {}
}
