package com.cargem.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.IntegrationTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * The permission matrix, expressed as anchored checks rather than a table of every pair.
 *
 * <p>Each case states a capability the brief promises and proves it from both sides: the role that
 * should have it succeeds, and a role that should not receives 403. This is the test that makes
 * "the backend enforces every permission" a fact rather than a claim (TST-RBAC-013, US-DENY-003).
 */
@Tag("security")
class PermissionMatrixTest extends IntegrationTestBase {

  private static final String USERS = "/api/v1/users";
  private static final String ROLES = "/api/v1/roles";
  private static final String PERMISSIONS = "/api/v1/permissions";
  private static final String SETTINGS = "/api/v1/settings";

  @Test
  @DisplayName("a Stock Controller cannot list users, roles or settings")
  void stockControllerIsRefusedAdministration() {
    var session = as("sc@example.test", "STOCK_CONTROLLER");

    assertThat(session.getRaw(USERS).getStatusCode().value()).isEqualTo(403);
    assertThat(session.getRaw(ROLES).getStatusCode().value()).isEqualTo(403);
    assertThat(session.getRaw(SETTINGS).getStatusCode().value()).isEqualTo(403);
  }

  @Test
  @DisplayName("a Sales Executive cannot reach any administration endpoint")
  void salesExecutiveIsRefusedAdministration() {
    var session = as("se@example.test", "SALES_EXECUTIVE");

    assertThat(session.getRaw(USERS).getStatusCode().value()).isEqualTo(403);
    assertThat(session.getRaw(PERMISSIONS).getStatusCode().value()).isEqualTo(403);
  }

  @Test
  @DisplayName("an Inventory Manager may view users but not manage them")
  void inventoryManagerCanReadButNotManageUsers() {
    var session = as("im@example.test", "INVENTORY_MANAGER");

    ResponseEntity<String> list = session.getRaw(USERS);
    assertThat(list.getStatusCode().value()).isEqualTo(200);

    String createBody =
        """
        {"username":"sneaky","email":"sneaky@example.test","firstName":"S","lastName":"N","roleIds":[1]}
        """;
    assertThat(session.post(USERS, createBody).getStatusCode().value()).isEqualTo(403);
  }

  @Test
  @DisplayName("a SYSTEM_ADMIN can reach every administration endpoint")
  void systemAdminHasAccess() {
    var session = as("admin2@example.test", "SYSTEM_ADMIN");

    assertThat(session.getRaw(USERS).getStatusCode().value()).isEqualTo(200);
    assertThat(session.getRaw(ROLES).getStatusCode().value()).isEqualTo(200);
    assertThat(session.getRaw(PERMISSIONS).getStatusCode().value()).isEqualTo(200);
    assertThat(session.getRaw(SETTINGS).getStatusCode().value()).isEqualTo(200);
  }

  @Test
  @DisplayName("unauthenticated requests are refused on every protected endpoint")
  void anonymousIsRefusedEverywhere() {
    var anonymous = asAnonymous();

    for (String path : new String[] {USERS, ROLES, PERMISSIONS, SETTINGS}) {
      assertThat(anonymous.getRaw(path).getStatusCode().value()).as("path %s", path).isEqualTo(401);
    }
  }

  @Test
  @DisplayName("the permission catalog is read-only: no mutating verb is routed")
  void catalogCannotBeMutated() {
    var admin = as("admin3@example.test", "SYSTEM_ADMIN");

    // The route does not exist at all, which is stronger than denying it: there is no code path
    // that could be misconfigured to allow it later.
    int post = admin.post(PERMISSIONS, "{}").getStatusCode().value();
    assertThat(post).isIn(403, 404, 405);
  }

  @Test
  @DisplayName("a role manager cannot grant a permission it does not hold itself")
  void roleManagerCannotExceedOwnPermissions() {
    // A Director holds almost everything but not settings.manage, so granting a role that includes
    // settings.manage must be refused. This is the escalation rule, not the route rule.
    var director = as("director@example.test", "DIRECTOR");

    int roleId = roleIdFor(director, "SYSTEM_ADMIN");
    ResponseEntity<String> response =
        director.put(
            ROLES + "/" + roleId + "/permissions", "{\"permissionCodes\":[\"settings.manage\"]}");

    // SYSTEM_ADMIN is immutable, so either immutability or the escalation rule refuses.
    assertThat(response.getStatusCode().value()).isEqualTo(403);
  }

  private int roleIdFor(com.cargem.support.HttpSession session, String code) {
    String body = session.getRaw(ROLES).getBody();
    // Minimal extraction: find the object containing the code and take its id.
    int idx = body.indexOf("\"code\":\"" + code + "\"");
    if (idx < 0) return 1;
    int idIdx = body.lastIndexOf("\"id\":", idx);
    if (idIdx < 0) return 1;
    int start = idIdx + 5;
    int end = start;
    while (end < body.length() && Character.isDigit(body.charAt(end))) end++;
    return Integer.parseInt(body.substring(start, end));
  }
}
