package com.cargem.integration.internal.web;

import com.cargem.identity.api.Permissions;
import com.cargem.integration.api.WhatsAppDtos;
import com.cargem.integration.internal.whatsapp.WhatsAppNumberService;
import com.cargem.integration.internal.whatsapp.WhatsAppWebhookService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The WhatsApp connection for staff (EP-WA-001, EP-WA-013 and 014, ADR-160, ADR-161). */
@RestController
@RequestMapping("/api/v1/integrations/whatsapp")
public class WhatsAppController {

  private final WhatsAppWebhookService whatsapp;
  private final WhatsAppNumberService number;

  public WhatsAppController(WhatsAppWebhookService whatsapp, WhatsAppNumberService number) {
    this.whatsapp = whatsapp;
    this.number = number;
  }

  /** EP-WA-001. */
  @GetMapping("/status")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_VIEW + "')")
  public WhatsAppDtos.WhatsAppStatus whatsappStatus() {
    return whatsapp.status(WhatsAppWebhookController.PATH);
  }

  /** EP-WA-013: asks Meta about Cargem's number. */
  @GetMapping("/number")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_VIEW + "')")
  public WhatsAppDtos.WhatsAppNumber number() {
    return number.look();
  }

  /** EP-WA-014: does what is still missing at Meta, or connects the number again for a new name. */
  @PostMapping("/number/connect")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_MANAGE + "')")
  public WhatsAppDtos.WhatsAppNumber connect(@RequestBody WhatsAppDtos.WhatsAppConnect request) {
    return number.connect(request.pin(), request.again());
  }
}
