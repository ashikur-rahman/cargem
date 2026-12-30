package com.cargem.integration.api;

import java.time.Instant;
import java.util.List;

/**
 * The WhatsApp connection for administrators (EP-WA-001, ADR-160). Names, counts and times only:
 * never a secret, a token or anything a customer wrote.
 */
public final class WhatsAppDtos {

  private WhatsAppDtos() {}

  /**
   * @param available whether WhatsApp belongs to the caller's dealership; if not, nothing else is
   *     filled
   * @param configured every setting needed to receive is present
   * @param receiving the receiving switch is on
   * @param verifiedAt when Meta last checked the address
   * @param unknownNumber calls about a WhatsApp number Cargem is not set up for
   * @param refused calls without Meta's signature since the server started
   */
  public record WhatsAppStatus(
      boolean available,
      boolean configured,
      boolean receiving,
      List<String> missingSettings,
      String phoneNumberId,
      String callbackPath,
      Instant verifiedAt,
      Instant lastReceivedAt,
      long received,
      long unknownNumber,
      long refused,
      Instant lastRefusedAt) {}
}
