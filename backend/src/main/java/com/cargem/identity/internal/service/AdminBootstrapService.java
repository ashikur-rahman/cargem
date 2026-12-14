package com.cargem.identity.internal.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the break-glass administrator of one dealership.
 *
 * <p>This uses explicit SQL rather than JPA on purpose. The bootstrap runs once at startup, before
 * any request, and it must insert a user and then rows that reference it. Hibernate's statement
 * batching can reorder those inserts within a flush, which violates the foreign key; issuing them
 * as ordered statements removes the ambiguity entirely.
 *
 * <p>Since V22 an administrator is an administrator <em>of a dealership</em>: the user holds an
 * ACTIVE membership of it and SYSTEM_ADMIN there (design §4.2). It grants no platform permission
 * (MD-08); that is a separate, not yet approved, start-up mechanism.
 */
@Service
public class AdminBootstrapService {

  private final JdbcTemplate jdbc;
  private final PasswordEncoder encoder;

  public AdminBootstrapService(JdbcTemplate jdbc, PasswordEncoder encoder) {
    this.jdbc = jdbc;
    this.encoder = encoder;
  }

  /**
   * The dealership the bootstrap looks after: the active dealership with the configured code, or —
   * when no code is configured — the only active dealership. Empty when that is ambiguous, so the
   * bootstrap never guesses which dealership an administrator belongs to.
   */
  @Transactional(readOnly = true)
  public Optional<Long> resolveDealership(String configuredCode) {
    List<Long> ids =
        (configuredCode == null || configuredCode.isBlank())
            ? jdbc.queryForList("SELECT id FROM dealerships WHERE active", Long.class)
            : jdbc.queryForList(
                "SELECT id FROM dealerships WHERE active AND code = ?",
                Long.class,
                configuredCode.trim().toUpperCase());
    return ids.size() == 1 ? Optional.of(ids.get(0)) : Optional.empty();
  }

  /**
   * True when the dealership has at least one ACTIVE user, with an ACTIVE membership, holding
   * SYSTEM_ADMIN there.
   */
  @Transactional(readOnly = true)
  public boolean hasActiveAdmin(long dealershipId) {
    Integer count =
        jdbc.queryForObject(
            """
            SELECT count(*)
            FROM user_roles ur
              JOIN roles r  ON r.id = ur.role_id
              JOIN users u  ON u.id = ur.user_id
              JOIN dealership_memberships m ON m.user_id = ur.user_id
                                           AND m.dealership_id = ur.dealership_id
            WHERE r.code = 'SYSTEM_ADMIN'
              AND ur.dealership_id = ?
              AND u.status = 'ACTIVE'
              AND u.deleted_at IS NULL
              AND m.status = 'ACTIVE'
            """,
            Integer.class,
            dealershipId);
    return count != null && count > 0;
  }

  /**
   * Creates or reactivates the administrator account, admits it to the dealership and grants
   * SYSTEM_ADMIN there.
   *
   * <p>Statements are executed in dependency order (user, membership, role) in a single
   * transaction, so either all exist afterwards or none does.
   *
   * @throws IllegalStateException when the account belongs to another dealership: a break-glass
   *     path must not move a person between dealerships
   */
  @Transactional
  public void ensureAdministrator(
      long dealershipId,
      String username,
      String email,
      String rawPassword,
      boolean requirePasswordChange) {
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

    List<Long> elsewhere =
        jdbc.queryForList(
            """
            SELECT dealership_id FROM dealership_memberships
            WHERE user_id = ? AND status <> 'ENDED' AND dealership_id <> ?
            """,
            Long.class,
            userId,
            dealershipId);
    if (!elsewhere.isEmpty()) {
      throw new IllegalStateException(
          "The bootstrap administrator account belongs to another dealership; refusing to move it");
    }

    // Admit the account to the dealership: a new membership, or the existing one made ACTIVE.
    jdbc.update(
        """
        INSERT INTO dealership_memberships (user_id, dealership_id, status, site_scope)
        VALUES (?, ?, 'ACTIVE', 'LISTED')
        ON CONFLICT (user_id, dealership_id) DO UPDATE
           SET status = 'ACTIVE', ended_at = NULL, ended_by = NULL, end_reason = NULL,
               version = dealership_memberships.version + 1
         WHERE dealership_memberships.status <> 'ACTIVE'
        """,
        userId,
        dealershipId);

    Integer alreadyGranted =
        jdbc.queryForObject(
            """
            SELECT count(*)
            FROM user_roles ur JOIN roles r ON r.id = ur.role_id
            WHERE ur.user_id = ? AND ur.dealership_id = ? AND r.code = 'SYSTEM_ADMIN'
            """,
            Integer.class,
            userId,
            dealershipId);
    if (alreadyGranted == null || alreadyGranted == 0) {
      jdbc.update(
          """
          INSERT INTO user_roles (user_id, dealership_id, role_id, assigned_at)
          SELECT ?, ?, r.id, ? FROM roles r WHERE r.code = 'SYSTEM_ADMIN'
          """,
          userId,
          dealershipId,
          java.sql.Timestamp.from(now));
    }
  }
}
