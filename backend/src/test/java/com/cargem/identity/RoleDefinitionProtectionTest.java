package com.cargem.identity;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.TestUserFactory;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Shared role definitions are protected for everyone (MD-12), with one audited exception: holders
 * of {@code platform.roles.manage} may edit or delete a role, never SYSTEM_ADMIN (MD-12 amendment).
 * Creating a role is refused for everyone.
 */
@Tag("security")
class RoleDefinitionProtectionTest extends IntegrationTestBase {

  private static final String ROLES = "/api/v1/roles";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Test
  @DisplayName("a dealership System Administrator cannot edit, delete or create a role")
  void dealershipAdministratorIsRefused() {
    HttpSession admin = as("role.admin" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    long role = customRole();

    assertThat(editStatus(admin, role)).isEqualTo(403);
    assertThat(admin.delete(ROLES + "/" + role).getStatusCode().value()).isEqualTo(403);
    assertThat(createStatus(admin)).isEqualTo(403);
    assertThat(permissionsOf(role)).containsExactly("customers.view");
  }

  @Test
  @DisplayName("platform.admin.manage alone does not allow role editing")
  void platformAdministratorAloneIsRefused() {
    String email = "platform.only" + RUN.incrementAndGet() + "@example.test";
    long user = users.createActive(email, "SYSTEM_ADMIN").getId();
    assign(user, "platform.admin.manage");
    HttpSession session = signIn(email);
    long role = customRole();

    assertThat(editStatus(session, role)).isEqualTo(403);
    assertThat(session.delete(ROLES + "/" + role).getStatusCode().value()).isEqualTo(403);
  }

  @Test
  @DisplayName("a platform.roles.manage holder edits and deletes a role, audited")
  void holderEditsAndDeletes() {
    String email = "roles.holder" + RUN.incrementAndGet() + "@example.test";
    long user = users.createActive(email, "SYSTEM_ADMIN").getId();
    assign(user, "platform.roles.manage");
    HttpSession session = signIn(email);
    long role = customRole();

    assertThat(editStatus(session, role)).isEqualTo(200);
    assertThat(permissionsOf(role)).containsExactlyInAnyOrder("customers.view", "users.view");
    assertThat(auditCount("ROLE_PERMISSIONS_CHANGED", role)).isEqualTo(1);

    assertThat(session.delete(ROLES + "/" + role).getStatusCode().value()).isEqualTo(204);
    assertThat(auditCount("ROLE_DELETED", role)).isEqualTo(1);
  }

  @Test
  @DisplayName("even a holder cannot edit SYSTEM_ADMIN or create a role")
  void holderCannotTouchSystemAdminOrCreate() {
    String email = "roles.limits" + RUN.incrementAndGet() + "@example.test";
    long user = users.createActive(email, "SYSTEM_ADMIN").getId();
    assign(user, "platform.roles.manage");
    HttpSession session = signIn(email);
    long systemAdmin =
        jdbc.queryForObject("SELECT id FROM roles WHERE code = 'SYSTEM_ADMIN'", Long.class);

    assertThat(editStatus(session, systemAdmin)).isEqualTo(403);
    assertThat(session.delete(ROLES + "/" + systemAdmin).getStatusCode().value()).isEqualTo(403);
    assertThat(createStatus(session)).isEqualTo(403);
  }

  @Test
  @DisplayName("a holder cannot put a permission they lack into a role; the attempt is kept")
  void refusedPermissionIsAudited() {
    String email = "roles.beyond" + RUN.incrementAndGet() + "@example.test";
    long user = users.createActive(email, "SALES_EXECUTIVE").getId(); // holds no users.view
    assign(user, "platform.roles.manage");
    HttpSession session = signIn(email);
    long role = customRole();

    assertThat(editStatus(session, role)).isEqualTo(403);

    assertThat(permissionsOf(role)).containsExactly("customers.view");
    // The refusal undid the attempt, but not the record of it (TST-AUD-004, ADR-169).
    assertThat(
            jdbc.queryForList(
                "SELECT outcome FROM audit_logs WHERE action = 'ACCESS_DENIED'"
                    + " AND actor_user_id = ?",
                String.class,
                user))
        .containsExactly("DENIED");
  }

  @Test
  @DisplayName("assigning roles to users still works with roles.manage alone")
  void roleAssignmentIsUnchanged() {
    HttpSession admin = as("assigner" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    long target =
        users.createActive("assignee" + RUN.get() + "@example.test", "SALES_EXECUTIVE").getId();
    long salesManager =
        jdbc.queryForObject("SELECT id FROM roles WHERE code = 'SALES_MANAGER'", Long.class);

    int status =
        admin
            .put("/api/v1/users/" + target + "/roles", "{\"roleIds\":[" + salesManager + "]}")
            .getStatusCode()
            .value();
    assertThat(status).isEqualTo(200);
  }

  // --- helpers ---------------------------------------------------------------------------------

  /** A non-system role holding one permission, created directly so no other test is affected. */
  private long customRole() {
    String code = "TEST_ROLE_" + RUN.incrementAndGet();
    long id =
        jdbc.queryForObject(
            "INSERT INTO roles (code, name, description, is_system) VALUES (?, ?, 'test', FALSE)"
                + " RETURNING id",
            Long.class,
            code,
            code);
    jdbc.update(
        "INSERT INTO role_permissions (role_id, permission_id)"
            + " SELECT ?, id FROM permissions WHERE code = 'customers.view'",
        id);
    return id;
  }

  private void assign(long user, String code) {
    jdbc.update(
        "INSERT INTO platform_permission_assignments (user_id, permission_code, reason)"
            + " VALUES (?, ?, 'test')",
        user,
        code);
  }

  private HttpSession signIn(String email) {
    HttpSession session = asAnonymous();
    session.login(email, TestUserFactory.PASSWORD);
    return session;
  }

  private int editStatus(HttpSession session, long role) {
    return session
        .put(
            ROLES + "/" + role + "/permissions",
            "{\"permissionCodes\":[\"customers.view\",\"users.view\"]}")
        .getStatusCode()
        .value();
  }

  private int createStatus(HttpSession session) {
    return session
        .post(
            ROLES,
            "{\"code\":\"NEW_ROLE_"
                + RUN.incrementAndGet()
                + "\",\"name\":\"New\","
                + "\"permissionCodes\":[\"customers.view\"]}")
        .getStatusCode()
        .value();
  }

  private java.util.List<String> permissionsOf(long role) {
    return jdbc.queryForList(
        "SELECT p.code FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id"
            + " WHERE rp.role_id = ? ORDER BY p.code",
        String.class,
        role);
  }

  private int auditCount(String action, long role) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_logs WHERE action = ? AND entity_type = 'ROLE' AND entity_id = ?",
        Integer.class,
        action,
        role);
  }
}
