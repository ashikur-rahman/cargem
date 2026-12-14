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

  public CustomerController(CustomerProfileService customers) {
    this.customers = customers;
  }

  /**
   * Uses {@code customers.manage} — the catalogue has no {@code crm.customer.manage}, although
   * FR-CRM-057 cites it. Do not gate on a code that does not exist; the gap is recorded.
   */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @PreAuthorize("hasAuthority('customers.manage')")
  public CustomerDtos.CustomerDetail create(
      @Valid @RequestBody CustomerDtos.CreateCustomerRequest body) {
    return customers.create(body);
  }

  @GetMapping("/{publicId}")
  @PreAuthorize("hasAuthority('customers.view')")
  public CustomerDtos.CustomerDetail detail(@PathVariable String publicId) {
    return customers.byPublicId(publicId);
  }
}
