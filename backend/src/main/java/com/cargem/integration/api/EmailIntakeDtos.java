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
}
