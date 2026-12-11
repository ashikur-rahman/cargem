package com.cargem.crm.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Map;

/** The published partner contract. Field names are the wire format; do not rename casually. */
public final class LeadIntakeDtos {

  private LeadIntakeDtos() {}

  public record CustomerBody(
      String firstName, String lastName, String email, String phone, String postcode) {}

  public record VehicleBody(String vrm, String make, String model, String stockId) {}

  public record MessageBody(String subject, String body) {}

  public record LeadIntakeRequest(
      @NotBlank String externalRef,
      @NotBlank String source,
      Instant receivedAt,
      @NotNull @Valid CustomerBody customer,
      VehicleBody vehicle,
      MessageBody message,
      Map<String, Object> metadata) {}

  public record LeadIntakeResponse(
      String externalRef,
      String leadPublicId,
      String customerPublicId,
      String status,
      String duplicateOf,
      Instant receivedAt) {}

  public record LeadStatusResponse(
      String externalRef,
      String leadPublicId,
      String status,
      String stageCode,
      Instant receivedAt,
      Instant updatedAt) {}
}
