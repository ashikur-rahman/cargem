package com.cargem.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.HttpSession.AuthPayload;
import com.cargem.support.IntegrationTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * A new member waits in PENDING until an administrator of the dealership activates them (MD-11).
 * Neither creating the account nor the person setting a password admits them.
 */
@Tag("security")
class PendingMembershipTest extends IntegrationTestBase {

  private static final AtomicInteger RUN = new AtomicInteger();

  @Test
  @DisplayName("a created user is PENDING and cannot sign in, even with an active account")
  void createdUserIsPendingAndRefused() throws Exception {
    HttpSession admin =
        as("pending.admin" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    String username = "pending" + RUN.get();
    long id = create(admin, username);

    assertThat(membership(id)).isEqualTo("PENDING");
    assertThat(detail(admin, id).get("membershipStatus").asText()).isEqualTo("PENDING");

    // The account is made usable the way an accepted invitation would leave it: ACTIVE, with a
    // password. The membership is untouched, so sign-in must still be refused.
    jdbc.update("UPDATE users SET status = 'ACTIVE' WHERE id = ?", id);
    String password = temporaryPassword(admin, id);
    assertThat(signIn(username, password).getStatusCode().value()).isEqualTo(401);
  }

  @Test
  @DisplayName("an administrator's activation admits the user, and is audited with the actor")
  void activationAdmits() throws Exception {
    HttpSession admin = as("activator" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    String username = "activated" + RUN.get();
    long id = create(admin, username);
    long version = detail(admin, id).get("version").asLong();

    ResponseEntity<String> activated =
        admin.post(
            "/api/v1/users/" + id + "/status",
            "{\"status\":\"ACTIVE\",\"reason\":\"activate access\",\"version\":" + version + "}");
    assertThat(activated.getStatusCode().value()).as(activated.getBody()).isEqualTo(200);
    assertThat(membership(id)).isEqualTo("ACTIVE");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'USER_REACTIVATED'"
                    + " AND entity_id = ? AND actor_user_id IS NOT NULL"
                    + " AND changes ->> 'membership' = 'ACTIVE'",
                Integer.class,
                id))
        .isEqualTo(1);

    String password = temporaryPassword(admin, id);
    // Admitted: the session exists, restricted to replacing the temporary password.
    assertThat(signIn(username, password).getStatusCode().value()).isEqualTo(200);
  }

  // --- helpers ---------------------------------------------------------------------------------

  private long create(HttpSession admin, String username) throws Exception {
    long salesExecutive =
        jdbc.queryForObject("SELECT id FROM roles WHERE code = 'SALES_EXECUTIVE'", Long.class);
    ResponseEntity<String> created =
        admin.post(
            "/api/v1/users",
            "{\"username\":\"%s\",\"firstName\":\"New\",\"lastName\":\"Member\",\"roleIds\":[%d]}"
                .formatted(username, salesExecutive));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);
    return mapper.readTree(created.getBody()).get("id").asLong();
  }

  private JsonNode detail(HttpSession admin, long id) throws Exception {
    return mapper.readTree(admin.getRaw("/api/v1/users/" + id).getBody());
  }

  private String membership(long id) {
    return jdbc.queryForObject(
        "SELECT status FROM dealership_memberships WHERE user_id = ? AND status <> 'ENDED'",
        String.class,
        id);
  }

  private String temporaryPassword(HttpSession admin, long id) throws Exception {
    ResponseEntity<String> issued =
        admin.post("/api/v1/auth/users/" + id + "/temporary-password", "{\"reason\":\"test\"}");
    assertThat(issued.getStatusCode().value()).as(issued.getBody()).isEqualTo(200);
    return mapper.readTree(issued.getBody()).get("temporaryPassword").asText();
  }

  private ResponseEntity<String> signIn(String username, String password) {
    return asAnonymous().post("/api/v1/auth/login", new AuthPayload(username, password, null));
  }
}
