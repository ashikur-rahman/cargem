package com.cargem.crm.internal.web;

import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.service.LeadService;
import com.cargem.identity.api.Permissions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The CRM lead board and lead screen.
 *
 * <p>Every endpoint carries an explicit capability. Scope within the capability — own leads vs the
 * whole board — is decided in the service from {@code crm.assign_lead}, because hiding the board in
 * the UI is not a security control.
 */
@RestController
@RequestMapping("/api/v1/crm")
public class CrmController {

  private final LeadService leads;

  public CrmController(LeadService leads) {
    this.leads = leads;
  }

  @GetMapping("/board")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public CrmDtos.LeadBoard board() {
    return leads.board();
  }

  @GetMapping("/leads/{publicId}")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public CrmDtos.LeadDetail detail(@PathVariable String publicId) {
    return leads.detail(publicId);
  }

  @PostMapping("/leads")
  @ResponseStatus(HttpStatus.CREATED)
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public CrmDtos.LeadDetail create(@Valid @RequestBody CreateLeadBody body) {
    return leads.create(
        new CrmDtos.CreateLeadRequest(
            body.firstName(), body.lastName(), body.email(), body.phone(), body.sourceCode()));
  }

  @PostMapping("/leads/{publicId}/stage")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_MOVE_LEAD + "')")
  public CrmDtos.LeadDetail moveStage(
      @PathVariable String publicId, @Valid @RequestBody StageBody body) {
    return leads.moveStage(publicId, new CrmDtos.MoveStageRequest(body.stageCode()));
  }

  @PostMapping("/leads/{publicId}/lost")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_MOVE_LEAD + "')")
  public CrmDtos.LeadDetail markLost(
      @PathVariable String publicId, @Valid @RequestBody LostBody body) {
    return leads.markLost(publicId, new CrmDtos.MarkLostRequest(body.reasonCode(), body.note()));
  }

  @PostMapping("/leads/{publicId}/assign")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_ASSIGN_LEAD + "')")
  public CrmDtos.LeadDetail assign(
      @PathVariable String publicId, @Valid @RequestBody AssignBody body) {
    return leads.assign(publicId, new CrmDtos.AssignLeadRequest(body.userId(), body.reason()));
  }

  /** Creation body. Email and phone are optional; a lead with neither is still a lead. */
  public record CreateLeadBody(
      String firstName, String lastName, String email, String phone, String sourceCode) {}

  public record StageBody(@NotBlank String stageCode) {}

  public record LostBody(@NotBlank String reasonCode, String note) {}

  public record AssignBody(Long userId, String reason) {}

  /** Kept for symmetry with the other controllers; unused until a delete path exists. */
  @GetMapping("/ping")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public ResponseEntity<String> ping() {
    return ResponseEntity.ok("ok");
  }
}
