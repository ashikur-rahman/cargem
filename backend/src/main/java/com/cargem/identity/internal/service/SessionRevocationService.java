package com.cargem.identity.internal.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Removes a user's sessions from the session store.
 *
 * <p>Spring Session JDBC keys sessions by {@code primary_id} with a {@code principal_name} index;
 * deleting the attribute rows first then the session rows is the supported way to evict without
 * waiting for expiry. This is what makes "disabled a minute ago, refused now" true rather than
 * aspirational, because it does not depend on the in-flight-request cache TTL.
 */
@Service
public class SessionRevocationService {

  private final JdbcTemplate jdbc;

  public SessionRevocationService(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * Delete every session belonging to the given principal name (the user's email).
   *
   * <p>Uses a new transaction so that a revocation is committed even if the surrounding business
   * transaction later rolls back — the opposite would be unsafe: a failed edit must not leave a
   * revoked user still logged in.
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void revokeByPrincipalName(String principalName) {
    if (principalName == null || principalName.isBlank()) {
      return;
    }
    jdbc.update(
        """
        DELETE FROM spring_session_attributes
        WHERE session_primary_id IN (
            SELECT primary_id FROM spring_session WHERE principal_name = ?
        )
        """,
        principalName);
    jdbc.update("DELETE FROM spring_session WHERE principal_name = ?", principalName);
  }
}
