package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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

/** Schedule and the shared diary (ADR-137, EP-ACT-002, EP-ACT-006…010). */
@Tag("integration")
class ScheduleTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String ACTIVITIES = "/api/v1/crm/activities";
  private static final String DIARY = "/api/v1/crm/diary";
  private static final String ARRIVALS = "/api/v1/crm/arrivals";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private String execEmail;
  private HttpSession exec;
  private HttpSession reception;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    execEmail = "sch.exec" + run + "@example.test";
    exec = as(execEmail, "SALES_EXECUTIVE");
    reception = as("sch.rec" + run + "@example.test", "RECEPTIONIST");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private JsonNode lead(HttpSession who, String phone, String vrm) throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("phone", phone);
    body.put("sourceCode", "WEBSITE");
    body.put("firstName", "Sam");
    body.put("vehicleRegistration", vrm);
    return mapper.readTree(who.post(LEADS, body).getBody());
  }

  private String customerOf(String leadPublicId) {
    return jdbc.queryForObject(
        "SELECT c.public_id::text FROM leads l JOIN customers c ON c.id = l.customer_id"
            + " WHERE l.public_id = ?::uuid",
        String.class,
        leadPublicId);
  }

  private long userId(String email) {
    return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
  }

  private static Instant at(int hoursAhead) {
    return Instant.now().plus(Duration.ofHours(hoursAhead)).truncatedTo(ChronoUnit.MINUTES);
  }

  @Test
  @DisplayName(
      "reception books a test drive on a customer: it goes onto their open lead, with the lead's"
          + " salesperson and primary car")
  void receptionBooksOnCustomer() throws Exception {
    JsonNode lead = lead(exec, "07700 902001", "AB12 CDE");
    String leadId = lead.get("publicId").asText();
    Instant start = at(3);

    Map<String, Object> body = new HashMap<>();
    body.put("customerPublicId", customerOf(leadId));
    body.put("typeCode", "TEST_DRIVE");
    body.put("dueAt", start.toString());
    body.put("endsAt", start.plus(Duration.ofMinutes(45)).toString());
    body.put("description", "Bring licence");
    var created = reception.post(ACTIVITIES, body);
    assertThat(created.getStatusCode().value()).isEqualTo(201);
    JsonNode a = mapper.readTree(created.getBody());
    assertThat(a.get("leadPublicId").asText()).isEqualTo(leadId);
    assertThat(a.get("responsibleUserId").asLong()).isEqualTo(userId(execEmail));
    assertThat(a.get("vehicleRegistration").asText()).isEqualTo("AB12CDE");
    assertThat(a.get("subject").asText()).isEqualTo("Test Drive / Viewing");
    assertThat(a.get("onPremises").asBoolean()).isTrue();
    assertThat(a.hasNonNull("createdByName")).isTrue();

    // The salesperson sees it on the lead; reception sees it in the diary.
    JsonNode onLead =
        mapper.readTree(exec.getRaw(ACTIVITIES + "?leadPublicId=" + leadId).getBody());
    assertThat(onLead).hasSize(1);
    JsonNode diary =
        mapper.readTree(
            reception
                .getRaw(
                    DIARY
                        + "?from="
                        + start.minus(Duration.ofDays(1))
                        + "&to="
                        + start.plus(Duration.ofDays(1)))
                .getBody());
    assertThat(diary).hasSize(1);
    assertThat(diary.get(0).get("customerPublicId").asText()).isEqualTo(customerOf(leadId));
    // Booking does not open the lead to reception.
    assertThat(reception.getRaw(LEADS + "/" + leadId).getStatusCode().value()).isIn(403, 404);
  }

  @Test
  @DisplayName(
      "a customer with no open lead can still be booked, by someone who chooses the person")
  void customerWithoutLead() throws Exception {
    long dealership = dealerships.cargemId();
    String customer =
        jdbc.queryForObject(
            "INSERT INTO customers (dealership_id, first_name, last_name, phone)"
                + " VALUES (?, 'Walk', 'In', '07700 902101') RETURNING public_id::text",
            String.class,
            dealership);
    // Reception finds the customer by name or phone (EP-ACT-011); a salesperson has no diary.
    JsonNode found = mapper.readTree(reception.getRaw(DIARY + "/customers?q=walk").getBody());
    assertThat(found).hasSize(1);
    assertThat(found.get(0).get("publicId").asText()).isEqualTo(customer);
    assertThat(mapper.readTree(reception.getRaw(DIARY + "/customers?q=902101").getBody()))
        .hasSize(1);
    assertThat(exec.getRaw(DIARY + "/customers?q=walk").getStatusCode().value()).isEqualTo(403);

    Map<String, Object> body = new HashMap<>();
    body.put("customerPublicId", customer);
    body.put("typeCode", "MEETING");
    body.put("dueAt", at(2).toString());

    // Reception works no follow-ups of its own, so it must say who the meeting is with.
    assertThat(reception.post(ACTIVITIES, body).getStatusCode().value()).isEqualTo(422);
    body.put("responsibleUserId", userId(execEmail));
    JsonNode a = mapper.readTree(reception.post(ACTIVITIES, body).getBody());
    assertThat(a.hasNonNull("leadPublicId")).isFalse();
    assertThat(a.get("customerPublicId").asText()).isEqualTo(customer);
    assertThat(a.get("leadName").asText()).isEqualTo("Walk In");

    JsonNode forCustomer =
        mapper.readTree(reception.getRaw(ACTIVITIES + "?customerPublicId=" + customer).getBody());
    assertThat(forCustomer).hasSize(1);
    // A salesperson cannot book on a customer whose open lead is not theirs.
    body.remove("responsibleUserId");
    assertThat(exec.post(ACTIVITIES, body).getStatusCode().value()).isEqualTo(404);
  }

  @Test
  @DisplayName(
      "reception marks the customer arrived; the salesperson sees it until they acknowledge it")
  void arrival() throws Exception {
    String leadId = lead(exec, "07700 902201", "CD34 EFG").get("publicId").asText();
    Map<String, Object> body = new HashMap<>();
    body.put("leadPublicId", leadId);
    body.put("typeCode", "HANDOVER");
    body.put("dueAt", at(1).toString());
    long id = mapper.readTree(exec.post(ACTIVITIES, body).getBody()).get("id").asLong();

    assertThat(mapper.readTree(exec.getRaw(ARRIVALS).getBody())).isEmpty();
    var arrived = reception.post(ACTIVITIES + "/" + id + "/arrived", Map.of());
    assertThat(arrived.getStatusCode().value()).isEqualTo(200);
    JsonNode a = mapper.readTree(arrived.getBody());
    assertThat(a.hasNonNull("arrivedAt")).isTrue();
    assertThat(a.hasNonNull("arrivedByName")).isTrue();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'ACTIVITY_ARRIVAL_RECORDED'"
                    + " AND entity_id = ?",
                Long.class,
                id))
        .isEqualTo(1);

    JsonNode alerts = mapper.readTree(exec.getRaw(ARRIVALS).getBody());
    assertThat(alerts).hasSize(1);
    assertThat(alerts.get(0).get("id").asLong()).isEqualTo(id);
    assertThat(exec.post(ACTIVITIES + "/" + id + "/arrival-seen", Map.of()).getStatusCode().value())
        .isEqualTo(204);
    assertThat(mapper.readTree(exec.getRaw(ARRIVALS).getBody())).isEmpty();

    // A call has no arrival.
    body.put("typeCode", "CALL");
    long call = mapper.readTree(exec.post(ACTIVITIES, body).getBody()).get("id").asLong();
    assertThat(
            reception.post(ACTIVITIES + "/" + call + "/arrived", Map.of()).getStatusCode().value())
        .isEqualTo(422);
  }

  @Test
  @DisplayName(
      "a second booking of the same car at the same time is a warning that names no customer")
  void vehicleClash() throws Exception {
    String leadId = lead(exec, "07700 902301", "EF56 GHJ").get("publicId").asText();
    Instant start = at(5);
    Map<String, Object> body = new HashMap<>();
    body.put("leadPublicId", leadId);
    body.put("typeCode", "TEST_DRIVE");
    body.put("dueAt", start.toString());
    body.put("endsAt", start.plus(Duration.ofMinutes(30)).toString());
    exec.post(ACTIVITIES, body);

    JsonNode clashes =
        mapper.readTree(
            reception
                .getRaw(
                    ACTIVITIES
                        + "/vehicle-clashes?registration=ef56ghj&from="
                        + start.plus(Duration.ofMinutes(15))
                        + "&to="
                        + start.plus(Duration.ofHours(1)))
                .getBody());
    assertThat(clashes).hasSize(1);
    assertThat(clashes.get(0).get("typeLabel").asText()).isEqualTo("Test Drive / Viewing");
    assertThat(clashes.get(0).toString()).doesNotContain("Sam");
    JsonNode none =
        mapper.readTree(
            reception
                .getRaw(
                    ACTIVITIES
                        + "/vehicle-clashes?registration=EF56GHJ&from="
                        + start.plus(Duration.ofMinutes(30)))
                .getBody());
    assertThat(none).isEmpty();

    // ADR-150 (C-4): two viewings of one car less than 48 hours apart are a warning too, before or
    // after; other bookings, and a viewing 48 hours away, are not.
    for (Duration apart : List.of(Duration.ofHours(47), Duration.ofHours(-47))) {
      JsonNode near = viewings(start.plus(apart), "&type=TEST_DRIVE");
      assertThat(near).as("%s", apart).hasSize(1);
      assertThat(near.get(0).get("sameTime").asBoolean()).isFalse();
    }
    assertThat(viewings(start, "&type=TEST_DRIVE").get(0).get("sameTime").asBoolean()).isTrue();
    assertThat(viewings(start.plus(Duration.ofHours(48)), "&type=TEST_DRIVE")).isEmpty();
    assertThat(viewings(start.plus(Duration.ofHours(47)), "&type=HANDOVER")).isEmpty();
  }

  private JsonNode viewings(Instant from, String more) throws Exception {
    return mapper.readTree(
        reception
            .getRaw(ACTIVITIES + "/vehicle-clashes?registration=EF56GHJ&from=" + from + more)
            .getBody());
  }

  @Test
  @DisplayName("the diary is refused to a salesperson, and another dealership's diary is empty")
  void diaryAccessAndIsolation() throws Exception {
    String leadId = lead(exec, "07700 902401", null).get("publicId").asText();
    Map<String, Object> body = new HashMap<>();
    body.put("leadPublicId", leadId);
    body.put("typeCode", "MEETING");
    body.put("dueAt", at(2).toString());
    long id = mapper.readTree(exec.post(ACTIVITIES, body).getBody()).get("id").asLong();
    String window = "?from=" + at(-24) + "&to=" + at(24);

    assertThat(exec.getRaw(DIARY + window).getStatusCode().value()).isEqualTo(403);
    assertThat(exec.post(ACTIVITIES + "/" + id + "/arrived", Map.of()).getStatusCode().value())
        .isEqualTo(403);
    assertThat(mapper.readTree(reception.getRaw(DIARY + window).getBody())).hasSize(1);

    var other = dealerships.create();
    users.createActiveIn(other.id(), "sch.theirs" + run + "@example.test", "RECEPTIONIST");
    HttpSession theirs = new HttpSession(rest, mapper);
    theirs.login("sch.theirs" + run + "@example.test", TestUserFactory.PASSWORD);
    assertThat(mapper.readTree(theirs.getRaw(DIARY + window).getBody())).isEmpty();
    assertThat(theirs.post(ACTIVITIES + "/" + id + "/arrived", Map.of()).getStatusCode().value())
        .isEqualTo(404);
  }

  @Test
  @DisplayName(
      "an arrival alerts the booking's owner and the Sales Controller; each dismisses their own"
          + " (ADR-138)")
  void arrivalAlertsTheControllerToo() throws Exception {
    HttpSession controller = as("sch.ctl" + run + "@example.test", "SALES_CONTROLLER");
    HttpSession manager = as("sch.mgr" + run + "@example.test", "SALES_MANAGER");
    String leadId = lead(exec, "07700 902501", "GH78 JKL").get("publicId").asText();
    Map<String, Object> body = new HashMap<>();
    body.put("leadPublicId", leadId);
    body.put("typeCode", "TEST_DRIVE");
    body.put("dueAt", at(1).toString());
    long id = mapper.readTree(exec.post(ACTIVITIES, body).getBody()).get("id").asLong();
    reception.post(ACTIVITIES + "/" + id + "/arrived", Map.of());

    assertThat(mapper.readTree(exec.getRaw(ARRIVALS).getBody())).hasSize(1);
    assertThat(mapper.readTree(controller.getRaw(ARRIVALS).getBody())).hasSize(1);
    // A Sales Manager is not told of a colleague's arrival, and cannot dismiss it.
    assertThat(mapper.readTree(manager.getRaw(ARRIVALS).getBody())).isEmpty();
    assertThat(
            manager.post(ACTIVITIES + "/" + id + "/arrival-seen", Map.of()).getStatusCode().value())
        .isEqualTo(404);

    assertThat(
            controller
                .post(ACTIVITIES + "/" + id + "/arrival-seen", Map.of())
                .getStatusCode()
                .value())
        .isEqualTo(204);
    assertThat(mapper.readTree(controller.getRaw(ARRIVALS).getBody())).isEmpty();
    assertThat(mapper.readTree(exec.getRaw(ARRIVALS).getBody())).hasSize(1);
    // Seen twice is still seen.
    assertThat(
            controller
                .post(ACTIVITIES + "/" + id + "/arrival-seen", Map.of())
                .getStatusCode()
                .value())
        .isEqualTo(204);
  }

  @Test
  @DisplayName(
      "Logistics uses the diary and can be given a handover, but not a lead or a customer profile"
          + " (ADR-138)")
  void logisticsUsesTheDiary() throws Exception {
    String logisticsEmail = "sch.log" + run + "@example.test";
    HttpSession logistics = as(logisticsEmail, "LOGISTICS");
    String leadId = lead(exec, "07700 902601", "JK90 LMN").get("publicId").asText();
    String window = "?from=" + at(-24) + "&to=" + at(24);

    Map<String, Object> body = new HashMap<>();
    body.put("customerPublicId", customerOf(leadId));
    body.put("typeCode", "HANDOVER");
    body.put("dueAt", at(3).toString());
    body.put("responsibleUserId", userId(logisticsEmail));
    var booked = reception.post(ACTIVITIES, body);
    assertThat(booked.getStatusCode().value()).as(booked.getBody()).isEqualTo(201);
    long id = mapper.readTree(booked.getBody()).get("id").asLong();

    assertThat(mapper.readTree(logistics.getRaw(DIARY + window).getBody())).hasSize(1);
    assertThat(logistics.getRaw(LEADS + "/" + leadId).getStatusCode().value()).isEqualTo(403);
    assertThat(
            logistics.getRaw("/api/v1/crm/customers/" + customerOf(leadId)).getStatusCode().value())
        .isEqualTo(403);

    reception.post(ACTIVITIES + "/" + id + "/arrived", Map.of());
    assertThat(mapper.readTree(logistics.getRaw(ARRIVALS).getBody())).hasSize(1);
  }

  @Test
  @DisplayName(
      "only reception and managers book for someone else; Logistics books as themselves (ADR-140)")
  void onlyReceptionAndManagersBookForOthers() throws Exception {
    String logisticsEmail = "sch.lg" + run + "@example.test";
    HttpSession logistics = as(logisticsEmail, "LOGISTICS");
    String customer = customerOf(lead(exec, "07700 902701", "LM12 NOP").get("publicId").asText());

    // The "With" choice is offered to reception, not to Logistics.
    assertThat(
            mapper.readTree(reception.getRaw(ACTIVITIES + "/options").getBody()).get("responsible"))
        .isNotEmpty();
    assertThat(
            mapper.readTree(logistics.getRaw(ACTIVITIES + "/options").getBody()).get("responsible"))
        .isEmpty();

    Map<String, Object> body = new HashMap<>();
    body.put("customerPublicId", customer);
    body.put("typeCode", "HANDOVER");
    body.put("dueAt", at(4).toString());

    // Logistics books as themselves, even on a lead with a salesperson...
    var own = logistics.post(ACTIVITIES, body);
    assertThat(own.getStatusCode().value()).as(own.getBody()).isEqualTo(201);
    assertThat(mapper.readTree(own.getBody()).get("responsibleUserId").asLong())
        .isEqualTo(userId(logisticsEmail));

    // ...and cannot name someone else.
    body.put("dueAt", at(6).toString());
    body.put("responsibleUserId", userId(execEmail));
    assertThat(logistics.post(ACTIVITIES, body).getStatusCode().value()).isEqualTo(422);

    // Reception can.
    var forExec = reception.post(ACTIVITIES, body);
    assertThat(forExec.getStatusCode().value()).as(forExec.getBody()).isEqualTo(201);
    assertThat(mapper.readTree(forExec.getBody()).get("responsibleUserId").asLong())
        .isEqualTo(userId(execEmail));
  }

  @Test
  @DisplayName(
      "a handover is edited only with a reason, every edit is kept, and another dealership cannot"
          + " read them (ADR-139)")
  void handoverEditsNeedAReasonAndAreKept() throws Exception {
    String leadId = lead(exec, "07700 902701", "PQ12 RST").get("publicId").asText();
    Instant start = at(5);
    Map<String, Object> body = new HashMap<>();
    body.put("leadPublicId", leadId);
    body.put("typeCode", "HANDOVER");
    body.put("dueAt", start.toString());
    body.put("endsAt", start.plus(Duration.ofHours(1)).toString());
    body.put("description", "Valet first");
    var booked = exec.post(ACTIVITIES, body);
    assertThat(booked.getStatusCode().value()).as(booked.getBody()).isEqualTo(201);
    JsonNode a = mapper.readTree(booked.getBody());
    long id = a.get("id").asLong();

    Map<String, Object> edit = new HashMap<>();
    edit.put("subject", a.get("subject").asText());
    edit.put("dueAt", start.plus(Duration.ofDays(1)).toString());
    edit.put("reminderMinutes", a.get("reminderMinutes").asInt());
    edit.put("version", a.get("version").asLong());
    edit.put("vehicleRegistration", "uv34 wxy");
    // No reason: refused, nothing changes.
    assertThat(exec.patch(ACTIVITIES + "/" + id, edit).getStatusCode().value()).isEqualTo(422);
    assertThat(count("crm_activity_edits")).isZero();

    edit.put("reason", "Customer asked for Saturday");
    var saved = exec.patch(ACTIVITIES + "/" + id, edit);
    assertThat(saved.getStatusCode().value()).as(saved.getBody()).isEqualTo(200);
    JsonNode after = mapper.readTree(saved.getBody());
    assertThat(after.get("vehicleRegistration").asText()).isEqualTo("UV34WXY");
    // Moving it keeps its length, and the notes stay.
    assertThat(Instant.parse(after.get("endsAt").asText()))
        .isEqualTo(start.plus(Duration.ofDays(1)).plus(Duration.ofHours(1)));
    assertThat(after.get("description").asText()).isEqualTo("Valet first");

    JsonNode edits = mapper.readTree(exec.getRaw(ACTIVITIES + "/" + id + "/edits").getBody());
    assertThat(edits).hasSize(1);
    JsonNode e = edits.get(0);
    assertThat(e.get("reason").asText()).isEqualTo("Customer asked for Saturday");
    assertThat(Instant.parse(e.get("oldDueAt").asText())).isEqualTo(start);
    assertThat(Instant.parse(e.get("newDueAt").asText())).isEqualTo(start.plus(Duration.ofDays(1)));
    assertThat(e.get("oldVehicleRegistration").asText()).isEqualTo("PQ12RST");
    assertThat(e.get("newVehicleRegistration").asText()).isEqualTo("UV34WXY");
    assertThat(e.get("descriptionChanged").asBoolean()).isFalse();
    assertThat(e.hasNonNull("editedByName")).isTrue();

    // Reception sees the history from the diary; another dealership gets 404.
    assertThat(mapper.readTree(reception.getRaw(ACTIVITIES + "/" + id + "/edits").getBody()))
        .hasSize(1);
    var other = dealerships.create();
    users.createActiveIn(other.id(), "sch.their" + run + "@example.test", "RECEPTIONIST");
    HttpSession theirs = new HttpSession(rest, mapper);
    theirs.login("sch.their" + run + "@example.test", TestUserFactory.PASSWORD);
    assertThat(theirs.getRaw(ACTIVITIES + "/" + id + "/edits").getStatusCode().value())
        .isEqualTo(404);
  }

  private long count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
  }
}
