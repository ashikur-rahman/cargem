package com.cargem.platform.api.tenancy;

import java.util.OptionalLong;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * The dealership of whatever principal is acting: a signed-in member, a partner API client, or a
 * background connector (ADR-096, ADR-102). Empty when nothing is in scope; it never widens.
 */
public final class CurrentDealership {

  private CurrentDealership() {}

  public static OptionalLong get() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.getPrincipal() instanceof DealershipScoped scoped) {
      return OptionalLong.of(scoped.dealershipId());
    }
    return OptionalLong.empty();
  }
}
