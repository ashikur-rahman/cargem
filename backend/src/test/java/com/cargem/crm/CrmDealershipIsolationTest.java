package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;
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
 * Tenant A cannot reach tenant B through any CRM endpoint (AGENTS §6.1a, V22, ADR-096).
 *
 * <p>Both dealerships are configured identically and both actors hold the same role, so every
 * refusal here is the dealership boundary and nothing else. A record in another dealership answers
 * exactly like one that does not exist.
 */
@Tag("security")
class CrmDealershipIsolationTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String CUSTOMERS = "/api/v1/crm/customers";

  @Autowired private SecondDealership dealerships;

  private SecondDealership.Ids other;
  private HttpSession cargemAdmin;
  private HttpSession otherAdmin;
  private String otherAdminName;

  // Fresh names per test: sign-in is throttled per username (10 in 5 minutes), and these tests sign
  // the same two people in many times within that window.
  private static final java.util.concurrent.atomic.AtomicInteger RUN =
      new java.util.concurrent.atomic.AtomicInteger();

  @BeforeEach
  void twoDealerships() {
    dealerships.removeAllButCargem();
    other = dealerships.create();
    int run = RUN.incrementAndGet();
    cargemAdmin = as("cargem.admin" + run + "@example.test", "SYSTEM_ADMIN");
    otherAdminName = "other.admin" + run;
    users.createActiveIn(other.id(), otherAdminName + "@example.test", "SYSTEM_ADMIN");
    otherAdmin = asAnonymous();
    otherAdmin.login(otherAdminName + "@example.test", TestUserFactory.PASSWORD);
  }

  @AfterEach
  void removeSecondDealership() {
    dealerships.removeAllButCargem();
  }

  @Test
  @DisplayName("a lead is created in the creator's dealership, at its default site")
  void leadLandsInTheCreatorsDealership() throws Exception {
    String lead = createLead(otherAdmin);
    assertThat(
            jdbc.queryForObject(
                "SELECT d.code || '/' || s.code FROM leads l"
                    + " JOIN dealerships d ON d.id = l.dealership_id"
                    + " JOIN sites s ON s.id = l.site_id WHERE l.public_id = ?::uuid",
                String.class,
                lead))
        .isEqualTo("OTHER/O_MAIN");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs a JOIN leads l ON l.id = a.entity_id"
                    + " WHERE a.entity_type = 'LEAD' AND l.public_id = ?::uuid"
                    + " AND a.dealership_id = ?",
                Integer.class,
                lead,
                other.id()))
        .isEqualTo(1);
  }

  @Test
  @DisplayName("a staff-created lead is audited as LEAD_CREATED, never as a user change (D-017)")
  void staffCreatedLeadIsAuditedAsLeadCreated() throws Exception {
    String lead = createLead(cargemAdmin);
    assertThat(
            jdbc.queryForList(
                "SELECT a.action FROM audit_logs a JOIN leads l ON l.id = a.entity_id"
                    + " WHERE a.entity_type = 'LEAD' AND l.public_id = ?::uuid",
                String.class,
                lead))
        .containsExactly("LEAD_CREATED");
  }

  @Test
  @DisplayName("a lead is placed at the creator's primary site when they have one")
  void leadUsesTheCreatorsPrimarySite() throws Exception {
    long user = inOther("yard.user" + RUN.get() + "@example.test", "SYSTEM_ADMIN");
    jdbc.update(
        "INSERT INTO user_sites (user_id, dealership_id, site_id, is_primary) VALUES (?, ?, ?, true)",
        user,
        other.id(),
        other.secondSiteId());
    HttpSession yard = asAnonymous();
    yard.login("yard.user" + RUN.get() + "@example.test", TestUserFactory.PASSWORD);

    String lead = createLead(yard);
    assertThat(
            jdbc.queryForObject(
                "SELECT s.code FROM leads l JOIN sites s ON s.id = l.site_id"
                    + " WHERE l.public_id = ?::uuid",
                String.class,
                lead))
        .isEqualTo("O_YARD");
  }

  @Test
  @DisplayName(
      "another dealership's lead is not found: detail, earlier enquiries, stage move, lost,"
          + " assignment, registrations")
  void anotherDealershipsLeadIsNotFound() throws Exception {
    String lead = createLead(cargemAdmin);
    String before = leadState(lead);
    long otherUser =
        jdbc.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, otherAdminName);

    assertThat(otherAdmin.getRaw(LEADS + "/" + lead).getStatusCode().value()).isEqualTo(404);
    assertThat(otherAdmin.getRaw(LEADS + "/" + lead + "/previous").getStatusCode().value())
        .isEqualTo(404);
    assertThat(
            otherAdmin
                .post(LEADS + "/" + lead + "/registrations", "{\"vrm\":\"XY34ZZZ\"}")
                .getStatusCode()
                .value())
        .isEqualTo(404);
    assertThat(
            otherAdmin
                .post(LEADS + "/" + lead + "/primary", "{\"registration\":\"XY34ZZZ\"}")
                .getStatusCode()
                .value())
        .isEqualTo(404);
    assertThat(
            otherAdmin
                .post(LEADS + "/" + lead + "/stage", "{\"stageCode\":\"QUALIFIED\"}")
                .getStatusCode()
                .value())
        .isEqualTo(404);
    assertThat(
            otherAdmin
                .post(LEADS + "/" + lead + "/lost", "{\"reasonCode\":\"PRICE\"}")
                .getStatusCode()
                .value())
        .isEqualTo(404);
    assertThat(
            otherAdmin
                .post(LEADS + "/" + lead + "/assign", "{\"userId\":" + otherUser + "}")
                .getStatusCode()
                .value())
        .isEqualTo(404);

    // Nothing moved, and the lead is still reachable in its own dealership.
    assertThat(leadState(lead)).isEqualTo(before).startsWith("NEW_LEAD/open/");
    assertThat(cargemAdmin.getRaw(LEADS + "/" + lead).getStatusCode().value()).isEqualTo(200);
  }

  @Test
  @DisplayName("the board shows only the viewer's dealership")
  void boardIsPerDealership() throws Exception {
    String cargemLead = createLead(cargemAdmin);
    String otherLead = createLead(otherAdmin);

    JsonNode board = mapper.readTree(otherAdmin.getRaw("/api/v1/crm/board").getBody());
    List<String> cards = board.findValuesAsText("publicId");
    assertThat(cards).contains(otherLead).doesNotContain(cargemLead);
    assertThat(board.get("totalOpen").asLong()).isEqualTo(1);
  }

  @Test
  @DisplayName("a lead cannot be assigned to someone in another dealership")
  void assignmentStaysInsideTheDealership() throws Exception {
    String lead = createLead(cargemAdmin);
    String before = leadState(lead);
    long otherUser =
        jdbc.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, otherAdminName);
    long cargemUser =
        users
            .createActive("cargem.sales" + RUN.get() + "@example.test", "SALES_CONTROLLER")
            .getId();

    ResponseEntity<String> refused =
        cargemAdmin.post(LEADS + "/" + lead + "/assign", "{\"userId\":" + otherUser + "}");
    assertThat(cargemAdmin.problem(refused).code()).isEqualTo("VALIDATION_FAILED");
    assertThat(leadState(lead)).isEqualTo(before);

    ResponseEntity<String> accepted =
        cargemAdmin.post(LEADS + "/" + lead + "/assign", "{\"userId\":" + cargemUser + "}");
    assertThat(accepted.getStatusCode().value()).as(accepted.getBody()).isEqualTo(200);
  }

  @Test
  @DisplayName("lead capture matches customers and stock only inside the dealership (MD-14)")
  void captureNeverMatchesAcrossDealerships() throws Exception {
    String email = "both-" + UUID.randomUUID().toString().substring(0, 8) + "@example.test";
    String body =
        "{\"firstName\":\"Sam\",\"email\":\"" + email + "\",\"vehicleRegistration\":\"QQ11QQQ\"}";
    jdbc.update(
        """
        INSERT INTO vehicles (stock_id, make_id, model_id, year, fuel_type, transmission,
                              body_type, colour, registration_number, dealership_id)
        SELECT 'ISO-' || substr(md5(random()::text), 1, 8), m.make_id, m.id, 2020, 'PETROL',
               'MANUAL', 'HATCHBACK', 'Blue', 'QQ11 QQQ', ?
        FROM vehicle_models m ORDER BY m.id LIMIT 1
        """,
        other.id());
    try {
      JsonNode inOther = mapper.readTree(otherAdmin.post(LEADS, body).getBody());
      JsonNode inCargem = mapper.readTree(cargemAdmin.post(LEADS, body).getBody());

      // The same email in another dealership is a new customer here, not a match.
      assertThat(inCargem.get("customerMatch").asText()).isEqualTo("CREATED");
      assertThat(inCargem.get("customerPublicId").asText())
          .isNotEqualTo(inOther.get("customerPublicId").asText());
      assertThat(inCargem.get("customerEnquiries")).hasSize(1);
      // Only the other dealership has that vehicle in stock.
      assertThat(inOther.get("stockVehicleLinked").asBoolean()).isTrue();
      assertThat(inCargem.get("stockVehicleLinked").asBoolean()).isFalse();
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM lead_source_touches t JOIN leads l ON l.id = t.lead_id"
                      + " WHERE t.dealership_id <> l.dealership_id",
                  Integer.class))
          .isZero();
    } finally {
      jdbc.update("DELETE FROM lead_vehicles WHERE dealership_id = ?", other.id());
      jdbc.update("DELETE FROM vehicles WHERE stock_id LIKE 'ISO-%'");
    }
  }

  @Test
  @DisplayName("customers are per dealership: not found across, duplicates checked within")
  void customersArePerDealership() throws Exception {
    String email = "shared-" + UUID.randomUUID().toString().substring(0, 8) + "@example.test";
    String body = "{\"firstName\":\"Pat\",\"lastName\":\"Shared\",\"email\":\"" + email + "\"}";

    ResponseEntity<String> inCargem = cargemAdmin.post(CUSTOMERS, body);
    assertThat(inCargem.getStatusCode().value()).as(inCargem.getBody()).isEqualTo(201);
    String cargemCustomer = mapper.readTree(inCargem.getBody()).get("publicId").asText();

    // The same person can be a customer of two dealerships; neither learns of the other.
    ResponseEntity<String> inOther = otherAdmin.post(CUSTOMERS, body);
    assertThat(inOther.getStatusCode().value()).as(inOther.getBody()).isEqualTo(201);
    assertThat(mapper.readTree(inOther.getBody()).get("publicId").asText())
        .isNotEqualTo(cargemCustomer);

    // Within a dealership the existing duplicate rule still holds.
    assertThat(cargemAdmin.problem(cargemAdmin.post(CUSTOMERS, body)).code())
        .isEqualTo("DUPLICATE_CUSTOMER");

    assertThat(otherAdmin.getRaw(CUSTOMERS + "/" + cargemCustomer).getStatusCode().value())
        .isEqualTo(404);
  }

  @Test
  @DisplayName(
      "a partner client's lead is in its own dealership at the default site, unseen by others")
  void intakeIsPerDealership() throws Exception {
    String key = dealerships.apiClient(other.id(), "Test Other Partner");
    String ref = "ext-" + UUID.randomUUID();

    ResponseEntity<String> pushed =
        intake(
            key,
            """
            {"externalRef":"%s","source":"AUTOTRADER",
             "customer":{"firstName":"Web","lastName":"Lead","email":"web-%s@example.test"}}
            """
                .formatted(ref, ref.substring(4, 12)));
    assertThat(pushed.getStatusCode().value()).as(pushed.getBody()).isEqualTo(201);
    String lead = mapper.readTree(pushed.getBody()).get("leadPublicId").asText();

    assertThat(
            jdbc.queryForObject(
                "SELECT d.code || '/' || s.code FROM leads l"
                    + " JOIN dealerships d ON d.id = l.dealership_id"
                    + " JOIN sites s ON s.id = l.site_id WHERE l.public_id = ?::uuid",
                String.class,
                lead))
        .isEqualTo("OTHER/O_MAIN");
    assertThat(cargemAdmin.getRaw(LEADS + "/" + lead).getStatusCode().value()).isEqualTo(404);
    assertThat(otherAdmin.getRaw(LEADS + "/" + lead).getStatusCode().value()).isEqualTo(200);

    // A Cargem client cannot read the other dealership's intake by its reference.
    String cargemKey = dealerships.apiClient(dealerships.cargemId(), "Test Cargem Partner");
    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(cargemKey);
    assertThat(
            rest.exchange(
                    "/api/v1/integration/leads/" + ref,
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    String.class)
                .getStatusCode()
                .value())
        .isEqualTo(404);
  }

  @Test
  @DisplayName("a key stops working when its dealership is deactivated")
  void keyOfAnInactiveDealershipIsRefused() {
    String key = dealerships.apiClient(other.id(), "Test Other Partner");
    jdbc.update("UPDATE dealerships SET active = false WHERE id = ?", other.id());

    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(key);
    assertThat(
            rest.exchange(
                    "/api/v1/integration/health",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    String.class)
                .getStatusCode()
                .value())
        .isEqualTo(401);
  }

  @Test
  @DisplayName(
      "a reservation in another dealership never reaches a lead with the same registration"
          + " (ADR-136)")
  void reservationsStayInTheirDealership() throws Exception {
    // A registration of this test alone: other classes leave leads behind in Cargem.
    String vrm = "IS" + (100000 + new java.util.Random().nextInt(900000));
    String theirs = createLeadFor(otherAdmin, vrm);
    jdbc.update(
        "INSERT INTO lead_reservations (dealership_id, lead_id, vrm, amount, reserved_at)"
            + " SELECT dealership_id, id, ?, 99.00, now() FROM leads WHERE public_id = ?::uuid",
        vrm,
        theirs);
    assertThat(
            otherAdmin
                .post(
                    LEADS + "/" + theirs + "/stage",
                    java.util.Map.of("stageCode", "RESERVED_DEPOSIT"))
                .getStatusCode()
                .value())
        .isEqualTo(200);
    JsonNode reserved = mapper.readTree(otherAdmin.getRaw(LEADS + "/" + theirs).getBody());
    assertThat(reserved.get("reservation").get("amount").asText()).isEqualTo("99.00");

    String ours = createLeadFor(cargemAdmin, vrm);
    JsonNode detail = mapper.readTree(cargemAdmin.getRaw(LEADS + "/" + ours).getBody());
    assertThat(detail.get("reservedElsewhere")).isEmpty();
    JsonNode board = mapper.readTree(cargemAdmin.getRaw("/api/v1/crm/board").getBody());
    JsonNode card = null;
    for (JsonNode column : board.get("columns")) {
      for (JsonNode c : column.get("leads")) {
        if (c.get("publicId").asText().equals(ours)) {
          card = c;
        }
      }
    }
    assertThat(card).isNotNull();
    assertThat(card.has("reservedElsewhere")).isFalse();
    assertThat(card.has("reservation")).isFalse();
  }

  // ---- helpers ------------------------------------------------------------------------------

  private String createLeadFor(HttpSession session, String vrm) throws Exception {
    String unique = UUID.randomUUID().toString().substring(0, 8);
    ResponseEntity<String> created =
        session.post(
            LEADS,
            """
            {"firstName":"Lead","lastName":"%s","email":"lead-%s@example.test",\
            "vehicleRegistration":"%s","sourceCode":"AUTOTRADER"}
            """
                .formatted(unique, unique, vrm));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);
    return mapper.readTree(created.getBody()).get("publicId").asText();
  }

  private String createLead(HttpSession session) throws Exception {
    String unique = UUID.randomUUID().toString().substring(0, 8);
    ResponseEntity<String> created =
        session.post(
            LEADS,
            """
            {"firstName":"Lead","lastName":"%s","email":"lead-%s@example.test","sourceCode":"AUTOTRADER"}
            """
                .formatted(unique, unique));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);
    return mapper.readTree(created.getBody()).get("publicId").asText();
  }

  /** Stage, open or lost, and holder: what a refused command must leave as it was. */
  private String leadState(String lead) {
    return jdbc.queryForObject(
        "SELECT s.code || '/' || CASE WHEN l.lost_at IS NULL THEN 'open' ELSE 'lost' END"
            + " || '/' || coalesce(l.assigned_user_id::text, '-')"
            + " FROM leads l JOIN pipeline_stages s ON s.id = l.stage_id WHERE l.public_id = ?::uuid",
        String.class,
        lead);
  }

  /** Creates a user in the second dealership and returns the id. */
  private long inOther(String email, String role) {
    return users.createActiveIn(other.id(), email, role).getId();
  }

  private ResponseEntity<String> intake(String key, String body) {
    HttpHeaders headers = new HttpHeaders();
    headers.setBearerAuth(key);
    headers.setContentType(MediaType.APPLICATION_JSON);
    return rest.exchange(
        "/api/v1/integration/leads",
        HttpMethod.POST,
        new HttpEntity<>(body, headers),
        String.class);
  }
}
