package com.cargem.integration.internal.web;

import com.cargem.integration.internal.whatsapp.WhatsAppSignature;
import com.cargem.integration.internal.whatsapp.WhatsAppWebhookService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The address Meta calls (EP-WA-002/003, ADR-160). Public by design: no session, no cookie and no
 * CSRF token. The verify token proves the first, Meta's signature over the raw body the second.
 */
@Hidden
@RestController
@RequestMapping(WhatsAppWebhookController.PATH)
public class WhatsAppWebhookController {

  public static final String PATH = "/api/v1/webhooks/whatsapp";

  /** Meta's largest call is 3 MB. */
  private static final int MAX_BODY = 3 * 1024 * 1024;

  private static final Logger log = LoggerFactory.getLogger(WhatsAppWebhookController.class);

  private final WhatsAppWebhookService webhook;

  public WhatsAppWebhookController(WhatsAppWebhookService webhook) {
    this.webhook = webhook;
  }

  /** EP-WA-002: Meta checks the address and wants its challenge back. */
  @GetMapping
  @PreAuthorize("permitAll()")
  public ResponseEntity<String> verify(
      @RequestParam(name = "hub.mode", required = false) String mode,
      @RequestParam(name = "hub.verify_token", required = false) String token,
      @RequestParam(name = "hub.challenge", required = false) String challenge) {
    // Meta's challenge is a number; nothing else is ever sent back.
    if (challenge == null
        || !challenge.matches("[A-Za-z0-9_-]{1,200}")
        || !webhook.verify(mode, token)) {
      return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }
    return ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN).body(challenge);
  }

  /** EP-WA-003: messages and delivery updates. Anything but 200 makes Meta try again later. */
  @PostMapping
  @PreAuthorize("permitAll()")
  public ResponseEntity<Void> receive(HttpServletRequest request) throws IOException {
    byte[] body = request.getInputStream().readNBytes(MAX_BODY + 1);
    if (body.length > MAX_BODY) {
      return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).build();
    }
    try {
      return switch (webhook.receive(body, request.getHeader(WhatsAppSignature.HEADER))) {
        case SAVED, ALREADY_HELD, NOT_WHATSAPP -> ResponseEntity.ok().build();
        case NOT_RECEIVING -> ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        case BAD_SIGNATURE -> ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        case UNREADABLE -> ResponseEntity.badRequest().build();
      };
    } catch (RuntimeException ex) {
      // The class only: a database message can quote the row, and that is a customer's message.
      log.error("WhatsApp webhook: a call was not saved ({})", ex.getClass().getSimpleName());
      return ResponseEntity.internalServerError().build();
    }
  }
}
