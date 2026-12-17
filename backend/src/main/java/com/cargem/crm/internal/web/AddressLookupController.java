package com.cargem.crm.internal.web;

import com.cargem.crm.api.AddressDtos;
import com.cargem.crm.internal.service.AddressLookupService;
import com.cargem.identity.api.Permissions;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * EP-ADDR-001 (ADR-114): the addresses at a postcode, for whoever may edit a customer's details.
 */
@RestController
public class AddressLookupController {

  private final AddressLookupService lookup;

  public AddressLookupController(AddressLookupService lookup) {
    this.lookup = lookup;
  }

  @GetMapping("/api/v1/address-lookup")
  @PreAuthorize("hasAuthority('" + Permissions.CUSTOMERS_EDIT_DETAILS + "')")
  public List<AddressDtos.Address> lookup(@RequestParam String postcode) {
    return lookup.lookup(postcode);
  }
}
