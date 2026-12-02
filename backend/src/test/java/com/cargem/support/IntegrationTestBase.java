package com.cargem.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base for integration tests that need a real HTTP stack and a real database.
 *
 * <p>Deliberately **not** {@code @Transactional}: the request runs on a different thread, so a test
 * transaction would roll back before the endpoint could see the data, and any writes the endpoint
 * made would never commit. Tests clean up explicitly instead.
 *
 * <p>Testcontainers supplies PostgreSQL 16 because partial indexes, CITEXT and row locking are part
 * of the behaviour under test (ADR-022); H2 would pass tests that production fails.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      // The rate limiter is a real control and must stay enabled in production, but a test suite
      // signing many users in from one IP would trip it. Raise the ceiling rather than disable it,
      // so the limiter itself remains exercised by its own test.
      "cargem.security.rate-limit.login-per-minute-per-ip=10000",
      "cargem.security.rate-limit.forgot-password-per-hour-per-ip=10000"
    })
@ActiveProfiles("test")
public abstract class IntegrationTestBase {

  @Autowired protected TestRestTemplate rest;
  @Autowired protected ObjectMapper mapper;
  @Autowired protected TestUserFactory users;
  @Autowired protected JdbcTemplate jdbc;

  @BeforeEach
  void cleanDatabase() {
    // Children before parents; identity reset so ids are predictable between tests.
    jdbc.execute(
        """
        TRUNCATE TABLE audit_logs, login_attempts, password_history, user_tokens,
                       user_roles, user_profiles, spring_session_attributes, spring_session
        RESTART IDENTITY CASCADE
        """);
    jdbc.execute("TRUNCATE TABLE users RESTART IDENTITY CASCADE");
  }

  protected HttpSession asAnonymous() {
    return new HttpSession(rest, mapper);
  }

  /** Signs in as a freshly created user holding the given roles. */
  protected HttpSession as(String email, String... roleCodes) {
    users.createActive(email, roleCodes);
    HttpSession session = new HttpSession(rest, mapper);
    session.login(email, TestUserFactory.PASSWORD);
    return session;
  }
}
