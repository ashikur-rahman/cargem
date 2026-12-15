package com.cargem.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.ReferenceIds;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

/**
 * Staff, roles and sign-in are per dealership (V22, design §4): an administrator manages only their
 * own dealership's staff, a role is held in one dealership, and a membership admits a user.
 */
@Tag("security")
class IdentityDealershipIsolationTest extends IntegrationTestBase {

  private static final String USERS = "/api/v1/users";
  private static final String AUTH = "/api/v1/auth";

  @Autowired private SecondDealership dealerships;
  @Autowired private ReferenceIds ids;

  private SecondDealership.Ids other;
  private long cargemStaff;
  private long otherStaff;

  @BeforeEach
  void twoDealerships() {
    dealerships.removeAllButCargem();
    other = dealerships.create();
    cargemStaff = users.createActive("cargem.staff@example.test", "SALES_CONTROLLER").getId();
    otherStaff =
        users.createActiveIn(other.id(), "other.staff@example.test", "SALES_CONTROLLER").getId();
  }

  @AfterEach
  void removeSecondDealership() {
    dealerships.removeAllButCargem();
  }

  @Test
  @DisplayName("an administrator lists and reaches only their own dealership's staff")
  void userAdministrationIsPerDealership() throws Exception {
    HttpSession otherAdmin = signInOther("other.admin@example.test", "SYSTEM_ADMIN");

    JsonNode list = mapper.readTree(otherAdmin.getRaw(USERS + "?size=100").getBody());
    assertThat(list.findValuesAsText("username"))
        .contains("other.staff", "other.admin")
        .doesNotContain("cargem.staff");

    long version = ids.versionOf("cargem.staff@example.test");
    String target = USERS + "/" + cargemStaff;
    assertThat(otherAdmin.getRaw(target).getStatusCode().value()).isEqualTo(404);
    assertThat(
            otherAdmin
                .patch(target, "{\"firstName\":\"Changed\",\"version\":" + version + "}")
                .getStatusCode()
                .value())
        .isEqualTo(404);
    assertThat(
            otherAdmin
                .post(
                    target + "/status",
                    "{\"status\":\"SUSPENDED\",\"reason\":\"Test\",\"version\":" + version + "}")
                .getStatusCode()
                .value())
        .isEqualTo(404);
    assertThat(
            otherAdmin
                .put(target + "/roles", "{\"roleIds\":[" + ids.roleId("SYSTEM_ADMIN") + "]}")
                .getStatusCode()
                .value())
        .isEqualTo(404);

    // Untouched: same name, same status, same roles, in Cargem only.
    assertThat(
            jdbc.queryForObject(
                "SELECT first_name || '/' || status FROM users WHERE id = ?",
                String.class,
                cargemStaff))
        .isEqualTo("Test/ACTIVE");
    assertThat(users.findRolesForUserAsCodes(cargemStaff)).containsExactly("SALES_CONTROLLER");

    // The same administrator does reach their own staff.
    assertThat(otherAdmin.getRaw(USERS + "/" + otherStaff).getStatusCode().value()).isEqualTo(200);
  }

  @Test
  @DisplayName("recovery actions cannot be aimed at another dealership's staff")
  void recoveryIsPerDealership() {
    HttpSession otherAdmin = signInOther("other.admin@example.test", "SYSTEM_ADMIN");
    String target = AUTH + "/users/" + cargemStaff;
    for (String action :
        new String[] {"/temporary-password", "/totp-reset", "/invitation", "/password-reset"}) {
      assertThat(otherAdmin.post(target + action, "{}").getStatusCode().value())
          .as(action)
          .isEqualTo(404);
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT must_change_password OR totp_secret IS NULL FROM users WHERE id = ?",
                Boolean.class,
                cargemStaff))
        .isFalse();

    // The same action on the administrator's own staff is carried out.
    assertThat(
            otherAdmin
                .post(AUTH + "/users/" + otherStaff + "/temporary-password", "{}")
                .getStatusCode()
                .value())
        .isEqualTo(200);
  }

  @Test
  @DisplayName("a user created by an administrator joins the administrator's dealership")
  void newUserJoinsTheAdministratorsDealership() throws Exception {
    HttpSession otherAdmin = signInOther("other.admin@example.test", "SYSTEM_ADMIN");
    ResponseEntity<String> created =
        otherAdmin.post(
            USERS,
            """
            {"username":"new.starter","firstName":"New","lastName":"Starter","roleIds":[%d]}
            """
                .formatted(ids.roleId("SALES_CONTROLLER")));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);

    assertThat(
            jdbc.queryForObject(
                """
                SELECT d.code || '/' || m.status || '/' || m.site_scope
                FROM dealership_memberships m JOIN dealerships d ON d.id = m.dealership_id
                  JOIN users u ON u.id = m.user_id
                WHERE u.username = 'new.starter'
                """,
                String.class))
        // PENDING until an administrator of OTHER activates it (MD-11).
        .isEqualTo("OTHER/PENDING/LISTED");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM user_roles ur JOIN users u ON u.id = ur.user_id"
                    + " WHERE u.username = 'new.starter' AND ur.dealership_id = ?",
                Integer.class,
                other.id()))
        .isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'USER_CREATED'"
                    + " AND dealership_id IS DISTINCT FROM ?"
                    + " AND changes::text NOT LIKE '%\"test\"%'",
                Integer.class, other.id()))
        .isZero();
  }

  @Test
  @DisplayName("a role's holder count is the administrator's own dealership's")
  void roleCountsArePerDealership() throws Exception {
    users.createActive("cargem.admin.one@example.test", "SYSTEM_ADMIN");
    users.createActive("cargem.admin.two@example.test", "SYSTEM_ADMIN");
    HttpSession otherAdmin = signInOther("other.admin@example.test", "SYSTEM_ADMIN");

    JsonNode role =
        mapper.readTree(otherAdmin.getRaw("/api/v1/roles/" + ids.roleId("SYSTEM_ADMIN")).getBody());
    assertThat(role.get("userCount").asInt()).isEqualTo(1);
  }

  @Test
  @DisplayName("sign-in needs an active membership of an active dealership")
  void signInNeedsAnAdmittingMembership() {
    // Suspended membership, active account.
    users.createActiveIn(other.id(), "suspended.member@example.test", "SALES_CONTROLLER");
    jdbc.update(
        "UPDATE dealership_memberships SET status = 'SUSPENDED' WHERE user_id = ?",
        ids.userId("suspended.member@example.test"));
    assertRefused("suspended.member@example.test");

    // Ended membership, nothing live.
    users.createActiveIn(other.id(), "ended.member@example.test", "SALES_CONTROLLER");
    jdbc.update(
        "UPDATE dealership_memberships SET status = 'ENDED', ended_at = now(), end_reason = 'left'"
            + " WHERE user_id = ?",
        ids.userId("ended.member@example.test"));
    assertRefused("ended.member@example.test");

    // Active membership of a dealership that is no longer active.
    jdbc.update("UPDATE dealerships SET active = false WHERE id = ?", other.id());
    assertRefused("other.staff@example.test");

    // The reason is in the audit trail only; the response is the ordinary one (D-015 fixed).
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'AUTH_LOGIN_FAILED'"
                    + " AND reason = 'NO_ACTIVE_MEMBERSHIP'",
                Integer.class))
        .isEqualTo(3);
  }

  @Test
  @DisplayName("roles held in a dealership the user has left grant nothing")
  void rolesOfAnEndedMembershipAreInert() throws Exception {
    long mover = users.createActiveIn(other.id(), "mover@example.test", "SYSTEM_ADMIN").getId();
    jdbc.update(
        "UPDATE dealership_memberships SET status = 'ENDED', ended_at = now(), end_reason = 'moved'"
            + " WHERE user_id = ?",
        mover);
    long cargem = dealerships.cargemId();
    jdbc.update(
        "INSERT INTO dealership_memberships (user_id, dealership_id, status, site_scope)"
            + " VALUES (?, ?, 'ACTIVE', 'ALL')",
        mover,
        cargem);
    jdbc.update(
        "INSERT INTO user_roles (user_id, dealership_id, role_id) VALUES (?, ?, ?)",
        mover,
        cargem,
        ids.roleId("SALES_CONTROLLER"));

    HttpSession session = asAnonymous();
    session.login("mover@example.test", TestUserFactory.PASSWORD);
    JsonNode me = mapper.readTree(session.getRaw(AUTH + "/me").getBody());
    assertThat(me.findValuesAsText("roles").toString()).doesNotContain("SYSTEM_ADMIN");
    assertThat(me.toString()).doesNotContain("users.manage");
    // SALES_CONTROLLER may view staff but not manage them; SYSTEM_ADMIN, held in the old
    // dealership, is
    // gone.
    assertThat(
            session
                .put(
                    USERS + "/" + cargemStaff + "/roles",
                    "{\"roleIds\":[" + ids.roleId("SALES_CONTROLLER") + "]}")
                .getStatusCode()
                .value())
        .isEqualTo(403);
  }

  @Test
  @DisplayName("suspending and reactivating an account suspends and reactivates its membership")
  void membershipFollowsTheAccount() throws Exception {
    HttpSession admin = as("cargem.admin@example.test", "SYSTEM_ADMIN");
    HttpSession staff = asAnonymous();
    staff.login("cargem.staff@example.test", TestUserFactory.PASSWORD);

    long version = ids.versionOf("cargem.staff@example.test");
    ResponseEntity<String> suspended =
        admin.post(
            USERS + "/" + cargemStaff + "/status",
            "{\"status\":\"SUSPENDED\",\"reason\":\"Test\",\"version\":" + version + "}");
    assertThat(suspended.getStatusCode().value()).as(suspended.getBody()).isEqualTo(200);
    assertThat(membershipOf(cargemStaff)).isEqualTo("SUSPENDED");
    assertThat(staff.getRaw(AUTH + "/me").getStatusCode().value()).isEqualTo(401);

    version = ids.versionOf("cargem.staff@example.test");
    ResponseEntity<String> reactivated =
        admin.post(
            USERS + "/" + cargemStaff + "/status",
            "{\"status\":\"ACTIVE\",\"reason\":\"Test\",\"version\":" + version + "}");
    assertThat(reactivated.getStatusCode().value()).as(reactivated.getBody()).isEqualTo(200);
    assertThat(membershipOf(cargemStaff)).isEqualTo("ACTIVE");
    asAnonymous().login("cargem.staff@example.test", TestUserFactory.PASSWORD);
  }

  // ---- helpers ------------------------------------------------------------------------------

  private HttpSession signInOther(String email, String role) {
    users.createActiveIn(other.id(), email, role);
    HttpSession session = asAnonymous();
    session.login(email, TestUserFactory.PASSWORD);
    return session;
  }

  private void assertRefused(String email) {
    HttpSession session = asAnonymous();
    ResponseEntity<String> response =
        session.post(
            AUTH + "/login",
            new HttpSession.AuthPayload(
                email, TestUserFactory.PASSWORD, TestUserFactory.nextTotpCode(email)));
    assertThat(response.getStatusCode().value()).as(email).isEqualTo(401);
    assertThat(session.problem(response).code()).as(email).isEqualTo("INVALID_CREDENTIALS");
  }

  private String membershipOf(long userId) {
    return jdbc.queryForObject(
        "SELECT status FROM dealership_memberships WHERE user_id = ? AND status <> 'ENDED'",
        String.class,
        userId);
  }
}
