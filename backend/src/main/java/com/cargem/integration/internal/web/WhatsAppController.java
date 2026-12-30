package com.cargem.integration.internal.web;

import com.cargem.identity.api.Permissions;
import com.cargem.integration.api.WhatsAppDtos;
import com.cargem.integration.internal.whatsapp.WhatsAppWebhookService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The WhatsApp connection for staff (EP-WA-001, ADR-160). */
@RestController
@RequestMapping("/api/v1/integrations/whatsapp")
public class WhatsAppController {

  private final WhatsAppWebhookService whatsapp;

  public WhatsAppController(WhatsAppWebhookService whatsapp) {
    this.whatsapp = whatsapp;
  }

  /** EP-WA-001. */
  @GetMapping("/status")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_VIEW + "')")
  public WhatsAppDtos.WhatsAppStatus whatsappStatus() {
    return whatsapp.status(WhatsAppWebhookController.PATH);
  }
}
