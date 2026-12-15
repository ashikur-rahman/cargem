package com.cargem.integration.internal.web;

import com.cargem.identity.api.Permissions;
import com.cargem.integration.api.EmailIntakeDtos;
import com.cargem.integration.internal.mailbox.MailboxStatusService;
import com.cargem.integration.internal.service.EmailIngestionService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Email lead intake for staff (EP-MAIL). Session-authenticated with CSRF, under the plural path so
 * it never falls into the partner API-key chain at {@code /api/v1/integration/**}.
 */
@RestController
@RequestMapping("/api/v1/integrations/email")
public class EmailIntakeController {

  private final EmailIngestionService ingestion;
  private final MailboxStatusService mailbox;

  public EmailIntakeController(EmailIngestionService ingestion, MailboxStatusService mailbox) {
    this.ingestion = ingestion;
    this.mailbox = mailbox;
  }

  /** EP-MAIL-005: the Microsoft 365 mailbox reader for this dealership (ADR-102). */
  @GetMapping("/mailbox")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_VIEW + "')")
  public EmailIntakeDtos.MailboxStatus mailbox() {
    return mailbox.status();
  }

  /** EP-MAIL-006: read the mailbox now instead of waiting for the next check. */
  @PostMapping("/mailbox/check")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_MANAGE + "')")
  public EmailIntakeDtos.MailboxStatus checkMailbox() {
    return mailbox.checkNow();
  }

  @GetMapping("/items")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_VIEW + "')")
  public EmailIntakeDtos.IngestionList items(@RequestParam(required = false) String state) {
    return ingestion.list(state);
  }

  @GetMapping("/items/{id}")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_VIEW + "')")
  public EmailIntakeDtos.IngestionDetail item(@PathVariable long id) {
    return ingestion.detail(id);
  }

  @PostMapping("/items/{id}/retry")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_MANAGE + "')")
  public EmailIntakeDtos.IngestionItemView retry(@PathVariable long id) {
    return ingestion.retry(id);
  }

  @PostMapping("/mock")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_MANAGE + "')")
  public EmailIntakeDtos.IngestionItemView mock(
      @Valid @RequestBody EmailIntakeDtos.MockEmailRequest request) {
    return ingestion.ingestMock(request);
  }
}
