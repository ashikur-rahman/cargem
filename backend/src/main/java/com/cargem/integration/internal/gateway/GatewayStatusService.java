package com.cargem.integration.internal.gateway;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.identity.api.IdentityPort;
import com.cargem.integration.api.GatewayDtos;
import com.cargem.integration.internal.domain.IngestionItem;
import com.cargem.integration.internal.domain.IntegrationConnector;
import com.cargem.integration.internal.repo.IngestionItemRepository;
import com.cargem.integration.internal.repo.IntegrationConnectorRepository;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * EP-GW-001…003 (ADR-132): the gateway's providers, "Poll now" and what was received, for the
 * caller's dealership only. A provider configured for another dealership shows as not configured,
 * with no details.
 */
@Service
public class GatewayStatusService {

  static final int PAGE_SIZE = 30;

  private final LeadGateway gateway;
  private final IntegrationConnectorRepository connectors;
  private final IngestionItemRepository items;
  private final IdentityPort identity;
  private final AuditPort audit;

  public GatewayStatusService(
      LeadGateway gateway,
      IntegrationConnectorRepository connectors,
      IngestionItemRepository items,
      IdentityPort identity,
      AuditPort audit) {
    this.gateway = gateway;
    this.connectors = connectors;
    this.items = items;
    this.identity = identity;
    this.audit = audit;
  }

  /** EP-GW-001. */
  @Transactional(readOnly = true)
  public List<GatewayDtos.GatewayConnectorStatus> connectors() {
    return gateway.providers().stream().map(this::status).toList();
  }

  /** EP-GW-002: fetch now. 404 for an unknown code; 409 when not configured or already running. */
  public GatewayDtos.GatewayConnectorStatus poll(String code) {
    LeadProvider provider =
        gateway
            .provider(code)
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "No such provider"));
    if (!ownsProvider(provider)) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "This provider is not configured for your dealership");
    }
    LeadGateway.PollResult result = gateway.poll(provider, true);
    if (!result.ran()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, result.error());
    }
    audit.record(
        AuditAction.GATEWAY_CONNECTOR_POLLED,
        "INTEGRATION_CONNECTOR",
        null,
        null,
        provider.code(),
        Map.of(
            "listed", result.listed(),
            "added", result.added(),
            "ok", result.error() == null));
    return status(provider);
  }

  /** EP-GW-003: one connector's records, newest first. */
  @Transactional(readOnly = true)
  public GatewayDtos.GatewayItemList items(String code, int page) {
    PageRequest request = PageRequest.of(Math.max(0, page), PAGE_SIZE);
    Optional<IntegrationConnector> connector =
        gateway.provider(code).flatMap(p -> connectors.findByCode(p.code()));
    if (connector.isEmpty()) {
      return new GatewayDtos.GatewayItemList(List.of(), 0, request.getPageNumber(), PAGE_SIZE);
    }
    var found =
        items.findPageByChannelAndConnectorIdOrderByReceivedAtDescIdDesc(
            IngestionItem.CHANNEL_API, connector.get().getId(), request);
    String name = connector.get().getCode();
    return new GatewayDtos.GatewayItemList(
        found.getContent().stream().map(i -> view(name, i)).toList(),
        found.getTotalElements(),
        request.getPageNumber(),
        PAGE_SIZE);
  }

  private GatewayDtos.GatewayConnectorStatus status(LeadProvider provider) {
    if (!ownsProvider(provider)) {
      return new GatewayDtos.GatewayConnectorStatus(
          provider.code(),
          provider.provider(),
          provider.mode(),
          null,
          false,
          false,
          provider.configured() ? List.of() : provider.missingSettings(),
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          0);
    }
    Optional<IntegrationConnector> connector = connectors.findByCode(provider.code());
    Instant last = connector.map(IntegrationConnector::getLastAttemptedAt).orElse(null);
    Instant backoff = connector.map(gateway::backoffUntil).orElse(null);
    JsonNode check = connector.map(gateway::lastCheck).orElse(null);
    boolean scheduled = provider.scheduledPolling();
    Instant next = null;
    if (scheduled) {
      next = last == null ? null : last.plus(provider.pollInterval());
      if (backoff != null && (next == null || backoff.isAfter(next))) {
        next = backoff;
      }
    }
    return new GatewayDtos.GatewayConnectorStatus(
        provider.code(),
        provider.provider(),
        provider.mode(),
        provider.environment(),
        true,
        scheduled,
        List.of(),
        connector.map(IntegrationConnector::getStatus).orElse("ACTIVE"),
        provider.pollInterval().toMinutes(),
        last,
        connector.map(IntegrationConnector::getLastSuccessfulAt).orElse(null),
        next,
        backoff,
        connector.map(IntegrationConnector::getLastError).orElse(null),
        check == null || check.isMissingNode()
            ? null
            : new GatewayDtos.GatewayLastCheck(
                check.path("listed").asInt(),
                check.path("added").asInt(),
                check.path("alreadyHeld").asInt(),
                check.path("failed").asInt()),
        connector.map(c -> items.countByConnectorId(c.getId())).orElse(0L));
  }

  /** Configured, and for the caller's own dealership. */
  private boolean ownsProvider(LeadProvider provider) {
    Optional<Long> mine = identity.currentUser().map(IdentityPort.CurrentUser::dealershipId);
    Optional<Long> theirs = gateway.dealershipId(provider);
    return mine.isPresent() && theirs.isPresent() && mine.get().equals(theirs.get());
  }

  private static GatewayDtos.GatewayItemView view(String connector, IngestionItem item) {
    String ref = item.getExternalRef();
    int at = ref.indexOf('@');
    String key = at < 0 ? ref : ref.substring(0, at);
    return new GatewayDtos.GatewayItemView(
        item.getId(),
        connector,
        key.substring(key.lastIndexOf(':') + 1),
        item.getReceivedAt(),
        item.getState(),
        item.getFailureDetail(),
        item.getLeadPublicId() == null ? null : item.getLeadPublicId().toString(),
        item.getLeadOutcome(),
        item.isSandbox(),
        item.getAttempts());
  }
}
