package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** What the M1 lead screens read (EP-LBC-007 and the names on cards, details and history). */
@Tag("integration")
class LeadScreensTest extends IntegrationTestBase {

  private static final String OPTIONS = "/api/v1/crm/lead-options";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession manager;
  private long executiveId;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    manager = as("screens.manager" + run + "@example.test", "SALES_MANAGER");
    executiveId =
        users.createActive("screens.exec" + run + "@example.test", "SALES_EXECUTIVE").getId();
    jdbc.update(
        "UPDATE users SET first_name = 'Robin', last_name = 'Seller" + run + "' WHERE id = ?",
        executiveId);
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  @Test
  @DisplayName("a manager gets stages, lost reasons and the colleagues who can hold a lead")
  void managerGetsAssignees() throws Exception {
    long finance =
        users.createActive("screens.fin" + run + "@example.test", "FINANCE_OFFICER").getId();
    long elsewhere =
        users
            .createActiveIn(
                dealerships.create().id(), "screens.other" + run + "@example.test", "SALES_MANAGER")
            .getId();

    JsonNode options = mapper.readTree(manager.getRaw(OPTIONS).getBody());

    assertThat(options.get("stages")).isNotEmpty();
    assertThat(options.get("stages").get(0).get("code").asText()).isEqualTo("NEW_LEAD");
    assertThat(options.get("lostReasons")).isNotEmpty();
    // The active sources, for the source drop-downs.
    List<String> sourceCodes = new ArrayList<>();
    options.get("sources").forEach(s -> sourceCodes.add(s.get("code").asText()));
    assertThat(sourceCodes).contains("AUTOTRADER", "WEBSITE");
    List<Long> ids = new ArrayList<>();
    options.get("assignees").forEach(a -> ids.add(a.get("id").asLong()));
    assertThat(ids).contains(executiveId).doesNotContain(finance, elsewhere);
    options
        .get("assignees")
        .forEach(
            a -> {
              if (a.get("id").asLong() == executiveId) {
                assertThat(a.get("name").asText()).isEqualTo("Robin Seller" + run);
              }
            });
  }

  @Test
  @DisplayName("a salesperson who may not assign gets no assignee list")
  void executiveGetsNoAssignees() throws Exception {
    HttpSession exec = asAnonymous();
    exec.login("screens.exec" + run + "@example.test", com.cargem.support.TestUserFactory.PASSWORD);
    JsonNode options = mapper.readTree(exec.getRaw(OPTIONS).getBody());
    assertThat(options.has("stages")).isTrue();
    assertThat(options.has("assignees")).isFalse();
  }

  @Test
  @DisplayName("without crm.view_lead the options are refused")
  void financeIsRefused() {
    HttpSession finance = as("screens.fin2" + run + "@example.test", "FINANCE_OFFICER");
    assertThat(finance.getRaw(OPTIONS).getStatusCode().value()).isEqualTo(403);
  }

  @Test
  @DisplayName("an unassigned lead shows on the board and its page without a name")
  void unassignedLeadHasNoName() throws Exception {
    var created =
        manager.post(
            "/api/v1/crm/leads",
            Map.of("firstName", "Quinn", "phone", "07700 900302", "sourceCode", "WEBSITE"));
    String lead = mapper.readTree(created.getBody()).get("publicId").asText();
    manager.post("/api/v1/crm/leads/" + lead + "/assign", Map.of("reason", "x"));

    var detail = manager.getRaw("/api/v1/crm/leads/" + lead);
    assertThat(detail.getStatusCode().value()).isEqualTo(200);
    JsonNode body = mapper.readTree(detail.getBody());
    assertThat(body.has("assignedUserName")).isFalse();
    assertThat(body.get("assignments").get(0).has("toUserName")).isFalse();
    assertThat(manager.getRaw("/api/v1/crm/board").getStatusCode().value()).isEqualTo(200);
  }

  @Test
  @DisplayName("after assigning, the board, the lead and its history show the name")
  void assignedNameIsShown() throws Exception {
    var created =
        manager.post(
            "/api/v1/crm/leads",
            Map.of("firstName", "Avery", "phone", "07700 900301", "sourceCode", "WEBSITE"));
    String lead = mapper.readTree(created.getBody()).get("publicId").asText();

    var assigned =
        manager.post(
            "/api/v1/crm/leads/" + lead + "/assign", Map.of("userId", executiveId, "reason", "x"));
    assertThat(assigned.getStatusCode().value()).isEqualTo(200);
    JsonNode detail = mapper.readTree(assigned.getBody());
    assertThat(detail.get("assignedUserName").asText()).isEqualTo("Robin Seller" + run);
    assertThat(detail.get("assignments").get(0).get("toUserName").asText())
        .isEqualTo("Robin Seller" + run);

    JsonNode board = mapper.readTree(manager.getRaw("/api/v1/crm/board").getBody());
    JsonNode card = board.get("columns").get(0).get("leads").get(0);
    assertThat(card.get("assignedUserName").asText()).isEqualTo("Robin Seller" + run);
  }

  @Test
  @DisplayName("a board card carries the registration and the earliest open follow-up")
  void boardCardCarriesRegistrationAndFollowUp() throws Exception {
    var created =
        manager.post(
            "/api/v1/crm/leads",
            Map.of(
                "firstName", "Remy",
                "phone", "07700 900303",
                "sourceCode", "WEBSITE",
                "vehicleRegistration", "ty14 maz"));
    String lead = mapper.readTree(created.getBody()).get("publicId").asText();
    java.time.Instant later = java.time.Instant.now().plus(java.time.Duration.ofDays(3));
    java.time.Instant sooner = java.time.Instant.now().plus(java.time.Duration.ofDays(1));
    for (java.time.Instant due : List.of(later, sooner)) {
      var activity =
          manager.post(
              "/api/v1/crm/activities",
              Map.of(
                  "leadPublicId",
                  lead,
                  "typeCode",
                  "CALL",
                  "subject",
                  "Call back",
                  "dueAt",
                  due.toString()));
      assertThat(activity.getStatusCode().value()).isEqualTo(201);
    }

    JsonNode card = null;
    for (JsonNode column :
        mapper.readTree(manager.getRaw("/api/v1/crm/board").getBody()).get("columns")) {
      for (JsonNode c : column.get("leads")) {
        if (c.get("publicId").asText().equals(lead)) {
          card = c;
        }
      }
    }
    assertThat(card).isNotNull();
    assertThat(card.get("vehicleRegistration").asText()).isEqualTo("TY14MAZ");
    assertThat(java.time.Instant.parse(card.get("nextFollowUpAt").asText()))
        .isCloseTo(
            sooner,
            org.assertj.core.api.Assertions.within(1, java.time.temporal.ChronoUnit.SECONDS));
  }
}
