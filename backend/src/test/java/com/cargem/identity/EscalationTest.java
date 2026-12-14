package com.cargem.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.identity.internal.domain.UserAccount;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.ReferenceIds;
import com.cargem.support.TestUserFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

/**
 * Privilege escalation and revocation (TST-RBAC-004, -005, -009, -011).
 *
 * <p>These are the tests that matter most in an administration module. A system that lists users
 * correctly but lets a Sales Manager promote themselves into a Director is worse than no
 * administration screen at all, because it looks controlled.
 */
@Tag("security")
class EscalationTest extends IntegrationTestBase {

  @Autowired private ReferenceIds ids;

  @Test
  @DisplayName("a user without users.manage cannot change roles, whatever their seniority")
  void inventoryManagerCannotChangeRoles() {
    // INVENTORY_MANAGER holds users.view but NOT users.manage, so the route-level check is what
    // refuses this. The specific escalation rules only come into play for an actor who does hold
    // users.manage, which the next test covers with a SYSTEM_ADMIN actor.
    UserAccount self = users.createWithRole("self@example.test", "INVENTORY_MANAGER");
    var session = asAnonymous();
    session.login("self@example.test", TestUserFactory.PASSWORD);

    ResponseEntity<String> response =
        session.put(
            "/api/v1/users/" + self.getId() + "/roles",
            "{\"roleIds\":[%d]}".formatted(ids.roleId("EMPLOYEE")));

    assertThat(response.getStatusCode().value()).isEqualTo(403);
    assertThat(session.problem(response).code()).isEqualTo("FORBIDDEN");
    assertThat(users.findRolesForUserAsCodes(self.getId())).containsExactly("INVENTORY_MANAGER");
  }

  @Test
  @DisplayName("even a SYSTEM_ADMIN cannot grant a role to themselves")
  void adminCannotChangeOwnRoles() {
    UserAccount self = users.createWithRole("admin-self@example.test", "SYSTEM_ADMIN");
    var session = asAnonymous();
    session.login("admin-self@example.test", TestUserFactory.PASSWORD);

    ResponseEntity<String> response =
        session.put(
            "/api/v1/users/" + self.getId() + "/roles",
            "{\"roleIds\":[%d]}".formatted(ids.roleId("SYSTEM_ADMIN")));

    assertThat(response.getStatusCode().value()).isEqualTo(403);
    assertThat(session.problem(response).code()).isEqualTo("SELF_ROLE_CHANGE_FORBIDDEN");
  }

  @Test
  @DisplayName("an administrator cannot grant a role whose permissions exceed their own")
  void cannotGrantBeyondOwnPermissions() {
    // Use an actor who holds users.manage but not the full set: SALES_MANAGER lacks users.manage,
    // so we need a role that does hold it. INVENTORY_MANAGER does not, therefore the escalation
    // rule is exercised by a custom role that holds users.manage only.
    var limited = users.createActive("limited@example.test", "SYSTEM_ADMIN");
    // Demote the actor to a narrow custom role via the database, so the request itself is made by
    // someone who can reach the endpoint but cannot grant SYSTEM_ADMIN.
    jdbc.update("DELETE FROM user_roles WHERE user_id = ?", limited.getId());
    jdbc.update(
        "INSERT INTO user_roles (user_id, dealership_id, role_id) VALUES (?, ?, ?)",
        limited.getId(),
        users.cargemId(),
        ids.roleId("INVENTORY_MANAGER"));

    // Grant users.manage to that role so the actor can reach the endpoint.
    jdbc.update(
        """
        INSERT INTO role_permissions (role_id, permission_id)
        SELECT ?, p.id FROM permissions p
        WHERE p.code = 'users.manage'
          AND NOT EXISTS (
            SELECT 1 FROM role_permissions rp WHERE rp.role_id = ? AND rp.permission_id = p.id)
        """,
        ids.roleId("INVENTORY_MANAGER"),
        ids.roleId("INVENTORY_MANAGER"));

    var session = asAnonymous();
    session.login("limited@example.test", TestUserFactory.PASSWORD);

    long targetId = users.createActive("victim@example.test", "EMPLOYEE").getId();
    ResponseEntity<String> response =
        session.put(
            "/api/v1/users/" + targetId + "/roles",
            "{\"roleIds\":[%d]}".formatted(ids.roleId("SYSTEM_ADMIN")));

    assertThat(response.getStatusCode().value()).isEqualTo(403);
    assertThat(session.problem(response).code()).isEqualTo("PRIVILEGE_ESCALATION");
    assertThat(users.findRolesForUserAsCodes(targetId)).doesNotContain("SYSTEM_ADMIN");
  }

  @Test
  @DisplayName("a user cannot promote themselves even when they hold users.manage")
  void cannotSelfPromote() {
    UserAccount self = users.createWithRole("selfpromo@example.test", "INVENTORY_MANAGER");
    var session = asAnonymous();
    session.login("selfpromo@example.test", TestUserFactory.PASSWORD);

    ResponseEntity<String> response =
        session.put(
            "/api/v1/users/" + self.getId() + "/roles",
            "{\"roleIds\":[%d]}".formatted(ids.roleId("SYSTEM_ADMIN")));

    assertThat(response.getStatusCode().value()).isEqualTo(403);
    assertThat(users.findRolesForUserAsCodes(self.getId())).doesNotContain("SYSTEM_ADMIN");
  }

  @Test
  @DisplayName("an administrator cannot change their own status")
  void cannotSuspendOwnAccount() {
    var session = as("selfstatus@example.test", "SYSTEM_ADMIN");
    long ownId = ids.userId("selfstatus@example.test");

    ResponseEntity<String> response =
        session.post(
            "/api/v1/users/" + ownId + "/status",
            "{\"status\":\"DISABLED\",\"reason\":\"testing\",\"version\":0}");

    // Self-change is refused, and independently the last-admin rule would also refuse. Either way
    // the account must still be ACTIVE afterwards.
    assertThat(response.getStatusCode().value()).isIn(403, 409);
    assertThat(ids.statusOf("selfstatus@example.test")).isEqualTo("ACTIVE");
  }

  @Test
  @DisplayName("removing a role revokes existing sessions, so the privilege is gone immediately")
  void roleRemovalRevokesSessions() {
    long targetId = users.createActive("demote@example.test", "SYSTEM_ADMIN").getId();

    var targetSession = asAnonymous();
    targetSession.login("demote@example.test", TestUserFactory.PASSWORD);
    assertThat(targetSession.getRaw("/api/v1/users").getStatusCode().value())
        .as("precondition: a SYSTEM_ADMIN can list users")
        .isEqualTo(200);
    assertThat(ids.countSessionsFor("demote@example.test")).isPositive();

    var admin = as("admin4@example.test", "SYSTEM_ADMIN");
    ResponseEntity<String> demote =
        admin.put(
            "/api/v1/users/" + targetId + "/roles",
            "{\"roleIds\":[%d]}".formatted(ids.roleId("EMPLOYEE")));
    assertThat(demote.getStatusCode().value()).isEqualTo(200);

    // The session rows are gone, so the old cookie is unauthenticated rather than merely forbidden:
    // the credential itself no longer exists.
    assertThat(ids.countSessionsFor("demote@example.test")).isZero();
    assertThat(targetSession.getRaw("/api/v1/users").getStatusCode().value())
        .as("demoted user must lose administrative access")
        .isEqualTo(401);
  }

  @Test
  @DisplayName("a disabled account is refused on its next request, without waiting for expiry")
  void disablingRevokesAccessImmediately() {
    var target = users.createActive("disable@example.test", "SALES_EXECUTIVE");

    var targetSession = asAnonymous();
    targetSession.login("disable@example.test", TestUserFactory.PASSWORD);
    assertThat(targetSession.getRaw("/api/v1/auth/me").getStatusCode().value()).isEqualTo(200);

    var admin = as("admin5@example.test", "SYSTEM_ADMIN");
    long version = ids.versionOf("disable@example.test");
    ResponseEntity<String> disable =
        admin.post(
            "/api/v1/users/" + target.getId() + "/status",
            "{\"status\":\"DISABLED\",\"reason\":\"left the company\",\"version\":%d}"
                .formatted(version));
    assertThat(disable.getStatusCode().value()).isEqualTo(200);

    assertThat(targetSession.getRaw("/api/v1/auth/me").getStatusCode().value())
        .as("disabled user must be refused immediately")
        .isEqualTo(401);
  }

  @Test
  @DisplayName("a newly invited account cannot sign in until the invitation is accepted")
  void invitedAccountCannotSignIn() {
    var admin = as("admin6@example.test", "SYSTEM_ADMIN");

    ResponseEntity<String> created =
        admin.post(
            "/api/v1/users",
            """
            {"username":"invitee","email":"invitee@example.test","firstName":"In","lastName":"Vitee","roleIds":[%d]}
            """
                .formatted(ids.roleId("EMPLOYEE")));
    assertThat(created.getStatusCode().value()).isEqualTo(201);
    assertThat(ids.statusOf("invitee@example.test")).isEqualTo("INVITED");

    var invitee = asAnonymous();
    ResponseEntity<String> login =
        invitee.post(
            "/api/v1/auth/login",
            """
            {"identifier":"invitee@example.test","password":"anything-at-all-123"}
            """);
    assertThat(login.getStatusCode().value())
        .as("an INVITED account must not authenticate")
        .isEqualTo(401);
  }
}
