package com.cargem.integration.internal.web;

import com.cargem.identity.api.Permissions;
import com.cargem.integration.api.GatewayDtos;
import com.cargem.integration.internal.gateway.GatewayStatusService;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The lead API gateway for staff (EP-GW, ADR-132): session-authenticated with CSRF, under the
 * plural path. Providers never call these; their own inbound paths come with their phases.
 */
@RestController
@RequestMapping("/api/v1/integrations/gateway")
public class GatewayController {

  private final GatewayStatusService gateway;

  public GatewayController(GatewayStatusService gateway) {
    this.gateway = gateway;
  }

  /** EP-GW-001. */
  @GetMapping("/connectors")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_VIEW + "')")
  public List<GatewayDtos.GatewayConnectorStatus> gatewayConnectors() {
    return gateway.connectors();
  }

  /** EP-GW-002. */
  @PostMapping("/connectors/{code}/poll")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_MANAGE + "')")
  public GatewayDtos.GatewayConnectorStatus gatewayPoll(@PathVariable String code) {
    return gateway.poll(code);
  }

  /** EP-GW-003. */
  @GetMapping("/items")
  @PreAuthorize("hasAuthority('" + Permissions.INTEGRATIONS_VIEW + "')")
  public GatewayDtos.GatewayItemList gatewayItems(
      @RequestParam String connector, @RequestParam(defaultValue = "0") int page) {
    return gateway.items(connector, page);
  }
}
