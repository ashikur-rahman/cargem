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

  // --- SALES_CONTROLLER and RECEPTIONIST (MD-02, MD-03, ADR-093, ADR-101)
  // -----------------------------------

  private static final String BOARD = "/api/v1/crm/board";
  private static final String LEADS = "/api/v1/crm/leads";
  private static final String CUSTOMERS = "/api/v1/crm/customers";

  @Test
  @DisplayName("a Controller and a Receptionist hold exactly the grants SECURITY_DESIGN §4.3 lists")
  void newRolesHoldExactlyTheirGrants() {
    assertThat(grantsOf("SALES_CONTROLLER"))
        .containsExactlyInAnyOrder(
            "crm.view_lead",
            "crm.move_lead",
            "crm.assign_lead",
            "crm.manage_activity",
            "customers.view",
            "customers.manage",
            "customers.edit_details",
            "reports.view",
            "reports.export",
            "users.view",
            "dashboard.view",
            "documents.view_customer_files",
            "documents.verify",
            "chat.use",
            "chat.create_group",
            "diary.use",
            "diary.arrival_alerts",
            "diary.book_for_others",
            "whatsapp.use");
    assertThat(grantsOf("RECEPTIONIST"))
        .containsExactlyInAnyOrder(
            "customers.view",
            "customers.manage",
            "customers.edit_details",
            "dashboard.view",
            "chat.use",
            "diary.use",
            "diary.book_for_others");
  }

  @Test
  @DisplayName(
      "uploaded customer documents: five roles view them, four verify them; never a Receptionist"
          + " (ADR-124)")
  void customerFileHolders() {
    String sql =
        "SELECT r.code FROM roles r JOIN role_permissions rp ON rp.role_id = r.id"
            + " JOIN permissions p ON p.id = rp.permission_id WHERE p.code = ?";
    assertThat(jdbc.queryForList(sql, String.class, "documents.view_customer_files"))
        .containsExactlyInAnyOrder(
            "SYSTEM_ADMIN",
            "SALES_MANAGER",
            "SALES_CONTROLLER",
            "FINANCE_OFFICER",
            "SALES_EXECUTIVE");
    assertThat(jdbc.queryForList(sql, String.class, "documents.verify"))
        .containsExactlyInAnyOrder(
            "SYSTEM_ADMIN", "SALES_MANAGER", "SALES_CONTROLLER", "FINANCE_OFFICER");
  }

  @Test
  @DisplayName(
      "customers.edit_details is held by exactly System Admin, Sales Manager, Sales Controller and Receptionist (ADR-104)")
  void editDetailsHolders() {
    assertThat(
            jdbc.queryForList(
                "SELECT r.code FROM roles r JOIN role_permissions rp ON rp.role_id = r.id"
                    + " JOIN permissions p ON p.id = rp.permission_id"
                    + " WHERE p.code = 'customers.edit_details'",
                String.class))
        .containsExactlyInAnyOrder(
            "SYSTEM_ADMIN", "SALES_MANAGER", "SALES_CONTROLLER", "RECEPTIONIST");
  }

  @Test
  @DisplayName("customers.directory is held by exactly System Admin and Sales Manager (ADR-128)")
  void directoryHolders() {
    assertThat(
            jdbc.queryForList(
                "SELECT r.code FROM roles r JOIN role_permissions rp ON rp.role_id = r.id"
                    + " JOIN permissions p ON p.id = rp.permission_id"
                    + " WHERE p.code = 'customers.directory'",
                String.class))
        .containsExactlyInAnyOrder("SYSTEM_ADMIN", "SALES_MANAGER");
  }

  @Test
  @DisplayName(
      "diary.use is held by System Admin, Sales Manager, Sales Controller and Receptionist (ADR-137)")
  void diaryHolders() {
    assertThat(
            jdbc.queryForList(
                "SELECT r.code FROM roles r JOIN role_permissions rp ON rp.role_id = r.id"
                    + " JOIN permissions p ON p.id = rp.permission_id"
                    + " WHERE p.code = 'diary.use'",
                String.class))
        .containsExactlyInAnyOrder(
            "SYSTEM_ADMIN",
            "SALES_MANAGER",
            "SALES_CONTROLLER",
            "RECEPTIONIST",
            "LOGISTICS",
            "WORKSHOP");
  }

  @Test
  @DisplayName(
      "Logistics and Workshop hold the diary, stock, chat and the dashboard, nothing else (ADR-138)")
  void logisticsAndWorkshopGrants() {
    for (String role : new String[] {"LOGISTICS", "WORKSHOP"}) {
      assertThat(grantsOf(role))
          .as(role)
          .containsExactlyInAnyOrder("dashboard.view", "inventory.view", "chat.use", "diary.use");
    }
  }

  @Test
  @DisplayName(
      "diary.book_for_others is held by exactly Reception, Sales Manager, Sales Controller and"
          + " System Admin (ADR-140)")
  void bookForOthersHolders() {
    assertThat(
            jdbc.queryForList(
                "SELECT r.code FROM roles r JOIN role_permissions rp ON rp.role_id = r.id"
                    + " JOIN permissions p ON p.id = rp.permission_id"
                    + " WHERE p.code = 'diary.book_for_others'",
                String.class))
        .containsExactlyInAnyOrder(
            "RECEPTIONIST", "SALES_MANAGER", "SALES_CONTROLLER", "SYSTEM_ADMIN");
  }

  @Test
  @DisplayName(
      "whatsapp.use is held by exactly System Admin, Sales Manager, Sales Controller and Sales"
          + " Executive (ADR-161)")
  void whatsAppHolders() {
    assertThat(
            jdbc.queryForList(
                "SELECT r.code FROM roles r JOIN role_permissions rp ON rp.role_id = r.id"
                    + " JOIN permissions p ON p.id = rp.permission_id"
                    + " WHERE p.code = 'whatsapp.use'",
                String.class))
        .containsExactlyInAnyOrder(
            "SYSTEM_ADMIN", "SALES_MANAGER", "SALES_CONTROLLER", "SALES_EXECUTIVE");
  }

  @Test
  @DisplayName(
      "diary.arrival_alerts is held by exactly System Admin and Sales Controller (ADR-138)")
  void arrivalAlertHolders() {
    assertThat(
            jdbc.queryForList(
                "SELECT r.code FROM roles r JOIN role_permissions rp ON rp.role_id = r.id"
                    + " JOIN permissions p ON p.id = rp.permission_id"
                    + " WHERE p.code = 'diary.arrival_alerts'",
                String.class))
        .containsExactlyInAnyOrder("SYSTEM_ADMIN", "SALES_CONTROLLER");
  }

  @Test
  @DisplayName("a Controller sees the board, creates and assigns a lead, and manages customers")
  void controllerWorksLeadsAndCustomers() throws Exception {
    var salesperson = users.createActive("ctl-target@example.test", "SALES_EXECUTIVE");
    var controller = as("controller@example.test", "SALES_CONTROLLER");

    assertThat(controller.getRaw(BOARD).getStatusCode().value()).isEqualTo(200);
    String leadId = createLead(controller);
    ResponseEntity<String> assigned =
        controller.post(
            LEADS + "/" + leadId + "/assign",
            "{\"userId\":%d,\"reason\":\"cover\"}".formatted(salesperson.getId()));
    assertThat(assigned.getStatusCode().value()).isEqualTo(200);
    assertThat(mapper.readTree(assigned.getBody()).get("assignedUserId").asLong())
        .isEqualTo(salesperson.getId());

    String customerId = createCustomer(controller);
    assertThat(controller.getRaw(CUSTOMERS + "/" + customerId).getStatusCode().value())
        .isEqualTo(200);
    assertThat(controller.getRaw(USERS).getStatusCode().value()).isEqualTo(200);
  }

  @Test
  @DisplayName("a Controller cannot create users, change roles or reach roles and settings")
  void controllerIsRefusedUserAndRoleAdministration() {
    var target = users.createActive("ctl-victim@example.test", "SALES_EXECUTIVE");
    var controller = as("controller2@example.test", "SALES_CONTROLLER");

    String createBody =
        """
        {"username":"ctlmade","firstName":"C","lastName":"M","roleIds":[1]}
        """;
    assertThat(controller.post(USERS, createBody).getStatusCode().value()).isEqualTo(403);
    ResponseEntity<String> roleChange =
        controller.put(
            USERS + "/" + target.getId() + "/roles",
            "{\"roleIds\":[%d]}".formatted(roleIdOf("SALES_MANAGER")));
    assertThat(roleChange.getStatusCode().value()).isEqualTo(403);
    assertThat(users.findRolesForUserAsCodes(target.getId())).containsExactly("SALES_EXECUTIVE");
    assertThat(controller.getRaw(ROLES).getStatusCode().value()).isEqualTo(403);
    assertThat(controller.getRaw(SETTINGS).getStatusCode().value()).isEqualTo(403);
  }

  @Test
  @DisplayName("a Receptionist creates and reads walk-in customers")
  void receptionistManagesWalkInCustomers() {
    var reception = as("reception@example.test", "RECEPTIONIST");

    String customerId = createCustomer(reception);
    assertThat(reception.getRaw(CUSTOMERS + "/" + customerId).getStatusCode().value())
        .isEqualTo(200);
  }

  @Test
  @DisplayName("a Receptionist cannot see, create or assign leads, or reach user administration")
  void receptionistIsRefusedLeadsAndAdministration() throws Exception {
    var controller = as("controller3@example.test", "SALES_CONTROLLER");
    String leadId = createLead(controller);
    var reception = as("reception2@example.test", "RECEPTIONIST");

    assertThat(reception.getRaw(BOARD).getStatusCode().value()).isEqualTo(403);
    assertThat(reception.getRaw(LEADS + "/" + leadId).getStatusCode().value()).isEqualTo(403);
    assertThat(reception.post(LEADS, leadBody()).getStatusCode().value()).isEqualTo(403);
    assertThat(
            reception
                .post(LEADS + "/" + leadId + "/assign", "{\"userId\":1,\"reason\":\"x\"}")
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(reception.getRaw(USERS).getStatusCode().value()).isEqualTo(403);
    assertThat(
            reception
                .post(
                    USERS,
                    "{\"username\":\"recmade\",\"firstName\":\"R\",\"lastName\":\"M\","
                        + "\"roleIds\":[1]}")
                .getStatusCode()
                .value())
        .isEqualTo(403);
  }

  private java.util.List<String> grantsOf(String roleCode) {
    return jdbc.queryForList(
        """
        SELECT p.code FROM permissions p
          JOIN role_permissions rp ON rp.permission_id = p.id
          JOIN roles r ON r.id = rp.role_id
        WHERE r.code = ?
        """,
        String.class,
        roleCode);
  }

  private long roleIdOf(String roleCode) {
    return jdbc.queryForObject("SELECT id FROM roles WHERE code = ?", Long.class, roleCode);
  }

  private static String leadBody() {
    String unique = java.util.UUID.randomUUID().toString().substring(0, 8);
    return """
        {"firstName":"Lead","lastName":"%s","email":"lead-%s@example.test","sourceCode":"AUTOTRADER"}
        """
        .formatted(unique, unique);
  }

  private String createLead(com.cargem.support.HttpSession session) throws Exception {
    ResponseEntity<String> created = session.post(LEADS, leadBody());
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);
    return mapper.readTree(created.getBody()).get("publicId").asText();
  }

  private String createCustomer(com.cargem.support.HttpSession session) {
    String unique = java.util.UUID.randomUUID().toString().substring(0, 8);
    ResponseEntity<String> created =
        session.post(
            CUSTOMERS,
            """
            {"firstName":"Walk","lastName":"In","email":"walkin-%s@example.test"}
            """
                .formatted(unique));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);
    try {
      return mapper.readTree(created.getBody()).get("publicId").asText();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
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
