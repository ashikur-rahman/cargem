package com.cargem.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.identity.internal.service.PasswordService;
import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.TestUserFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * Authentication behaviour (TST-AUTH-001 … TST-AUTH-015).
 *
 * <p>The tests that matter here are the negative ones: uniform failure, single-use tokens, and the
 * session dying when the password changes.
 */
@Tag("security")
class AuthenticationTest extends IntegrationTestBase {

  @Test
  @DisplayName("valid credentials establish a session carrying the granted permissions")
  void loginSucceeds() {
    var session = as("ok@example.test", "SALES_EXECUTIVE");

    ResponseEntity<String> me = session.getRaw("/api/v1/auth/me");
    assertThat(me.getStatusCode().value()).isEqualTo(200);
    assertThat(me.getBody()).contains("ok@example.test");
    assertThat(me.getBody()).contains("SALES_EXECUTIVE");
    // A Sales Executive must not receive cost or profit permissions.
    assertThat(me.getBody()).doesNotContain("inventory.view_cost");
    assertThat(me.getBody()).doesNotContain("inventory.view_profit");
  }

  @Test
  @DisplayName("a wrong password and an unknown account are indistinguishable")
  void failuresAreUniform() {
    users.createActive("known@example.test", "EMPLOYEE");
    var anonymous = asAnonymous();

    ResponseEntity<String> wrongPassword =
        anonymous.post(
            "/api/v1/auth/login",
            """
            {"identifier":"known@example.test","password":"definitely-wrong-123"}
            """);

    ResponseEntity<String> unknownAccount =
        anonymous.post(
            "/api/v1/auth/login",
            """
            {"identifier":"nobody@example.test","password":"definitely-wrong-123"}
            """);

    assertThat(wrongPassword.getStatusCode().value()).isEqualTo(401);
    assertThat(unknownAccount.getStatusCode().value()).isEqualTo(401);
    assertThat(anonymous.problem(wrongPassword).code()).isEqualTo("INVALID_CREDENTIALS");
    assertThat(anonymous.problem(unknownAccount).code()).isEqualTo("INVALID_CREDENTIALS");
  }

  @Test
  @DisplayName("a wrong password does not reveal account state in the body")
  void failureBodyHasNoAccountState() {
    users.createActive("state@example.test", "EMPLOYEE");
    var anonymous = asAnonymous();

    ResponseEntity<String> response =
        anonymous.post(
            "/api/v1/auth/login",
            """
            {"identifier":"state@example.test","password":"wrong-password-here"}
            """);

    String body = response.getBody();
    assertThat(body).doesNotContainIgnoringCase("locked");
    assertThat(body).doesNotContainIgnoringCase("disabled");
    assertThat(body).doesNotContainIgnoringCase("suspended");
    assertThat(body).doesNotContainIgnoringCase("not found");
  }

  @Test
  @DisplayName("logout destroys the session so the cookie is no longer usable")
  void logoutDestroysSession() {
    var session = as("bye@example.test", "EMPLOYEE");
    assertThat(session.getRaw("/api/v1/auth/me").getStatusCode().value()).isEqualTo(200);

    assertThat(session.post("/api/v1/auth/logout", null).getStatusCode().value()).isEqualTo(204);
    assertThat(session.getRaw("/api/v1/auth/me").getStatusCode().value()).isEqualTo(401);
  }

  @Test
  @DisplayName("forgot-password is uniform and issues a single-use token")
  void forgotPasswordIssuesSingleUseToken() {
    users.createActive("reset@example.test", "EMPLOYEE");
    var anonymous = asAnonymous();

    ResponseEntity<String> known =
        anonymous.post("/api/v1/auth/forgot-password", "{\"identifier\":\"reset@example.test\"}");
    ResponseEntity<String> unknown =
        anonymous.post("/api/v1/auth/forgot-password", "{\"identifier\":\"ghost@example.test\"}");

    // Both 202: the response must not say whether the address is registered.
    assertThat(known.getStatusCode().value()).isEqualTo(202);
    assertThat(unknown.getStatusCode().value()).isEqualTo(202);

    Integer tokens =
        jdbc.queryForObject(
            "SELECT count(*) FROM user_tokens WHERE purpose = 'RESET'", Integer.class);
    assertThat(tokens).as("exactly one token for the real address").isEqualTo(1);
  }

  @Test
  @DisplayName("requesting a reset twice invalidates the earlier token")
  void resetInvalidatesEarlierToken() {
    users.createActive("twice@example.test", "EMPLOYEE");
    var anonymous = asAnonymous();

    anonymous.post("/api/v1/auth/forgot-password", "{\"identifier\":\"twice@example.test\"}");
    anonymous.post("/api/v1/auth/forgot-password", "{\"identifier\":\"twice@example.test\"}");

    Integer usable =
        jdbc.queryForObject(
            "SELECT count(*) FROM user_tokens WHERE purpose = 'RESET' AND used_at IS NULL",
            Integer.class);
    assertThat(usable).as("only the newest token remains usable").isEqualTo(1);
  }

  @Test
  @DisplayName("a reset revokes existing sessions and changes the password")
  void resetRevokesSessionsAndChangesPassword() {
    var user = users.createActive("victimreset@example.test", "EMPLOYEE");

    var existing = asAnonymous();
    existing.login("victimreset@example.test", TestUserFactory.PASSWORD);
    assertThat(existing.getRaw("/api/v1/auth/me").getStatusCode().value()).isEqualTo(200);

    // Issue a token directly so the test can complete the flow without reading email.
    String rawToken = "test-reset-token-0123456789abcdef";
    jdbc.update(
        """
        INSERT INTO user_tokens (user_id, purpose, token_hash, expires_at)
        VALUES (?, 'RESET', ?, now() + interval '1 hour')
        """,
        user.getId(),
        sha256(rawToken));

    var anonymous = asAnonymous();
    ResponseEntity<String> reset =
        anonymous.post(
            "/api/v1/auth/reset-password",
            "{\"token\":\"%s\",\"newPassword\":\"a-brand-new-password-9\"}".formatted(rawToken));
    assertThat(reset.getStatusCode().value()).isEqualTo(204);

    // The old session is gone.
    assertThat(existing.getRaw("/api/v1/auth/me").getStatusCode().value()).isEqualTo(401);

    // The new password works.
    var fresh = asAnonymous();
    fresh.login("victimreset@example.test", "a-brand-new-password-9");
    assertThat(fresh.getRaw("/api/v1/auth/me").getStatusCode().value()).isEqualTo(200);
  }

  @Test
  @DisplayName("a used reset token cannot be replayed")
  void resetTokenIsSingleUse() {
    var user = users.createActive("replay@example.test", "EMPLOYEE");
    String rawToken = "replay-token-0123456789abcdef";
    jdbc.update(
        """
        INSERT INTO user_tokens (user_id, purpose, token_hash, expires_at)
        VALUES (?, 'RESET', ?, now() + interval '1 hour')
        """,
        user.getId(),
        sha256(rawToken));

    var anonymous = asAnonymous();
    String body =
        "{\"token\":\"%s\",\"newPassword\":\"first-new-password-123\"}".formatted(rawToken);

    assertThat(anonymous.post("/api/v1/auth/reset-password", body).getStatusCode().value())
        .isEqualTo(204);

    ResponseEntity<String> replay =
        anonymous.post(
            "/api/v1/auth/reset-password",
            "{\"token\":\"%s\",\"newPassword\":\"second-new-password-123\"}".formatted(rawToken));
    assertThat(replay.getStatusCode().value()).isIn(400, 422);
  }

  @Test
  @DisplayName("a short password is rejected")
  void weakPasswordRejected() {
    var user = users.createActive("weak@example.test", "EMPLOYEE");
    String rawToken = "weak-token-0123456789abcdef";
    jdbc.update(
        """
        INSERT INTO user_tokens (user_id, purpose, token_hash, expires_at)
        VALUES (?, 'RESET', ?, now() + interval '1 hour')
        """,
        user.getId(),
        sha256(rawToken));

    var anonymous = asAnonymous();
    ResponseEntity<String> response =
        anonymous.post(
            "/api/v1/auth/reset-password",
            "{\"token\":\"%s\",\"newPassword\":\"short\"}".formatted(rawToken));

    assertThat(response.getStatusCode().value()).isEqualTo(422);
  }

  @Test
  @DisplayName("changing a password requires the current one")
  void changePasswordRequiresCurrent() {
    var session = as("change@example.test", "EMPLOYEE");

    ResponseEntity<String> wrong =
        session.post(
            "/api/v1/auth/change-password",
            """
            {"currentPassword":"not-the-right-one","newPassword":"a-new-password-1234"}
            """);
    assertThat(wrong.getStatusCode().value()).isEqualTo(403);

    ResponseEntity<String> right =
        session.post(
            "/api/v1/auth/change-password",
            """
            {"currentPassword":"%s","newPassword":"a-new-password-1234"}
            """
                .formatted(TestUserFactory.PASSWORD));
    assertThat(right.getStatusCode().value()).isEqualTo(204);
  }

  @Test
  @DisplayName("CSRF is enforced on a state-changing request without the header")
  void csrfIsEnforced() {
    // A deliberately raw call that omits the X-XSRF-TOKEN header but keeps the cookie.
    var session = asAnonymous();
    ResponseEntity<String> response =
        rest.postForEntity(
            "/api/v1/auth/forgot-password",
            new org.springframework.http.HttpEntity<>(
                "{\"identifier\":\"anyone@example.test\"}",
                new org.springframework.http.HttpHeaders() {
                  {
                    setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
                  }
                }),
            String.class);

    assertThat(response.getStatusCode().value()).isEqualTo(403);
  }

  @Test
  @DisplayName("a refused sign-in is recorded, and the fifth in a row locks the account (D-015)")
  void refusalsAreRecordedAndLock() {
    users.createActive("guessed@example.test", "EMPLOYEE");
    for (int i = 0; i < 5; i++) {
      ResponseEntity<String> refused =
          asAnonymous()
              .post(
                  "/api/v1/auth/login",
                  new HttpSession.AuthPayload("guessed@example.test", "wrong-password-123", null));
      assertThat(refused.getStatusCode().value()).isEqualTo(401);
    }

    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM login_attempts WHERE NOT successful", Integer.class))
        .isEqualTo(5);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'AUTH_LOGIN_FAILED'"
                    + " AND reason = 'BAD_PASSWORD'",
                Integer.class))
        .isEqualTo(5);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'LOGIN_LOCKED'", Integer.class))
        .isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT locked_until > now() FROM users WHERE username = 'guessed'", Boolean.class))
        .isTrue();

    // Locked: the right password and code are refused too, with the same uniform answer.
    var anonymous = asAnonymous();
    ResponseEntity<String> locked =
        anonymous.post(
            "/api/v1/auth/login",
            new HttpSession.AuthPayload(
                "guessed@example.test",
                TestUserFactory.PASSWORD,
                TestUserFactory.nextTotpCode("guessed@example.test")));
    assertThat(locked.getStatusCode().value()).isEqualTo(401);
    assertThat(anonymous.problem(locked).code()).isEqualTo("INVALID_CREDENTIALS");
  }

  /** Short alias so the token inserts read clearly. */
  private static String sha256(String value) {
    return PasswordService.sha256(value);
  }
}
