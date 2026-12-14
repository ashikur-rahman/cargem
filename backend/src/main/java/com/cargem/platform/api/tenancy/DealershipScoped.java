package com.cargem.platform.api.tenancy;

/**
 * Something that acts inside exactly one dealership: a signed-in member, or a partner API client.
 *
 * <p>The authenticated principal implements this, and it is the only source of the dealership a
 * request works in (AGENTS.md §6.1a, ADR-096). A header, query parameter or request body never is.
 */
public interface DealershipScoped {

  /**
   * Returned when no dealership is in scope. No dealership has this id, so a query scoped to it
   * matches nothing and a row written with it is refused by the dealership foreign key.
   */
  long NO_DEALERSHIP = -1L;

  /** The dealership this principal acts in. */
  long dealershipId();
}
