package com.cargem.crm.internal.web;

import com.cargem.crm.api.LeadIntakeDtos;
import com.cargem.crm.internal.service.ApiKeyService;
import com.cargem.crm.internal.service.LeadIntakeService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Partner-facing intake. Served by the stateless API-key chain, never the session chain (ADR-092).
 * Scopes, not CRM permissions, gate these endpoints.
 */
@RestController
@RequestMapping("/api/v1/integration")
public class LeadIntakeController {

  private final LeadIntakeService intake;

  public LeadIntakeController(LeadIntakeService intake) {
    this.intake = intake;
  }

  @PostMapping("/leads")
  @PreAuthorize("hasAuthority('leads:write')")
  public ResponseEntity<LeadIntakeDtos.LeadIntakeResponse> push(
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @Valid @RequestBody LeadIntakeDtos.LeadIntakeRequest body) {

    LeadIntakeDtos.LeadIntakeResponse result = intake.push(currentClient(), body, idempotencyKey);
    if ("CREATED".equals(result.status())) {
      return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }
    return ResponseEntity.ok(result);
  }

  @GetMapping("/leads/{externalRef}")
  @PreAuthorize("hasAuthority('leads:read')")
  public LeadIntakeDtos.LeadStatusResponse find(@PathVariable String externalRef) {
    return intake.find(currentClient(), externalRef);
  }

  @GetMapping("/health")
  @PreAuthorize("isAuthenticated()")
  public Map<String, String> health() {
    ApiKeyService.AuthenticatedClient client = currentClient();
    return Map.of(
        "status", "ok",
        "apiVersion", "v1",
        "environment", client.sandbox() ? "sandbox" : "live");
  }

  private static ApiKeyService.AuthenticatedClient currentClient() {
    Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    return (ApiKeyService.AuthenticatedClient) principal;
  }
}
