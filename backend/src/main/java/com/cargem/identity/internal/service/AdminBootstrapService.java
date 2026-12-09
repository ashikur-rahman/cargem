package com.cargem.identity.internal.service;

import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the break-glass administrator.
 *
 * <p>This uses explicit SQL rather than JPA on purpose. The bootstrap runs once at startup, before
 * any request, and it must insert a user and then a join row that references it. Hibernate's
 * statement batching can reorder those two inserts within a flush, which violates the foreign key;
 * issuing them as two ordered statements removes the ambiguity entirely.
 */
@Service
public class AdminBootstrapService {

  private final JdbcTemplate jdbc;
  private final PasswordEncoder encoder;

  public AdminBootstrapService(JdbcTemplate jdbc, PasswordEncoder encoder) {
    this.jdbc = jdbc;
    this.encoder = encoder;
  }

  /** True when at least one non-deleted, ACTIVE user holds SYSTEM_ADMIN. */
  @Transactional(readOnly = true)
  public boolean hasActiveAdmin() {
    Integer count =
        jdbc.queryForObject(
            """
            SELECT count(*)
            FROM user_roles ur
              JOIN roles r  ON r.id = ur.role_id
              JOIN users u  ON u.id = ur.user_id
            WHERE r.code = 'SYSTEM_ADMIN'
              AND u.status = 'ACTIVE'
              AND u.deleted_at IS NULL
            """,
            Integer.class);
    return count != null && count > 0;
  }

  /**
   * Creates or reactivates the administrator account and grants SYSTEM_ADMIN.
   *
   * <p>Statements are executed in dependency order (user, then join row) in a single transaction,
   * so either both exist afterwards or neither does.
   */
  @Transactional
  public void ensureAdministrator(
      String username, String email, String rawPassword, boolean requirePasswordChange) {
    Instant now = Instant.now();
    String hash = encoder.encode(rawPassword);
    String normalisedUsername = username.trim().toLowerCase();
    String normalisedEmail = (email == null || email.isBlank()) ? null : email.trim().toLowerCase();

    List<Long> existing =
        jdbc.query(
            "SELECT id FROM users WHERE lower(username::text) = lower(?) AND deleted_at IS NULL",
            (rs, i) -> rs.getLong(1),
            normalisedUsername);

    long userId;
    if (existing.isEmpty()) {
      userId =
          jdbc.queryForObject(
              """
              INSERT INTO users (username, email, password_hash, first_name, last_name, status,
                                 must_change_password, security_version, created_at, updated_at)
              VALUES (?, ?, ?, 'System', 'Administrator', 'ACTIVE', ?, 1, ?, ?)
              RETURNING id
              """,
              Long.class,
              normalisedUsername,
              normalisedEmail,
              hash,
              requirePasswordChange,
              java.sql.Timestamp.from(now),
              java.sql.Timestamp.from(now));
    } else {
      userId = existing.get(0);
      jdbc.update(
          """
          UPDATE users
             SET password_hash = ?, status = 'ACTIVE', must_change_password = ?,
                 failed_attempts = 0, locked_until = NULL,
                 security_version = security_version + 1, updated_at = ?
           WHERE id = ?
          """,
          hash,
          requirePasswordChange,
          java.sql.Timestamp.from(now),
          userId);
    }

    // The user row exists within this transaction, so the foreign key is satisfiable.
    Integer alreadyGranted =
        jdbc.queryForObject(
            """
            SELECT count(*)
            FROM user_roles ur JOIN roles r ON r.id = ur.role_id
            WHERE ur.user_id = ? AND r.code = 'SYSTEM_ADMIN'
            """,
            Integer.class,
            userId);

    if (alreadyGranted == null || alreadyGranted == 0) {
      jdbc.update(
          """
          INSERT INTO user_roles (user_id, role_id, assigned_at)
          SELECT ?, r.id, ? FROM roles r WHERE r.code = 'SYSTEM_ADMIN'
          """,
          userId,
          java.sql.Timestamp.from(now));
    }
  }
}
