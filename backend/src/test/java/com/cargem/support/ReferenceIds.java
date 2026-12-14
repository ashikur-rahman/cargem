package com.cargem.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Reads reference identifiers straight from the database.
 *
 * <p>Tests must not derive ids by parsing a role list: a role may legitimately lack `roles.view`,
 * and a helper that depends on an endpoint turns a permissions test into a test of the helper. This
 * reads the seeded data directly, which is exactly what the seed migration produced.
 */
@Component
public class ReferenceIds {

  private final JdbcTemplate jdbc;

  @Autowired
  public ReferenceIds(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public int roleId(String code) {
    Integer id = jdbc.queryForObject("SELECT id FROM roles WHERE code = ?", Integer.class, code);
    if (id == null) {
      throw new IllegalStateException("Role not seeded: " + code);
    }
    return id;
  }

  public long userId(String email) {
    Long id =
        jdbc.queryForObject(
            "SELECT id FROM users WHERE lower(email::text) = lower(?)", Long.class, email);
    if (id == null) {
      throw new IllegalStateException("User not found: " + email);
    }
    return id;
  }

  public long versionOf(String email) {
    Long version =
        jdbc.queryForObject(
            "SELECT version FROM users WHERE lower(email::text) = lower(?)", Long.class, email);
    return version == null ? 0 : version;
  }

  public String statusOf(String email) {
    return jdbc.queryForObject(
        "SELECT status FROM users WHERE lower(email::text) = lower(?)", String.class, email);
  }

  public int countSessionsFor(String email) {
    Integer count =
        jdbc.queryForObject(
            // The username is the principal name since V13 (ADR-073).
            """
            SELECT count(*) FROM spring_session s
              JOIN users u ON u.username::text = s.principal_name
            WHERE lower(u.email::text) = lower(?)
            """,
            Integer.class,
            email);
    return count == null ? 0 : count;
  }
}
