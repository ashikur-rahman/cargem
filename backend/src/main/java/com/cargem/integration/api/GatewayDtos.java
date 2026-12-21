package com.cargem.integration.api;

import java.time.Instant;
import java.util.List;

/**
 * Lead API gateway contract (EP-GW, ADR-132). Counts, states and ids only: never a key, a secret, a
 * token or a customer's contact details.
 */
public final class GatewayDtos {

  private GatewayDtos() {}

  /** What the last fetch did. */
  public record GatewayLastCheck(int listed, int added, int alreadyHeld, int failed) {}

  /** EP-GW-001: one provider connector. */
  public record GatewayConnectorStatus(
      String code,
      String provider,
      String mode,
      String environment,
      boolean configured,
      boolean scheduled,
      List<String> missingSettings,
      String status,
      Long checkEveryMinutes,
      Instant lastCheckedAt,
      Instant lastSuccessfulAt,
      Instant nextCheckAt,
      Instant backoffUntil,
      String lastError,
      GatewayLastCheck lastCheck,
      long received) {}

  /** EP-GW-003: one provider record received. */
  public record GatewayItemView(
      long id,
      String connector,
      String externalRef,
      Instant receivedAt,
      String state,
      String failureDetail,
      String leadPublicId,
      String leadOutcome,
      boolean sandbox,
      int attempts) {}

  public record GatewayItemList(List<GatewayItemView> items, long total, int page, int pageSize) {}
}
