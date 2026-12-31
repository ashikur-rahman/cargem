package com.cargem.integration.internal.whatsapp;

import com.cargem.platform.api.tenancy.DealershipScoped;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** The one dealership WhatsApp is set up for, and acting for it without a user (ADR-160). */
@Component
class WhatsAppDealership {

  /** Holds no user, no authority and no secret. */
  record WhatsAppPrincipal(long dealershipId) implements DealershipScoped {
    @Override
    public String toString() {
      return "connector " + WhatsAppWebhookService.CONNECTOR;
    }
  }

  private final WhatsAppSettings settings;
  private final JdbcTemplate jdbc;

  WhatsAppDealership(WhatsAppSettings settings, JdbcTemplate jdbc) {
    this.settings = settings;
    this.jdbc = jdbc;
  }

  Optional<Long> id() {
    List<Long> ids =
        jdbc.queryForList(
            "SELECT id FROM dealerships WHERE active AND code = ?",
            Long.class,
            settings.dealershipCode());
    return ids.size() == 1 ? Optional.of(ids.get(0)) : Optional.empty();
  }

  <T> T as(long dealershipId, Supplier<T> work) {
    SecurityContext previous = SecurityContextHolder.getContext();
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        new UsernamePasswordAuthenticationToken(
            new WhatsAppPrincipal(dealershipId), null, List.of()));
    SecurityContextHolder.setContext(context);
    try {
      return work.get();
    } finally {
      SecurityContextHolder.setContext(previous);
    }
  }
}
