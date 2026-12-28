package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.StageMoves;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * The client's lead flow of 2026-12-21 (ADR-135): a known customer's enquiry goes onto their open
 * lead on every channel; after a lead is won or lost the next one is a new lead, and whoever works
 * it reads the earlier ones (EP-LBC-028) without being able to open them.
 */
@Tag("integration")
class LeadFlowTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    manager = as("flow.manager" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  @Test
  @DisplayName(
      "the partner API puts a known customer's enquiry on their open lead, with its message,"
          + " source and registration (ADR-135 rules 2a and 2b)")
  void partnerApiEnquiryGoesOntoTheOpenLead() throws Exception {
    String key = dealerships.apiClient(dealerships.cargemId(), "Flow Partner " + run);
    ResponseEntity<String> first = push(key, "flow-1-" + run, "AUTOTRADER", "AB12CDE", "First");
    assertThat(first.getStatusCode().value()).as(first.getBody()).isEqualTo(201);
    ResponseEntity<String> second = push(key, "flow-2-" + run, "CARGURUS", "XY34ZZZ", "Second");
    assertThat(second.getStatusCode().value()).as(second.getBody()).isEqualTo(200);
    JsonNode attached = mapper.readTree(second.getBody());
    assertThat(attached.get("status").asText()).isEqualTo("DUPLICATE");
    assertThat(attached.get("leadPublicId").asText())
        .isEqualTo(mapper.readTree(first.getBody()).get("leadPublicId").asText());

    assertThat(count("leads")).isEqualTo(1);
    assertThat(count("lead_messages")).isEqualTo(2);
    assertThat(count("lead_source_touches")).isEqualTo(2);
    assertThat(
            jdbc.queryForList(
                "SELECT vrm FROM lead_registrations ORDER BY added_at, id", String.class))
        .containsExactly("AB12CDE", "XY34ZZZ");
    assertThat(
            jdbc.queryForObject(
                "SELECT s.code || '/' || l.vehicle_vrm FROM leads l"
                    + " JOIN lead_sources s ON s.id = l.source_id",
                String.class))
        .isEqualTo("AUTOTRADER/AB12CDE");
  }

  @Test
  @DisplayName(
      "a Sales Executive's enquiry for a customer whose open lead is a colleague's goes onto that"
          + " lead; they are told whose it is and are not given the lead")
  void enquiryOnAColleaguesLeadIsAReceipt() throws Exception {
    JsonNode lead = create(manager, "AB12CDE", "AUTOTRADER", 201);
    HttpSession exec = as("flow.exec" + run + "@example.test", "SALES_EXECUTIVE");

    JsonNode receipt = create(exec, "XY34ZZZ", "WALK_IN", 200);
    assertThat(receipt.get("outcome").asText()).isEqualTo("ATTACHED_ELSEWHERE");
    assertThat(receipt.get("publicId").asText()).isEqualTo(lead.get("publicId").asText());
    assertThat(receipt.get("assignedUserName").asText()).isNotBlank();
    assertThat(receipt.has("customerName")).isFalse();
    assertThat(receipt.has("customerEmail")).isFalse();
    assertThat(receipt.get("sourceTouches")).isEmpty();

    assertThat(count("leads")).isEqualTo(1);
    assertThat(count("lead_source_touches")).isEqualTo(2);
    assertThat(exec.getRaw(LEADS + "/" + lead.get("publicId").asText()).getStatusCode().value())
        .isEqualTo(404);
  }

  @Test
  @DisplayName(
      "after a lost lead the next enquiry is a new lead; whoever works it reads the earlier one's"
          + " messages, status changes, sources and holder, but cannot open it (EP-LBC-028)")
  void previousEnquiriesAreReadableFromTheNewLead() throws Exception {
    HttpSession first = as("flow.first" + run + "@example.test", "SALES_EXECUTIVE");
    HttpSession second = as("flow.second" + run + "@example.test", "SALES_EXECUTIVE");
    long firstId = userId("flow.first" + run);

    String earlier = create(manager, "AB12CDE", "AUTOTRADER", 201).get("publicId").asText();
    ok(manager.post(LEADS + "/" + earlier + "/assign", Map.of("userId", firstId)));
    ok(
        manager.post(
            LEADS + "/" + earlier + "/messages",
            Map.of("channel", "NOTE", "body", "Wants a test drive on Saturday")));
    ok(manager.post(LEADS + "/" + earlier + "/stage", StageMoves.into("QUALIFIED")));
    ok(manager.post(LEADS + "/" + earlier + "/lost", Map.of("reasonCode", anyLostReason())));

    JsonNode later = create(second, "XY34ZZZ", "CARGURUS", 201);
    assertThat(later.get("outcome").asText()).isEqualTo("CREATED");
    assertThat(later.get("sourceCode").asText()).isEqualTo("CARGURUS");
    assertThat(later.get("vehicleRegistration").asText()).isEqualTo("XY34ZZZ");
    String laterId = later.get("publicId").asText();
    // The list of enquiries says which one this executive may open.
    for (JsonNode e : later.get("customerEnquiries")) {
      assertThat(e.get("openable").asBoolean())
          .isEqualTo(e.get("publicId").asText().equals(laterId));
    }

    ResponseEntity<String> read = second.getRaw(LEADS + "/" + laterId + "/previous");
    assertThat(read.getStatusCode().value()).as(read.getBody()).isEqualTo(200);
    JsonNode previous = mapper.readTree(read.getBody());
    assertThat(previous).hasSize(1);
    JsonNode before = previous.get(0);
    assertThat(before.get("publicId").asText()).isEqualTo(earlier);
    assertThat(before.get("outcome").asText()).isEqualTo("LOST");
    assertThat(before.get("lostReason").asText()).isNotBlank();
    assertThat(before.get("sourceCode").asText()).isEqualTo("AUTOTRADER");
    assertThat(before.get("registrations").get(0).asText()).isEqualTo("AB12CDE");
    assertThat(before.get("sourceTouches").findValuesAsText("sourceCode"))
        .containsExactly("AUTOTRADER");
    assertThat(before.get("assignedUserName").asText()).isNotBlank();
    assertThat(before.get("assignments")).hasSizeGreaterThanOrEqualTo(2);
    List<String> steps = before.get("statusChanges").findValuesAsText("toStageLabel");
    assertThat(steps).hasSizeGreaterThan(1);
    // What the stage asked for travels with the step (ADR-145).
    assertThat(before.get("statusChanges").findValuesAsText("reason"))
        .contains("Contacted by call");
    // The loss is the last step, with its reason, although lost is not a stage (ADR-082).
    assertThat(steps.get(steps.size() - 1)).startsWith("Lost: ");
    assertThat(before.get("messages").findValuesAsText("body"))
        .contains("Wants a test drive on Saturday");
    assertThat(before.get("openable").asBoolean()).isFalse();

    // Reading it opens nothing: the earlier lead itself stays out of reach.
    assertThat(second.getRaw(LEADS + "/" + earlier).getStatusCode().value()).isEqualTo(404);
    assertThat(second.getRaw(LEADS + "/" + earlier + "/messages").getStatusCode().value())
        .isEqualTo(404);
    // Only through a lead the caller may see: the first executive cannot read the new one's.
    assertThat(first.getRaw(LEADS + "/" + laterId + "/previous").getStatusCode().value())
        .isEqualTo(404);
    // A manager may open both.
    JsonNode managerView =
        mapper.readTree(manager.getRaw(LEADS + "/" + laterId + "/previous").getBody());
    assertThat(managerView.get(0).get("openable").asBoolean()).isTrue();
    // The earlier lead has nothing before it.
    assertThat(mapper.readTree(manager.getRaw(LEADS + "/" + earlier + "/previous").getBody()))
        .isEmpty();
  }

  @Test
  @DisplayName("without crm.view_lead the earlier enquiries are refused")
  void previousNeedsViewLead() throws Exception {
    String lead = create(manager, "AB12CDE", "AUTOTRADER", 201).get("publicId").asText();
    HttpSession finance = as("flow.finance" + run + "@example.test", "FINANCE_OFFICER");
    assertThat(finance.getRaw(LEADS + "/" + lead + "/previous").getStatusCode().value())
        .isEqualTo(403);
  }

  // --- helpers ---------------------------------------------------------------

  private JsonNode create(HttpSession who, String vrm, String source, int status) throws Exception {
    ResponseEntity<String> created =
        who.post(
            LEADS,
            Map.of(
                "firstName",
                "Tash",
                "email",
                "flow" + run + "@example.com",
                "vehicleRegistration",
                vrm,
                "sourceCode",
                source));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(status);
    return mapper.readTree(created.getBody());
  }

  private ResponseEntity<String> push(
      String key, String ref, String source, String vrm, String message) {
    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(key);
    headers.setContentType(MediaType.APPLICATION_JSON);
    String body =
        """
        {"externalRef":"%s","source":"%s",
         "customer":{"firstName":"Api","lastName":"Lead","email":"api%d@example.test"},
         "vehicle":{"vrm":"%s"},
         "message":{"subject":"Enquiry","body":"%s"}}
        """
            .formatted(ref, source, run, vrm, message);
    return rest.exchange(
        "/api/v1/integration/leads",
        HttpMethod.POST,
        new HttpEntity<>(body, headers),
        String.class);
  }

  private void ok(ResponseEntity<String> response) {
    assertThat(response.getStatusCode().is2xxSuccessful()).as(response.getBody()).isTrue();
  }

  private long userId(String username) {
    return jdbc.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, username);
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
  }

  private String anyLostReason() {
    return jdbc.queryForObject(
        "SELECT code FROM lost_reasons WHERE is_active ORDER BY code LIMIT 1", String.class);
  }
}
