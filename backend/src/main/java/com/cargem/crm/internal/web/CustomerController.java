package com.cargem.crm.internal.web;

import com.cargem.crm.api.CustomerDtos;
import com.cargem.crm.internal.service.CustomerProfileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/crm/customers")
public class CustomerController {

  private final CustomerProfileService customers;
  private final com.cargem.crm.internal.service.CustomerDirectoryService directory;

  public CustomerController(
      CustomerProfileService customers,
      com.cargem.crm.internal.service.CustomerDirectoryService directory) {
    this.customers = customers;
    this.directory = directory;
  }

  /**
   * Uses {@code customers.manage} — the catalogue has no {@code crm.customer.manage}, although
   * FR-CRM-057 cites it. Do not gate on a code that does not exist; the gap is recorded.
   */
  /**
   * EP-CUST-008 (ADR-128): the customer list, filtered by lead source and searched by name, email,
   * phone, postcode or registration.
   */
  @GetMapping
  @PreAuthorize("hasAuthority('customers.directory')")
  public CustomerDtos.DirectoryPage list(
      @org.springframework.web.bind.annotation.RequestParam(required = false) String q,
      @org.springframework.web.bind.annotation.RequestParam(required = false) String source,
      @org.springframework.web.bind.annotation.RequestParam(required = false) String sort,
      @org.springframework.web.bind.annotation.RequestParam(required = false) Integer page,
      @org.springframework.web.bind.annotation.RequestParam(required = false) Integer size) {
    return directory.list(q, source, sort, page, size);
  }

  /** EP-CUST-009 (ADR-128): the lead sources the customer list can be filtered by. */
  @GetMapping("/sources")
  @PreAuthorize("hasAuthority('customers.directory')")
  public java.util.List<String> sources() {
    return directory.sourceCodes();
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @PreAuthorize("hasAuthority('customers.manage')")
  public CustomerDtos.CustomerDetail create(
      @Valid @RequestBody CustomerDtos.CreateCustomerRequest body) {
    return customers.create(body);
  }

  /** EP-CUST-010 (ADR-142): who already has this email or number. A POST keeps them out of logs. */
  @PostMapping("/match")
  @PreAuthorize("hasAuthority('customers.view')")
  public java.util.List<CustomerDtos.MatchedCustomer> match(
      @Valid @RequestBody CustomerDtos.CustomerMatchRequest body) {
    return customers.match(body);
  }

  @GetMapping("/{publicId}")
  @PreAuthorize("hasAuthority('customers.view')")
  public CustomerDtos.CustomerDetail detail(@PathVariable String publicId) {
    return customers.byPublicId(publicId);
  }

  /**
   * EP-CUST-003 (ADR-104): fill in or correct the details. With customers.manage alone (ADR-115) a
   * person may only fill in what is blank; the service refuses a change to a recorded detail.
   */
  @org.springframework.web.bind.annotation.PatchMapping("/{publicId}")
  @PreAuthorize("hasAnyAuthority('customers.edit_details', 'customers.manage')")
  public CustomerDtos.CustomerDetail update(
      @PathVariable String publicId, @Valid @RequestBody CustomerDtos.UpdateCustomerRequest body) {
    return customers.update(publicId, body);
  }

  /** EP-CUST-004: add an extra phone or email (adds only, so customers.manage may too: ADR-115). */
  @PostMapping("/{publicId}/contacts")
  @PreAuthorize("hasAnyAuthority('customers.edit_details', 'customers.manage')")
  public CustomerDtos.CustomerDetail addContact(
      @PathVariable String publicId, @Valid @RequestBody CustomerDtos.AddContactRequest body) {
    return customers.addContact(publicId, body);
  }

  /** EP-CUST-007: assignment history across the customer's leads (ADR-116, meeting §9.4). */
  @GetMapping("/{publicId}/assignments")
  @PreAuthorize("hasAuthority('customers.view') and hasAuthority('crm.view_lead')")
  public java.util.List<com.cargem.crm.api.CrmDtos.CustomerAssignmentItem> assignments(
      @PathVariable String publicId) {
    return customers.assignments(publicId);
  }

  /** EP-CUST-006: who changed the profile, when and what. */
  @GetMapping("/{publicId}/changes")
  @PreAuthorize("hasAuthority('customers.view')")
  public java.util.List<CustomerDtos.ChangeItem> changes(@PathVariable String publicId) {
    return customers.changes(publicId);
  }

  /** EP-CUST-005: remove an extra phone or email. */
  @org.springframework.web.bind.annotation.DeleteMapping("/{publicId}/contacts/{contactId}")
  @PreAuthorize("hasAuthority('customers.edit_details')")
  public CustomerDtos.CustomerDetail removeContact(
      @PathVariable String publicId, @PathVariable long contactId) {
    return customers.removeContact(publicId, contactId);
  }
}
