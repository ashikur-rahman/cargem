package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.StageMoves;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Management meeting 2026-12-17: assignment history (§9.4, ADR-116), customer origin (§9.7,
 * ADR-117) and the 48-hour review (§9.3, ADR-118).
 */
@Tag("integration")
class LeadReviewAndHistoryTest extends IntegrationTestBase {

  private static final String CRM = "/api/v1/crm";
  private static final String LEADS = CRM + "/leads";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private String execEmail;
  private HttpSession exec;
  private HttpSession manager;
  private HttpSession controller;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    execEmail = "rv.exec" + run + "@example.test";
    exec = as(execEmail, "SALES_EXECUTIVE");
    manager = as("rv.mgr" + run + "@example.test", "SALES_MANAGER");
    controller = as("rv.ctl" + run + "@example.test", "SALES_CONTROLLER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private long userId(String email) {
    return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
  }

  private JsonNode lead(HttpSession who, String phone) throws Exception {
    return mapper.readTree(
        who.post(LEADS, Map.of("phone", phone, "sourceCode", "WEBSITE", "firstName", "Sam"))
            .getBody());
  }

  private void heldFor(String leadId, int hours) {
    jdbc.update(
        "UPDATE lead_assignments SET assigned_at = now() - make_interval(hours => ?)"
            + " WHERE lead_id = (SELECT id FROM leads WHERE public_id::text = ?)",
        hours,
        leadId);
    jdbc.update(
        "UPDATE leads SET created_at = now() - make_interval(hours => ?) WHERE public_id::text = ?",
        hours,
        leadId);
  }

  private JsonNode due(HttpSession who) throws Exception {
    return mapper.readTree(who.getRaw(CRM + "/lead-reviews").getBody());
  }

  @Test
  @DisplayName("the first assignment is recorded with the creator's role and the lead's site")
  void firstAssignmentRecorded() throws Exception {
    JsonNode lead = lead(exec, "07700 900601");
    JsonNode first = lead.get("assignments").get(0);
    assertThat(first.get("assignmentType").asText()).isEqualTo("CREATED");
    assertThat(first.get("toUserId").asLong()).isEqualTo(userId(execEmail));
    assertThat(first.get("actorRole").asText()).isEqualTo("SALES_EXECUTIVE");
    assertThat(first.get("siteName").asText()).isNotBlank();
  }

  @Test
  @DisplayName("every stage step says who, in which role at the time, and at which site (ADR-151)")
  void stageStepsSayWho() throws Exception {
    String id = lead(exec, "07700 900609").get("publicId").asText();
    controller.post(LEADS + "/" + id + "/stage", StageMoves.into("QUALIFIED"));
    // A later change of role does not rewrite what was recorded.
    jdbc.update(
        "UPDATE user_roles SET role_id = (SELECT id FROM roles WHERE code = 'SALES_MANAGER')"
            + " WHERE user_id = ?",
        userId(execEmail));

    JsonNode steps =
        mapper.readTree(manager.getRaw(LEADS + "/" + id).getBody()).get("stageHistory");
    assertThat(steps).hasSize(2);
    assertThat(steps.get(0).get("actorRole").asText()).isEqualTo("SALES_CONTROLLER");
    assertThat(steps.get(1).get("actorRole").asText()).isEqualTo("SALES_EXECUTIVE");
    for (JsonNode step : steps) {
      assertThat(step.get("actorName").asText()).isNotBlank();
      assertThat(step.get("siteName").asText()).isNotBlank();
    }
  }

  @Test
  @DisplayName("a reassignment by the controller is on the customer's history, newest first")
  void customerAssignmentHistory() throws Exception {
    JsonNode lead = lead(exec, "07700 900602");
    String id = lead.get("publicId").asText();
    String customer = lead.get("customerPublicId").asText();
    long managerId = userId("rv.mgr" + run + "@example.test");

    var moved =
        controller.post(
            LEADS + "/" + id + "/assign",
            "{\"userId\":" + managerId + ",\"reason\":\"Customer asked for the manager\"}");
    assertThat(moved.getStatusCode().value()).isEqualTo(200);

    JsonNode history =
        mapper.readTree(manager.getRaw(CRM + "/customers/" + customer + "/assignments").getBody());
    assertThat(history).hasSize(2);
    JsonNode latest = history.get(0).get("assignment");
    assertThat(latest.get("assignmentType").asText()).isEqualTo("REASSIGN");
    assertThat(latest.get("fromUserId").asLong()).isEqualTo(userId(execEmail));
    assertThat(latest.get("toUserId").asLong()).isEqualTo(managerId);
    assertThat(latest.get("actorRole").asText()).isEqualTo("SALES_CONTROLLER");
    assertThat(latest.get("reason").asText()).isEqualTo("Customer asked for the manager");
    assertThat(history.get(1).get("assignment").get("assignmentType").asText())
        .isEqualTo("CREATED");

    // A salesperson still cannot reassign (MD-05).
    assertThat(
            exec.post(LEADS + "/" + id + "/assign", "{\"userId\":" + userId(execEmail) + "}")
                .getStatusCode()
                .value())
        .isEqualTo(403);
  }

  @Test
  @DisplayName("a new customer records its creation site and creator")
  void customerOrigin() throws Exception {
    String customer = lead(exec, "07700 900603").get("customerPublicId").asText();
    JsonNode detail =
        mapper.readTree(manager.getRaw(CRM + "/customers/" + customer).getBody()).get("origin");
    assertThat(detail.get("createdSite").asText()).isNotBlank();
    assertThat(detail.get("createdBy").asText()).isNotBlank();
    assertThat(detail.get("sites")).hasSize(1);
  }

  @Test
  @DisplayName("a lead held 48 hours without a reservation is due; one under 48 hours is not")
  void dueAfterFortyEightHours() throws Exception {
    String old = lead(exec, "07700 900604").get("publicId").asText();
    String fresh = lead(exec, "07700 900605").get("publicId").asText();
    heldFor(old, 49);
    heldFor(fresh, 47);

    JsonNode list = due(manager);
    assertThat(list).hasSize(1);
    assertThat(list.get(0).get("publicId").asText()).isEqualTo(old);
    assertThat(list.get(0).get("hoursHeld").asLong()).isGreaterThanOrEqualTo(48);
    // Nothing was reassigned.
    assertThat(list.get(0).get("assignedUserId").asLong()).isEqualTo(userId(execEmail));
    assertThat(due(controller)).hasSize(1);
  }

  @Test
  @DisplayName("reaching Reserved / Deposit keeps a lead off the review list")
  void reservationPreventsReview() throws Exception {
    String id = lead(exec, "07700 900606").get("publicId").asText();
    assertThat(
            exec.post(LEADS + "/" + id + "/stage", StageMoves.into("RESERVED_DEPOSIT"))
                .getStatusCode()
                .value())
        .isEqualTo(200);
    heldFor(id, 72);
    assertThat(due(manager)).isEmpty();
  }

  @Test
  @DisplayName("a review clears the flag until the lead is given to someone else")
  void reviewThenReassign() throws Exception {
    String id = lead(exec, "07700 900607").get("publicId").asText();
    heldFor(id, 50);
    assertThat(
            manager
                .post(LEADS + "/" + id + "/review", Map.of("note", "Spoke to Sam's salesperson"))
                .getStatusCode()
                .value())
        .isEqualTo(204);
    assertThat(due(manager)).isEmpty();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'LEAD_REVIEWED'", Long.class))
        .isGreaterThanOrEqualTo(1L);

    long managerId = userId("rv.mgr" + run + "@example.test");
    manager.post(LEADS + "/" + id + "/assign", "{\"userId\":" + managerId + "}");
    jdbc.update(
        "UPDATE lead_assignments SET assigned_at = now() - interval '49 hours'"
            + " WHERE to_user_id = ? AND lead_id = (SELECT id FROM leads WHERE public_id::text = ?)",
        managerId,
        id);
    assertThat(due(manager)).hasSize(1);
  }

  @Test
  @DisplayName("salespeople cannot see or record reviews; another dealership cannot reach them")
  void permissionAndIsolation() throws Exception {
    String id = lead(exec, "07700 900608").get("publicId").asText();
    heldFor(id, 60);
    assertThat(exec.getRaw(CRM + "/lead-reviews").getStatusCode().value()).isEqualTo(403);
    assertThat(exec.post(LEADS + "/" + id + "/review", Map.of()).getStatusCode().value())
        .isEqualTo(403);

    var other = dealerships.create();
    users.createActiveIn(other.id(), "rv.far" + run + "@example.test", "SALES_MANAGER");
    HttpSession far = new HttpSession(rest, mapper);
    far.login("rv.far" + run + "@example.test", TestUserFactory.PASSWORD);
    assertThat(due(far)).isEmpty();
    assertThat(far.post(LEADS + "/" + id + "/review", Map.of()).getStatusCode().value())
        .isEqualTo(404);
  }
}
