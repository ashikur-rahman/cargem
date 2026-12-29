package com.cargem.support;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * The body of a stage move with what that stage asks for (ADR-145), for tests about something else.
 */
public final class StageMoves {

  private StageMoves() {}

  public static Map<String, Object> into(String stageCode) {
    return switch (stageCode) {
      case "QUALIFIED" ->
          Map.of("stageCode", stageCode, "contact", Map.of("channels", List.of("CALL")));
      case "RESERVED_DEPOSIT" ->
          Map.of(
              "stageCode",
              stageCode,
              "deposit",
              Map.of("amount", "99.00", "method", "CARD_MACHINE"));
      case "BOOKING_VIEWING", "HANDOVER" ->
          Map.of(
              "stageCode",
              stageCode,
              "booking",
              Map.of("dueAt", Instant.now().plus(Duration.ofDays(1)).toString()));
        // The deposit a lead needs before Won (ADR-148).
      case "WON" ->
          Map.of(
              "stageCode",
              stageCode,
              "deposit",
              Map.of("amount", "401.00", "method", "CARD_MACHINE"));
      default -> Map.of("stageCode", stageCode);
    };
  }
}
