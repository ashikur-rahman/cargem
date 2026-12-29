package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.StageMoves;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Won's deposit and who enters cash (ADR-148); hot, warm and cold (ADR-149). */
@Tag("integration")
class LeadTemperatureTest extends IntegrationTestBase {

  private static final String CRM = "/api/v1/crm";
  private static final String LEADS = CRM + "/leads";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private String execEmail;
  private HttpSession exec;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    execEmail = "tmp.exec" + run + "@example.test";
    exec = as(execEmail, "SALES_EXECUTIVE");
    manager = as("tmp.mgr" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private String lead(String phone) throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("phone", phone);
    body.put("sourceCode", "WEBSITE");
    body.put("firstName", "Sam");
    body.put("vehicleRegistration", "AB12 CDE");
    return mapper.readTree(exec.post(LEADS, body).getBody()).get("publicId").asText();
  }

  private JsonNode detail(String lead) throws Exception {
    return mapper.readTree(exec.getRaw(LEADS + "/" + lead).getBody());
  }

  /** The level on the lead, after checking that the board's card says the same. */
  private String level(String lead) throws Exception {
    JsonNode d = detail(lead);
    JsonNode card = null;
    for (JsonNode column :
        mapper.readTree(exec.getRaw(CRM + "/board").getBody()).findValues("leads")) {
      for (JsonNode c : column) {
        if (c.get("publicId").asText().equals(lead)) {
          card = c;
        }
      }
    }
    assertThat(card).isNotNull();
    assertThat(card.get("temperature")).isEqualTo(d.get("temperature"));
    assertThat(card.get("temperatureInfo")).isEqualTo(d.get("temperatureInfo"));
    return d.get("temperature").asText();
  }

  private String why(String lead) throws Exception {
    return detail(lead).get("temperatureInfo").get("why").asText();
  }

  private int mark(HttpSession who, String lead, String to, String reason) {
    Map<String, Object> body = new HashMap<>();
    body.put("temperature", to);
    body.put("reason", reason);
    return who.put(LEADS + "/" + lead + "/temperature", body).getStatusCode().value();
  }

  private void aged(String lead, int days) {
    jdbc.update(
        "UPDATE leads SET created_at = now() - make_interval(days => ?) WHERE public_id::text = ?",
        days,
        lead);
    // Append-only, so the enquiry is written again with its age.
    jdbc.execute("TRUNCATE TABLE lead_source_touches");
    enquiry(lead, days);
  }

  private void enquiry(String lead, int daysAgo) {
    jdbc.update(
        "INSERT INTO lead_source_touches (dealership_id, lead_id, customer_id, source_id, channel,"
            + " touched_at) SELECT dealership_id, id, customer_id, source_id, 'EMAIL',"
            + " now() - make_interval(days => ?) FROM leads WHERE public_id::text = ?",
        daysAgo,
        lead);
  }

  private long book(String lead, String type, Duration in) throws Exception {
    var response =
        exec.post(
            CRM + "/activities",
            Map.of(
                "leadPublicId",
                lead,
                "typeCode",
                type,
                "dueAt",
                Instant.now().plus(in).toString()));
    assertThat(response.getStatusCode().is2xxSuccessful()).as(response.getBody()).isTrue();
    return mapper.readTree(response.getBody()).get("id").asLong();
  }

  private org.springframework.http.ResponseEntity<String> move(
      HttpSession who, String lead, Map<String, Object> body) {
    return who.post(LEADS + "/" + lead + "/stage", body);
  }

  private static Map<String, Object> pay(String stage, String amount, String method) {
    return Map.of("stageCode", stage, "deposit", Map.of("amount", amount, "method", method));
  }

  @Test
  @DisplayName(
      "Won needs £401 or more besides the £99 reservation; what is missing may come with the move")
  void wonNeedsTheDeposit() throws Exception {
    String lead = lead("07700 904001");
    assertThat(detail(lead).get("onRecord").get("neededForWon").asText()).isEqualTo("401.00");
    assertThat(move(exec, lead, Map.of("stageCode", "WON")).getStatusCode().value()).isEqualTo(422);

    // The £99 that reserves the car does not count towards it.
    move(exec, lead, pay("RESERVED_DEPOSIT", "99.00", "CARD_MACHINE"));
    var refused = move(exec, lead, Map.of("stageCode", "WON"));
    assertThat(refused.getStatusCode().value()).isEqualTo(422);
    assertThat(refused.getBody()).contains("£401 is still to be recorded");

    // Short: refused, and the payment typed with it is not kept.
    assertThat(move(exec, lead, pay("WON", "400.99", "CARD_MACHINE")).getStatusCode().value())
        .isEqualTo(422);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM lead_reservations", Integer.class))
        .isEqualTo(1);

    var won = move(exec, lead, pay("WON", "401.00", "CARD_MACHINE"));
    assertThat(won.getStatusCode().value()).as(won.getBody()).isEqualTo(200);
    JsonNode after = mapper.readTree(won.getBody());
    assertThat(after.get("stageCode").asText()).isEqualTo("WON");
    assertThat(after.path("onRecord").path("neededForWon").isTextual()).isFalse();
    // A closed lead has no temperature.
    assertThat(after.path("temperature").isTextual()).isFalse();
    assertThat(mark(exec, lead, "HOT", null)).isBetween(400, 499);
  }

  @Test
  @DisplayName("cash counts towards Won, and only a Sales Manager can enter it")
  void cashIsEnteredByTheManager() throws Exception {
    String lead = lead("07700 904002");
    var refused = move(exec, lead, pay("WON", "500.00", "CASH"));
    assertThat(refused.getStatusCode().value()).isEqualTo(403);
    assertThat(refused.getBody()).contains("Cash is entered by a Sales Manager");
    HttpSession controller = as("tmp.ctl" + run + "@example.test", "SALES_CONTROLLER");
    assertThat(move(controller, lead, pay("WON", "500.00", "CASH")).getStatusCode().value())
        .isEqualTo(403);

    assertThat(
            move(manager, lead, pay("RESERVED_DEPOSIT", "250.00", "CASH")).getStatusCode().value())
        .isEqualTo(200);
    assertThat(detail(lead).get("onRecord").get("neededForWon").asText()).isEqualTo("151.00");
    // The salesperson finishes with the rest by card.
    assertThat(move(exec, lead, pay("WON", "151.00", "CARD_MACHINE")).getStatusCode().value())
        .isEqualTo(200);
  }

  @Test
  @DisplayName(
      "hot: a deposit, a visit booked in 7 days, a visit in the last 3, finance, or two enquiries")
  void hot() throws Exception {
    String lead = lead("07700 904003");
    assertThat(level(lead)).isEqualTo("WARM");

    long visit = book(lead, "TEST_DRIVE", Duration.ofDays(8));
    assertThat(level(lead)).as("more than 7 days away").isEqualTo("WARM");
    jdbc.update(
        "UPDATE crm_activities SET due_at = now() + interval '2 days', ends_at = NULL WHERE id = ?",
        visit);
    assertThat(level(lead)).isEqualTo("HOT");
    assertThat(why(lead)).startsWith("Test Drive / Viewing on ");

    jdbc.update(
        "UPDATE crm_activities SET due_at = now() - interval '2 days', arrived_at = now() - interval"
            + " '2 days' WHERE id = ?",
        visit);
    assertThat(level(lead)).isEqualTo("HOT");
    assertThat(why(lead)).startsWith("Customer came in on ");
    jdbc.update(
        "UPDATE crm_activities SET arrived_at = now() - interval '4 days' WHERE id = ?", visit);
    assertThat(level(lead)).isEqualTo("WARM");

    enquiry(lead, 0);
    assertThat(level(lead)).isEqualTo("HOT");
    assertThat(why(lead)).isEqualTo("2 enquiries in 7 days");

    String second = lead("07700 904004");
    move(exec, second, StageMoves.into("RESERVED_DEPOSIT"));
    assertThat(level(second)).isEqualTo("HOT");
    assertThat(why(second)).isEqualTo("Reservation or deposit paid");
  }

  @Test
  @DisplayName("cold: 14 days of silence or three unanswered calls, unless something is booked")
  void cold() throws Exception {
    String silent = lead("07700 904005");
    aged(silent, 13);
    assertThat(level(silent)).isEqualTo("WARM");
    aged(silent, 15);
    assertThat(level(silent)).isEqualTo("COLD");
    assertThat(why(silent)).isEqualTo("Nothing from the customer for 15 days");
    book(silent, "CALL", Duration.ofDays(1));
    assertThat(level(silent)).as("a call is booked").isEqualTo("WARM");

    String calls = lead("07700 904006");
    for (int i = 0; i < 3; i++) {
      assertThat(level(calls)).isEqualTo("WARM");
      done(book(calls, "CALL", Duration.ofMinutes(5)), true, 200);
    }
    assertThat(level(calls)).isEqualTo("COLD");
    assertThat(why(calls)).isEqualTo("3 calls in a row not answered");
    // One answered call starts the count again.
    done(book(calls, "CALL", Duration.ofMinutes(5)), false, 200);
    assertThat(level(calls)).isEqualTo("WARM");
    // Only a call can go unanswered.
    done(book(calls, "TEST_DRIVE", Duration.ofDays(1)), true, 422);
  }

  private void done(long activity, boolean noAnswer, int expected) {
    assertThat(
            exec.post(CRM + "/activities/" + activity + "/complete", Map.of("noAnswer", noAnswer))
                .getStatusCode()
                .value())
        .isEqualTo(expected);
  }

  @Test
  @DisplayName(
      "a mark made by hand wins for 7 days, is logged without its words, and can be handed back")
  void markedByHand() throws Exception {
    String lead = lead("07700 904007");
    assertThat(mark(exec, lead, "HOT", null)).isEqualTo(200);
    assertThat(level(lead)).isEqualTo("HOT");
    JsonNode info = detail(lead).get("temperatureInfo");
    assertThat(info.get("marked").asBoolean()).isTrue();
    assertThat(info.get("why").asText()).startsWith("Marked by ");
    assertThat(
            Duration.between(
                Instant.parse(info.get("markedAt").asText()),
                Instant.parse(info.get("until").asText())))
        .isEqualTo(Duration.ofDays(7));

    // Hot to cold needs a reason (CRM-R-99).
    assertThat(mark(exec, lead, "COLD", "  ")).isEqualTo(422);
    assertThat(mark(exec, lead, "BOILING", null)).isEqualTo(422);
    assertThat(level(lead)).isEqualTo("HOT");
    assertThat(mark(exec, lead, "COLD", "Bought elsewhere maybe")).isEqualTo(200);
    assertThat(level(lead)).isEqualTo("COLD");
    assertThat(
            jdbc.queryForList(
                "SELECT changes::text FROM audit_logs WHERE action = 'LEAD_TEMPERATURE_CHANGED'"
                    + " ORDER BY id",
                String.class))
        .hasSize(2)
        .noneMatch(c -> c.contains("elsewhere"))
        .last()
        .asString()
        .contains("HOT", "COLD", "reasonGiven");

    // Seven days later the rules decide again.
    jdbc.update(
        "UPDATE leads SET temperature_set_at = now() - interval '7 days' WHERE public_id::text = ?",
        lead);
    assertThat(level(lead)).isEqualTo("WARM");

    mark(exec, lead, "HOT", null);
    assertThat(mark(exec, lead, null, null)).isEqualTo(200);
    assertThat(level(lead)).isEqualTo("WARM");
    assertThat(detail(lead).get("temperatureInfo").get("marked").asBoolean()).isFalse();
  }

  @Test
  @DisplayName("marking needs the move permission, and never reaches another dealership's lead")
  void whoMayMark() throws Exception {
    String lead = lead("07700 904008");
    HttpSession reception = as("tmp.rec" + run + "@example.test", "RECEPTIONIST");
    assertThat(mark(reception, lead, "HOT", null)).isEqualTo(403);
    assertThat(mark(asAnonymous(), lead, "HOT", null)).isIn(401, 403);

    var other = dealerships.create();
    String email = "tmp.theirs" + run + "@example.test";
    users.createActiveIn(other.id(), email, "SALES_MANAGER");
    HttpSession theirs = new HttpSession(rest, mapper);
    theirs.login(email, TestUserFactory.PASSWORD);
    assertThat(mark(theirs, lead, "HOT", null)).isEqualTo(404);
    assertThat(level(lead)).isEqualTo("WARM");
  }
}
