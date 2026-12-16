package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Automatic lead assignment, weighted round-robin (ADR-103, EP-LBC-011…013). */
@Tag("integration")
class LeadRoutingTest extends IntegrationTestBase {

  private static final String ASSIGNMENT = "/api/v1/crm/assignment";
  private static final String LEADS = "/api/v1/crm/leads";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    jdbc.execute("TRUNCATE TABLE crm_assignment_settings, lead_routing_turns");
    // Only this test's salespeople may be chosen: retire every other account in the dealership.
    jdbc.update("UPDATE users SET status = 'SUSPENDED' WHERE status = 'ACTIVE'");
    run = RUN.incrementAndGet();
    manager = as("route.manager" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private long executive(String name) {
    return users.createActive("route." + name + run + "@example.test", "SALES_EXECUTIVE").getId();
  }

  /** A lead from the source, left unassigned (staff capture assigns the creator first). */
  private String unassignedLead(String source) throws Exception {
    JsonNode lead =
        mapper.readTree(
            manager
                .post(
                    LEADS,
                    Map.of(
                        "firstName",
                        "Route",
                        "lastName",
                        source + System.nanoTime(),
                        "sourceCode",
                        source))
                .getBody());
    String id = lead.get("publicId").asText();
    Map<String, Object> none = new HashMap<>();
    none.put("userId", null);
    manager.post(LEADS + "/" + id + "/assign", none);
    return id;
  }

  private Long holder(String publicId) {
    return jdbc.queryForObject(
        "SELECT assigned_user_id FROM leads WHERE public_id = ?::uuid", Long.class, publicId);
  }

  private JsonNode setMode(HttpSession who, String mode, int max) throws Exception {
    long version = mapper.readTree(who.getRaw(ASSIGNMENT).getBody()).get("version").asLong();
    var response =
        who.put(ASSIGNMENT, Map.of("mode", mode, "maxOpenLeads", max, "version", version));
    assertThat(response.getStatusCode().value()).isEqualTo(200);
    return mapper.readTree(response.getBody());
  }

  @Test
  @DisplayName("manual mode never assigns; switching to automatic assigns the waiting leads")
  void manualThenAutomatic() throws Exception {
    long a = executive("a");
    String lead = unassignedLead("WEBSITE");

    JsonNode status = mapper.readTree(manager.getRaw(ASSIGNMENT).getBody());
    assertThat(status.get("mode").asText()).isEqualTo("MANUAL");
    assertThat(status.get("waiting").asInt()).isEqualTo(1);
    assertThat(manager.post(ASSIGNMENT + "/run", Map.of()).getStatusCode().value()).isEqualTo(422);
    assertThat(holder(lead)).isNull();

    JsonNode after = setMode(manager, "AUTO", 15);

    assertThat(holder(lead)).isEqualTo(a);
    assertThat(after.get("waiting").asInt()).isZero();
    assertThat(after.get("lastRunAssigned").asInt()).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT assignment_type || ':' || reason FROM lead_assignments"
                    + " WHERE to_user_id = ? ORDER BY id DESC LIMIT 1",
                String.class,
                a))
        .isEqualTo("ROUND_ROBIN:Automatic, weight 3");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs a JOIN leads l ON l.id = a.entity_id"
                    + " WHERE a.action = 'LEAD_AUTO_ASSIGNED' AND a.entity_type = 'LEAD'"
                    + " AND l.public_id = ?::uuid AND a.dealership_id = l.dealership_id",
                Integer.class,
                lead))
        .isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'SETTING_CHANGED'"
                    + " AND entity_type = 'CRM_ASSIGNMENT' AND changes::text LIKE '%MANUAL -> AUTO%'",
                Integer.class))
        .isPositive();
  }

  @Test
  @DisplayName("higher weight is assigned first, and equal weights take turns")
  void weightOrderThenRoundRobin() throws Exception {
    long a = executive("a");
    long b = executive("b");
    String ebay = unassignedLead("EBAY"); // weight 2, oldest
    String web1 = unassignedLead("WEBSITE"); // weight 3
    String web2 = unassignedLead("WEBSITE");
    String autotrader = unassignedLead("AUTOTRADER"); // weight 5, newest

    setMode(manager, "AUTO", 15);

    // AUTOTRADER first (a, lowest id), then the two WEBSITE leads shared, then EBAY.
    assertThat(holder(autotrader)).isEqualTo(a);
    assertThat(List.of(holder(web1), holder(web2))).containsExactly(a, b);
    assertThat(holder(ebay)).isEqualTo(a);
    // Each weight has its own turn order: the next WEBSITE lead goes to whoever waited longest.
    String web3 = unassignedLead("WEBSITE");
    manager.post(ASSIGNMENT + "/run", Map.of());
    assertThat(holder(web3)).isEqualTo(a);
  }

  @Test
  @DisplayName(
      "a full salesperson is skipped and keeps their turn; when everyone is full leads wait")
  void limitAndWaiting() throws Exception {
    long a = executive("a");
    long b = executive("b");
    setMode(manager, "AUTO", 1);
    String first = unassignedLead("WEBSITE");
    manager.post(ASSIGNMENT + "/run", Map.of());
    assertThat(holder(first)).isEqualTo(a);

    String second = unassignedLead("WEBSITE");
    String third = unassignedLead("WEBSITE");
    JsonNode status = mapper.readTree(manager.post(ASSIGNMENT + "/run", Map.of()).getBody());

    assertThat(holder(second)).isEqualTo(b);
    assertThat(holder(third)).isNull();
    assertThat(status.get("waiting").asInt()).isEqualTo(1);
    assertThat(status.get("waitingReason").asText()).isEqualTo("ALL_FULL");
    assertThat(status.get("staff")).hasSize(2);

    // Raising the limit: a was skipped while full and now has the oldest turn.
    setMode(manager, "AUTO", 5);
    assertThat(holder(third)).isEqualTo(a);
  }

  @Test
  @DisplayName(
      "managers and controllers never receive automatic leads; with no salesperson leads wait")
  void onlySalespeople() throws Exception {
    users.createActive("route.ctrl" + run + "@example.test", "SALES_CONTROLLER");
    String lead = unassignedLead("WEBSITE");

    JsonNode status = setMode(manager, "AUTO", 15);

    assertThat(holder(lead)).isNull();
    assertThat(status.get("waitingReason").asText()).isEqualTo("NOBODY_ELIGIBLE");
    assertThat(status.get("staff")).isEmpty();
  }

  @Test
  @DisplayName("who may see, switch and run automatic assignment")
  void permissions() throws Exception {
    HttpSession exec = as("route.exec" + run + "@example.test", "SALES_EXECUTIVE");
    HttpSession controller = as("route.c" + run + "@example.test", "SALES_CONTROLLER");
    Map<String, Object> body = Map.of("mode", "AUTO", "maxOpenLeads", 15, "version", 0);

    assertThat(asAnonymous().getRaw(ASSIGNMENT).getStatusCode().value()).isIn(401, 403);
    assertThat(exec.getRaw(ASSIGNMENT).getStatusCode().value()).isEqualTo(403);
    assertThat(exec.post(ASSIGNMENT + "/run", Map.of()).getStatusCode().value()).isEqualTo(403);
    assertThat(controller.getRaw(ASSIGNMENT).getStatusCode().value()).isEqualTo(200);
    assertThat(
            mapper
                .readTree(controller.getRaw(ASSIGNMENT).getBody())
                .get("canConfigure")
                .asBoolean())
        .isFalse();
    assertThat(controller.put(ASSIGNMENT, body).getStatusCode().value()).isEqualTo(403);
    assertThat(manager.put(ASSIGNMENT, body).getStatusCode().value()).isEqualTo(200);
    // The same version again is stale.
    assertThat(manager.put(ASSIGNMENT, body).getStatusCode().value()).isEqualTo(412);
    assertThat(
            manager
                .put(ASSIGNMENT, Map.of("mode", "AUTO", "maxOpenLeads", 0, "version", 1))
                .getStatusCode()
                .value())
        .isEqualTo(422);
  }

  @Test
  @DisplayName("each dealership has its own switch, and never receives another's leads")
  void dealershipIsolation() throws Exception {
    long a = executive("a");
    var other = dealerships.create();
    long theirs =
        users
            .createActiveIn(other.id(), "route.theirs" + run + "@example.test", "SALES_EXECUTIVE")
            .getId();
    users.createActiveIn(other.id(), "route.theirmgr" + run + "@example.test", "SALES_MANAGER");
    HttpSession otherManager = new HttpSession(rest, mapper);
    otherManager.login("route.theirmgr" + run + "@example.test", TestUserFactory.PASSWORD);
    String lead = unassignedLead("WEBSITE");

    // Their switch does not touch our leads.
    setMode(otherManager, "AUTO", 15);
    assertThat(holder(lead)).isNull();
    assertThat(mapper.readTree(manager.getRaw(ASSIGNMENT).getBody()).get("mode").asText())
        .isEqualTo("MANUAL");
    assertThat(mapper.readTree(otherManager.getRaw(ASSIGNMENT).getBody()).get("staff").toString())
        .doesNotContain(String.valueOf(a));

    // Ours assigns only to our people.
    setMode(manager, "AUTO", 15);
    assertThat(holder(lead)).isEqualTo(a).isNotEqualTo(theirs);
  }
}
