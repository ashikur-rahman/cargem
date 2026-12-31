package com.cargem.crm.internal.web;

import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.service.LeadConversationService;
import com.cargem.crm.internal.service.LeadService;
import com.cargem.identity.api.Permissions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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
  private final LeadConversationService conversation;
  private final com.cargem.crm.internal.service.LeadRoutingService routing;
  private final com.cargem.crm.internal.service.CrmPreferenceService preferences;

  private final com.cargem.crm.internal.service.CustomerProfileService customerProfiles;
  private final com.cargem.crm.internal.service.PreviousEnquiryService previousEnquiries;

  public CrmController(
      LeadService leads,
      LeadConversationService conversation,
      com.cargem.crm.internal.service.LeadRoutingService routing,
      com.cargem.crm.internal.service.CrmPreferenceService preferences,
      com.cargem.crm.internal.service.CustomerProfileService customerProfiles,
      com.cargem.crm.internal.service.PreviousEnquiryService previousEnquiries) {
    this.customerProfiles = customerProfiles;
    this.previousEnquiries = previousEnquiries;
    this.preferences = preferences;
    this.leads = leads;
    this.conversation = conversation;
    this.routing = routing;
  }

  /** EP-LBC-014 (ADR-105): the caller's own default Leads view. */
  @GetMapping("/preferences")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public CrmDtos.Preferences preferences() {
    return preferences.mine();
  }

  /** EP-LBC-015: set the caller's own default Leads view. */
  @org.springframework.web.bind.annotation.PutMapping("/preferences")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public CrmDtos.Preferences setPreferences(@RequestBody CrmDtos.Preferences body) {
    return preferences.update(body);
  }

  /** EP-LBC-011: automatic assignment, its waiting leads and the salespeople it can choose. */
  @GetMapping("/assignment")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_ASSIGN_LEAD + "')")
  public CrmDtos.AssignmentStatus assignment() {
    return routing.status();
  }

  /** EP-LBC-012: switch automatic assignment on or off, or change the open-lead limit. */
  @org.springframework.web.bind.annotation.PutMapping("/assignment")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_CONFIGURE + "')")
  public CrmDtos.AssignmentStatus updateAssignment(@RequestBody CrmDtos.AssignmentUpdate request) {
    return routing.update(request);
  }

  /** EP-LBC-013: assign waiting leads now. */
  @PostMapping("/assignment/run")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_ASSIGN_LEAD + "')")
  public CrmDtos.AssignmentStatus runAssignment() {
    return routing.runNow();
  }

  /** EP-LBC-025: lost leads for the list view. */
  @GetMapping("/leads/lost")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public CrmDtos.LostLeads lostLeads() {
    return leads.lost();
  }

  @GetMapping("/board")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public CrmDtos.LeadBoard board(
      @org.springframework.web.bind.annotation.RequestParam(defaultValue = "false")
          boolean includeHidden) {
    return leads.board(includeHidden);
  }

  /**
   * EP-LBC-008: hide a lead from, or show it again on, the board and list. System Admin, Sales
   * Manager and Sales Controller, who are the holders of crm.assign_lead (ADR-142).
   */
  @PostMapping("/leads/{publicId}/board-visibility")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_ASSIGN_LEAD + "')")
  public CrmDtos.LeadDetail boardVisibility(
      @PathVariable String publicId, @RequestBody CrmDtos.BoardVisibilityRequest request) {
    return leads.setBoardVisibility(publicId, request.hidden());
  }

  /** EP-LBC-030 (ADR-142): the same for several leads at once, all or none. */
  @PostMapping("/leads/board-visibility")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_ASSIGN_LEAD + "')")
  public CrmDtos.BoardVisibilityResult boardVisibilityOfMany(
      @Valid @RequestBody BoardVisibilityBody body) {
    return leads.setBoardVisibility(body.leads(), body.hidden());
  }

  /** EP-LBC-009: the lead's conversation, oldest first. */
  @GetMapping("/leads/{publicId}/messages")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public java.util.List<CrmDtos.MessageItem> messages(@PathVariable String publicId) {
    return conversation.conversation(publicId);
  }

  /** EP-LBC-024: leads someone else handed to the caller since a moment (in-app notice). */
  @GetMapping("/assigned-to-me")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public java.util.List<CrmDtos.AssignedToMe> assignedToMe(
      @org.springframework.web.bind.annotation.RequestParam(required = false)
          @org.springframework.format.annotation.DateTimeFormat(
              iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE_TIME)
          java.time.Instant since) {
    return leads.assignedToMe(since);
  }

  /** EP-LBC-023: the inbox, one row per lead with a conversation, newest first. */
  @GetMapping("/inbox")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public java.util.List<CrmDtos.InboxItem> inbox(
      @org.springframework.web.bind.annotation.RequestParam(required = false) String channel,
      @org.springframework.web.bind.annotation.RequestParam(required = false) String q) {
    return conversation.inbox(channel, q);
  }

  /** EP-LBC-010: a comment, an email, or a recorded SMS or WhatsApp message. */
  @PostMapping("/leads/{publicId}/messages")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_MANAGE_ACTIVITY + "')")
  public ResponseEntity<CrmDtos.MessageItem> addMessage(
      @PathVariable String publicId, @Valid @RequestBody CrmDtos.NewMessageRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(conversation.add(publicId, request));
  }

  @GetMapping("/lead-options")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public CrmDtos.LeadOptions leadOptions() {
    return leads.options();
  }

  @GetMapping("/leads/{publicId}")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public CrmDtos.LeadDetail detail(@PathVariable String publicId) {
    return leads.detail(publicId);
  }

  /**
   * 201 for a new lead; 200 when the enquiry went onto the customer's open lead (ATTACHED), or onto
   * a colleague's open lead the caller may not open (ATTACHED_ELSEWHERE, ADR-135).
   */
  @PostMapping("/leads")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public ResponseEntity<CrmDtos.LeadDetail> create(@Valid @RequestBody CreateLeadBody body) {
    CrmDtos.LeadDetail lead =
        leads.create(
            new CrmDtos.CreateLeadRequest(
                body.firstName(),
                body.lastName(),
                body.email(),
                body.phone(),
                body.sourceCode(),
                body.vehicleRegistration(),
                new CrmDtos.CustomerExtras(
                    body.title(),
                    body.middleName(),
                    body.companyName(),
                    body.telephone(),
                    body.addressLine1(),
                    body.addressLine2(),
                    body.city(),
                    body.county(),
                    body.postcode())));
    return ResponseEntity.status(
            "CREATED".equals(lead.outcome()) ? HttpStatus.CREATED : HttpStatus.OK)
        .body(lead);
  }

  /**
   * EP-LBC-004: move a lead's stage, with what the stage it lands in asks for (ADR-145). A viewing
   * or handover is booked as part of the move, so the move's own permission is enough.
   */
  @PostMapping("/leads/{publicId}/stage")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_MOVE_LEAD + "')")
  public CrmDtos.LeadDetail moveStage(
      @PathVariable String publicId, @Valid @RequestBody StageBody body) {
    return leads.moveStage(
        publicId,
        new CrmDtos.MoveStageRequest(
            body.stageCode(), body.contact(), body.deposit(), body.booking()));
  }

  @PostMapping("/leads/{publicId}/lost")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_MOVE_LEAD + "')")
  public CrmDtos.LeadDetail markLost(
      @PathVariable String publicId, @Valid @RequestBody LostBody body) {
    return leads.markLost(publicId, new CrmDtos.MarkLostRequest(body.reasonCode(), body.note()));
  }

  /**
   * EP-LBC-029 (ADR-142): open a lead again that was won or lost by mistake. Sales Manager and
   * System Admin, who are the holders of crm.configure.
   */
  @PostMapping("/leads/{publicId}/reopen")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_CONFIGURE + "')")
  public CrmDtos.LeadDetail reopen(@PathVariable String publicId) {
    return leads.reopen(publicId);
  }

  /**
   * EP-LBC-033 (ADR-146): put right a deposit typed in by hand, with a reason. Sales Manager and
   * System Admin, who are the holders of crm.configure.
   */
  @PatchMapping("/leads/{publicId}/deposits/{depositId}")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_CONFIGURE + "')")
  public CrmDtos.LeadDetail correctDeposit(
      @PathVariable String publicId,
      @PathVariable long depositId,
      @Valid @RequestBody CrmDtos.CorrectDepositRequest body) {
    return leads.correctDeposit(publicId, depositId, body);
  }

  /**
   * EP-LBC-037 (ADR-162): take a deposit off a lead, with a reason. Sales Manager and System Admin,
   * who are the holders of crm.configure.
   */
  @PostMapping("/leads/{publicId}/deposits/{depositId}/remove")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_CONFIGURE + "')")
  public CrmDtos.LeadDetail removeDeposit(
      @PathVariable String publicId,
      @PathVariable long depositId,
      @Valid @RequestBody CrmDtos.RemoveDepositRequest body) {
    return leads.removeDeposit(publicId, depositId, body);
  }

  /** EP-LBC-034 (ADR-149): mark a lead hot, warm or cold by hand, or hand it back to the system. */
  @org.springframework.web.bind.annotation.PutMapping("/leads/{publicId}/temperature")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_MOVE_LEAD + "')")
  public CrmDtos.LeadDetail markTemperature(
      @PathVariable String publicId, @Valid @RequestBody CrmDtos.MarkTemperatureRequest body) {
    return leads.markTemperature(publicId, body);
  }

  /** EP-LBC-026 (ADR-134): another registration on an open lead, optionally made primary. */
  @PostMapping("/leads/{publicId}/registrations")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_MOVE_LEAD + "')")
  public CrmDtos.LeadDetail addRegistration(
      @PathVariable String publicId, @Valid @RequestBody RegistrationBody body) {
    return leads.addRegistration(
        publicId,
        new CrmDtos.AddRegistrationRequest(body.vrm(), Boolean.TRUE.equals(body.primary())));
  }

  /**
   * EP-LBC-027 (ADR-134): choose the primary registration of an open lead. Its source is not
   * chosen: the one it came in on stays primary (ADR-135).
   */
  @PostMapping("/leads/{publicId}/primary")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_MOVE_LEAD + "')")
  public CrmDtos.LeadDetail choosePrimary(
      @PathVariable String publicId, @Valid @RequestBody PrimaryBody body) {
    return leads.choosePrimary(publicId, new CrmDtos.ChoosePrimaryRequest(body.registration()));
  }

  /**
   * EP-LBC-028 (ADR-135): the same customer's earlier enquiries, with their messages, status
   * changes, sources and who had them. Readable by whoever may see this lead, even where an earlier
   * one belonged to a colleague; it opens nothing else.
   */
  @GetMapping("/leads/{publicId}/previous")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public java.util.List<CrmDtos.PreviousEnquiry> previous(@PathVariable String publicId) {
    return previousEnquiries.of(publicId);
  }

  public record RegistrationBody(
      @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 20)
          String vrm,
      Boolean primary) {}

  public record PrimaryBody(
      @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 20)
          String registration) {}

  /** EP-LBC-020: give a lead that arrived without a phone or email its customer. */
  @PostMapping("/leads/{publicId}/customer")
  @PreAuthorize("hasAuthority('" + Permissions.CUSTOMERS_MANAGE + "')")
  public CrmDtos.LeadDetail addCustomer(
      @PathVariable String publicId,
      @Valid @RequestBody com.cargem.crm.api.CustomerDtos.CreateCustomerRequest body) {
    return customerProfiles.addToLead(publicId, body);
  }

  @PostMapping("/leads/{publicId}/assign")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_ASSIGN_LEAD + "')")
  public CrmDtos.LeadDetail assign(
      @PathVariable String publicId, @Valid @RequestBody AssignBody body) {
    return leads.assign(publicId, new CrmDtos.AssignLeadRequest(body.userId(), body.reason()));
  }

  /**
   * Creation body. Every field is optional, but at least one of phone, email, first name or
   * registration must be present (EP-LBC-003).
   */
  public record CreateLeadBody(
      @Size(max = 80) String firstName,
      @Size(max = 80) String lastName,
      @Size(max = 160) String email,
      @Size(max = 40) String phone,
      @Size(max = 40) String sourceCode,
      @Size(max = 12) String vehicleRegistration,
      @Size(max = 20) String title,
      @Size(max = 80) String middleName,
      @Size(max = 160) String companyName,
      @Size(max = 40) String telephone,
      @Size(max = 160) String addressLine1,
      @Size(max = 160) String addressLine2,
      @Size(max = 80) String city,
      @Size(max = 80) String county,
      @Size(max = 16) String postcode) {}

  public record StageBody(
      @NotBlank String stageCode,
      @Valid CrmDtos.ContactMade contact,
      @Valid CrmDtos.DepositPaid deposit,
      @Valid CrmDtos.StageBooking booking) {}

  public record BoardVisibilityBody(
      @jakarta.validation.constraints.NotEmpty @Size(max = 5000)
          java.util.List<java.util.UUID> leads,
      boolean hidden) {}

  public record LostBody(@NotBlank String reasonCode, String note) {}

  public record AssignBody(Long userId, String reason) {}

  /** Kept for symmetry with the other controllers; unused until a delete path exists. */
  @GetMapping("/ping")
  @PreAuthorize("hasAuthority('" + Permissions.CRM_VIEW_LEAD + "')")
  public ResponseEntity<String> ping() {
    return ResponseEntity.ok("ok");
  }
}
