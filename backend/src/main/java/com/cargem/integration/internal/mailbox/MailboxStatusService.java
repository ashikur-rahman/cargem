package com.cargem.integration.internal.mailbox;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.api.IdentityPort;
import com.cargem.integration.api.EmailIntakeDtos;
import com.cargem.integration.internal.repo.IntegrationConnectorRepository;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** EP-MAIL-005/006: the mailbox reader's state, and "Check now" (ADR-102). */
@Service
public class MailboxStatusService {

  private final M365Settings settings;
  private final MailboxReader reader;
  private final IntegrationConnectorRepository connectors;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final ObjectMapper json;
  private final boolean manualUploadEnabled;

  public MailboxStatusService(
      M365Settings settings,
      MailboxReader reader,
      IntegrationConnectorRepository connectors,
      IdentityPort identity,
      AuditPort audit,
      ObjectMapper json,
      @Value("${cargem.integration.mail-mock.enabled:false}") boolean manualUploadEnabled) {
    this.settings = settings;
    this.reader = reader;
    this.connectors = connectors;
    this.identity = identity;
    this.audit = audit;
    this.json = json;
    this.manualUploadEnabled = manualUploadEnabled;
  }

  @Transactional(readOnly = true)
  public EmailIntakeDtos.MailboxStatus status() {
    if (!ownsMailbox()) {
      // Not this dealership's mailbox (or none configured): say only what is missing here.
      boolean otherDealership = settings.configured();
      return new EmailIntakeDtos.MailboxStatus(
          false,
          !otherDealership && settings.enabled(),
          otherDealership ? List.of() : settings.missing(),
          null,
          null,
          settings.pollInterval().toMinutes(),
          null,
          null,
          null,
          null,
          null,
          manualUploadEnabled);
    }
    var connector = connectors.findByCode(MailboxReader.CONNECTOR);
    JsonNode last =
        connector.map(c -> read(c.getConfig()).path("lastCheck")).orElse(json.missingNode());
    var lastAttempt = connector.map(c -> c.getLastAttemptedAt()).orElse(null);
    return new EmailIntakeDtos.MailboxStatus(
        true,
        true,
        List.of(),
        settings.mailbox(),
        settings.folder(),
        settings.pollInterval().toMinutes(),
        lastAttempt,
        connector.map(c -> c.getLastSuccessfulAt()).orElse(null),
        lastAttempt == null ? null : lastAttempt.plus(settings.pollInterval()),
        connector.map(c -> c.getLastError()).orElse(null),
        last.isMissingNode()
            ? null
            : new EmailIntakeDtos.LastCheck(
                last.path("listed").asInt(),
                last.path("added").asInt(),
                last.path("alreadyHeld").asInt(),
                last.path("tooLarge").asInt(),
                last.path("putAside").asInt()),
        manualUploadEnabled);
  }

  /** EP-MAIL-006: check now. 404 unless this dealership's mailbox is connected. */
  public EmailIntakeDtos.MailboxStatus checkNow() {
    if (!ownsMailbox()) {
      throw new DomainException(ErrorCode.NOT_FOUND, "No mailbox is connected");
    }
    MailboxReader.CheckResult result = reader.check();
    audit.record(
        AuditAction.EMAIL_MAILBOX_CHECKED,
        "INTEGRATION_CONNECTOR",
        null,
        null,
        null,
        Map.of(
            "listed", result.listed(),
            "added", result.added(),
            "ok", result.ran() && result.error() == null));
    return status();
  }

  private boolean ownsMailbox() {
    Optional<Long> mine = identity.currentUser().map(IdentityPort.CurrentUser::dealershipId);
    Optional<Long> mailboxDealership = reader.dealershipId();
    return mine.isPresent()
        && mailboxDealership.isPresent()
        && mine.get().equals(mailboxDealership.get());
  }

  private JsonNode read(String config) {
    try {
      return json.readTree(config == null ? "{}" : config);
    } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
      return json.createObjectNode();
    }
  }
}
