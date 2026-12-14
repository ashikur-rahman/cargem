package com.cargem.platform.internal.tenancy;

import com.cargem.platform.api.tenancy.DealershipScoped;
import java.util.Map;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Supplies the dealership to Hibernate's {@code @TenantId} columns (ADR-096).
 *
 * <p>Every entity on a dealership-scoped table carries {@code @TenantId}. Hibernate then writes the
 * current dealership into each new row and adds {@code dealership_id = ?} to every query it builds,
 * so a repository method cannot forget the scope.
 *
 * <p>The dealership comes only from the authenticated principal. With no principal — sign-in, the
 * start-up runner, a background thread — the scope is {@link DealershipScoped#NO_DEALERSHIP}: reads
 * match nothing and writes are refused by the foreign key. It never widens to "all dealerships"
 * ({@code isRoot} is always false; ADR-045, MULTI_TENANCY §3.1).
 */
@Component
public class DealershipTenantResolver
    implements CurrentTenantIdentifierResolver<Long>, HibernatePropertiesCustomizer {

  @Override
  public Long resolveCurrentTenantIdentifier() {
    return currentDealership();
  }

  /** The dealership of the authenticated principal, or {@code NO_DEALERSHIP}. */
  public static long currentDealership() {
    // Reading the security context can load it from the session store for the first time in a
    // request. Spring Session opens a transaction to do that, which opens an entity manager, which
    // asks this resolver again. That inner transaction only reads the session tables, never a
    // dealership's rows, so it is given no dealership instead of recursing.
    if (RESOLVING.get()) {
      return DealershipScoped.NO_DEALERSHIP;
    }
    RESOLVING.set(Boolean.TRUE);
    try {
      Authentication auth = SecurityContextHolder.getContext().getAuthentication();
      if (auth != null && auth.getPrincipal() instanceof DealershipScoped scoped) {
        return scoped.dealershipId();
      }
      return DealershipScoped.NO_DEALERSHIP;
    } finally {
      RESOLVING.remove();
    }
  }

  private static final ThreadLocal<Boolean> RESOLVING = ThreadLocal.withInitial(() -> false);

  @Override
  public boolean validateExistingCurrentSessions() {
    return false;
  }

  @Override
  public boolean isRoot(Long tenantId) {
    // No identifier ever bypasses the restriction. Platform work that must see another dealership
    // goes through an explicit, audited support grant (ADR-051), not a privileged tenant id.
    return false;
  }

  @Override
  public void customize(Map<String, Object> hibernateProperties) {
    hibernateProperties.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
  }
}
