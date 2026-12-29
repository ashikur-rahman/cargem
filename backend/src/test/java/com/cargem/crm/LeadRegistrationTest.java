package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.StageMoves;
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
 * EP-LBC-026/027 (ADR-134, ADR-135): several registrations on a lead and its primary registration.
 * The source it came in on stays its primary source and gets the credit.
 */
@Tag("integration")
class LeadRegistrationTest extends IntegrationTestBase {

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
    manager = as("lr.manager" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private JsonNode enquiry(String source) throws Exception {
    return mapper.readTree(
        manager
            .post(
                LEADS,
                Map.of(
                    "firstName",
                    "Tash",
                    "email",
                    "tash" + run + "@example.com",
                    "sourceCode",
                    source,
                    "vehicleRegistration",
                    "BW69 JGX"))
            .getBody());
  }

  private JsonNode post(String path, Map<String, Object> body, int status) throws Exception {
    var response = manager.post(path, body);
    assertThat(response.getStatusCode().value()).as(response.getBody()).isEqualTo(status);
    return mapper.readTree(response.getBody());
  }

  @Test
  @DisplayName(
      "a registration is added and made primary; the one received is kept; the lead is won with"
          + " the primary")
  void addsAndChoosesTheRegistration() throws Exception {
    String id = enquiry("CARWOW").get("publicId").asText();

    JsonNode added = post(LEADS + "/" + id + "/registrations", Map.of("vrm", "ly19 gzn"), 200);
    assertThat(added.get("vehicleRegistration").asText()).isEqualTo("BW69JGX");
    assertThat(added.get("registrations")).hasSize(2);

    JsonNode chosen = post(LEADS + "/" + id + "/primary", Map.of("registration", "LY19GZN"), 200);
    assertThat(chosen.get("vehicleRegistration").asText()).isEqualTo("LY19GZN");
    assertThat(chosen.get("receivedRegistration").asText()).isEqualTo("BW69JGX");
    assertThat(chosen.get("registrations").get(1).get("primary").asBoolean()).isTrue();
    // Also a vehicle of interest of the customer.
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM customer_vehicle_interests WHERE vrm = 'LY19GZN'",
                Long.class))
        .isEqualTo(1L);

    post(LEADS + "/" + id + "/primary", Map.of("registration", "AB12CDE"), 422);

    post(LEADS + "/" + id + "/stage", StageMoves.into("WON"), 200);
    assertThat(
            jdbc.queryForObject(
                "SELECT vehicle_vrm FROM leads WHERE won_at IS NOT NULL", String.class))
        .isEqualTo("LY19GZN");
    // A closed lead keeps what it was won with.
    post(LEADS + "/" + id + "/primary", Map.of("registration", "BW69JGX"), 422);
    post(LEADS + "/" + id + "/registrations", Map.of("vrm", "XY34ZZZ"), 422);
  }

  @Test
  @DisplayName(
      "the source a lead came in on stays primary: another source is recorded on it, cannot be"
          + " chosen, and the sale is credited to the first (ADR-135)")
  void theFirstSourceStaysPrimary() throws Exception {
    String id = enquiry("CARWOW").get("publicId").asText();
    // The same customer from another source goes onto the open lead, and touches it.
    JsonNode again = enquiry("AUTOTRADER");
    assertThat(again.get("publicId").asText()).isEqualTo(id);
    assertThat(again.get("sourceCode").asText()).isEqualTo("CARWOW");
    assertThat(again.get("sourceTouches").findValuesAsText("sourceCode"))
        .containsExactly("CARWOW", "AUTOTRADER");
    assertThat(again.has("primarySourceCode")).isFalse();

    // Only a registration can be chosen; a source is refused and changes nothing.
    post(LEADS + "/" + id + "/primary", Map.of("sourceCode", "AUTOTRADER"), 400);
    assertThat(
            jdbc.queryForObject(
                "SELECT s.code FROM leads l JOIN lead_sources s ON s.id = l.source_id",
                String.class))
        .isEqualTo("CARWOW");

    post(LEADS + "/" + id + "/stage", StageMoves.into("WON"), 200);
    JsonNode overview = mapper.readTree(manager.getRaw("/api/v1/crm/reports/overview").getBody());
    long autotrader = 0;
    long carwow = 0;
    for (JsonNode src : overview.get("bySource")) {
      if (src.get("label").asText().equalsIgnoreCase("Carwow")) {
        carwow += src.get("sold").asLong();
      } else if (src.get("label").asText().toLowerCase().startsWith("auto")) {
        autotrader += src.get("sold").asLong();
      }
    }
    assertThat(carwow).isEqualTo(1);
    assertThat(autotrader).isZero();
  }

  @Test
  @DisplayName("a role without crm.move_lead cannot add or choose")
  void refusedWithoutMoveLead() throws Exception {
    String id = enquiry("CARWOW").get("publicId").asText();
    HttpSession reception = as("lr.reception" + run + "@example.test", "RECEPTIONIST");
    assertThat(
            reception
                .post(LEADS + "/" + id + "/registrations", Map.of("vrm", "LY19GZN"))
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(
            reception
                .post(LEADS + "/" + id + "/primary", Map.of("registration", "BW69JGX"))
                .getStatusCode()
                .value())
        .isEqualTo(403);
  }
}
