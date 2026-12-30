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
import org.springframework.http.ResponseEntity;

/** What a lead brings into a stage (ADR-145, EP-LBC-004): kept with the move, or no move. */
@Tag("integration")
class StageDetailsTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String ACTIVITIES = "/api/v1/crm/activities";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private String execEmail;
  private String managerEmail;
  private HttpSession exec;
  private HttpSession manager;
  private HttpSession reception;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    execEmail = "sd.exec" + run + "@example.test";
    managerEmail = "sd.mgr" + run + "@example.test";
    exec = as(execEmail, "SALES_EXECUTIVE");
    manager = as(managerEmail, "SALES_MANAGER");
    reception = as("sd.rec" + run + "@example.test", "RECEPTIONIST");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  // --- Commu. Started ------------------------------------------------------

  @Test
  @DisplayName(
      "Commu. Started asks how the customer was contacted; the ways and the note are in the lead's"
          + " history, and the note's words are not in the audit")
  void communicationIsAskedFor() throws Exception {
    String lead = lead(exec, "07700 903001");

    assertThat(refused(exec, lead, Map.of("stageCode", "QUALIFIED")))
        .contains("Tick how the customer was contacted");
    refused(exec, lead, contact(List.of()));
    refused(exec, lead, contact(List.of("PIGEON")));
    refused(exec, lead, contact(List.of("CALL", "PIGEON")));
    assertThat(stageOf(lead)).isEqualTo("NEW_LEAD");

    Map<String, Object> contact = new HashMap<>();
    contact.put("channels", List.of("CALL", "email", "SMS", "CALL"));
    contact.put("note", "  Wants to come on a Saturday  ");
    JsonNode moved = moved(exec, lead, Map.of("stageCode", "QUALIFIED", "contact", contact));
    assertThat(moved.get("stageCode").asText()).isEqualTo("QUALIFIED");
    JsonNode step = moved.get("stageHistory").get(0);
    assertThat(step.get("reason").asText()).isEqualTo("Contacted by email, SMS and call");
    assertThat(step.get("contactChannels").toString()).isEqualTo("[\"EMAIL\",\"SMS\",\"CALL\"]");
    assertThat(step.get("note").asText()).isEqualTo("Wants to come on a Saturday");

    String audited = lastStatusChange(lead);
    assertThat(audited).contains("EMAIL", "SMS", "CALL").doesNotContain("Saturday");
    assertThat(mapper.readTree(audited).get("note").get("changed").asBoolean()).isTrue();
  }

  // --- Reserved / Deposit --------------------------------------------------

  @Test
  @DisplayName(
      "Reserved / Deposit asks for an amount above £0 and how it was paid; it is kept with who took"
          + " it, and shows on the lead and its card")
  void depositIsAskedFor() throws Exception {
    String lead = lead(exec, "07700 903002");

    assertThat(refused(exec, lead, Map.of("stageCode", "RESERVED_DEPOSIT")))
        .contains("Enter the deposit amount and how it was paid");
    for (String amount : List.of("0", "-5", "10.005", "lots")) {
      assertThat(status(exec, lead, deposit(amount, "CASH")))
          .as(amount)
          .isBetween(400, 422)
          .isNotEqualTo(403);
    }
    refused(exec, lead, deposit("99.00", "CHEQUE"));
    refused(exec, lead, Map.of("stageCode", "RESERVED_DEPOSIT", "deposit", Map.of("amount", "99")));
    refused(
        exec, lead, Map.of("stageCode", "RESERVED_DEPOSIT", "deposit", Map.of("method", "CASH")));
    assertThat(stageOf(lead)).isEqualTo("NEW_LEAD");
    assertThat(payments()).isZero();

    // Cash is entered by a Sales Manager only (ADR-148, user 29 Dec 09:49).
    assertThat(status(exec, lead, deposit("1250.5", "CASH"))).isEqualTo(403);
    assertThat(stageOf(lead)).isEqualTo("NEW_LEAD");
    assertThat(payments()).isZero();
    JsonNode moved = moved(exec, lead, deposit("1250.5", "BANK_TRANSFER"));
    assertThat(moved.get("stageCode").asText()).isEqualTo("RESERVED_DEPOSIT");
    // The reply already carries the marker, read from the stage the lead is now in.
    assertThat(moved.get("reservation").get("amount").isTextual()).isTrue();
    assertThat(moved.get("reservation").get("amount").asText()).isEqualTo("1250.50");
    assertThat(moved.get("reservation").get("method").asText()).isEqualTo("BANK_TRANSFER");
    assertThat(moved.get("reservation").get("registration").asText()).isEqualTo("AB12CDE");
    assertThat(moved.get("stageHistory").get(0).get("reason").asText())
        .isEqualTo("£1,250.50 by bank transfer");
    assertThat(card(exec, lead).get("reservation").get("amount").asText()).isEqualTo("1250.50");

    Map<String, Object> row =
        jdbc.queryForMap("SELECT recorded_by, method, ingestion_id FROM lead_reservations");
    assertThat(row.get("recorded_by")).isEqualTo(userId(execEmail));
    assertThat(row.get("ingestion_id")).isNull();
    JsonNode audited = mapper.readTree(lastStatusChange(lead)).get("deposit");
    assertThat(audited.get("amount").asText()).isEqualTo("1250.50");
    assertThat(audited.get("method").asText()).isEqualTo("BANK_TRANSFER");
  }

  @Test
  @DisplayName(
      "a payment already on the lead is not asked for again when it is dragged back and forward;"
          + " a second one may be added")
  void depositIsNotAskedForTwice() throws Exception {
    String lead = lead(exec, "07700 903003");
    moved(exec, lead, deposit("99", "BANK_TRANSFER"));

    JsonNode back = moved(exec, lead, StageMoves.into("QUALIFIED"));
    assertThat(back.has("reservation")).as("not at a reserved stage").isFalse();
    assertThat(back.get("onRecord").get("deposit").get("amount").asText()).isEqualTo("99.00");

    JsonNode again = moved(exec, lead, Map.of("stageCode", "RESERVED_DEPOSIT"));
    assertThat(again.get("stageHistory").get(0).get("reason").asText())
        .isEqualTo("£99 already recorded");
    assertThat(payments()).isEqualTo(1);

    moved(exec, lead, StageMoves.into("QUALIFIED"));
    JsonNode more = moved(exec, lead, deposit("401", "STRIPE_LINK"));
    assertThat(more.get("reservation").get("amount").asText()).isEqualTo("401.00");
    assertThat(more.get("reservation").get("total").asText()).isEqualTo("500.00");
    assertThat(more.get("reservation").get("payments").asInt()).isEqualTo(2);
    assertThat(payments()).isEqualTo(2);
  }

  @Test
  @DisplayName("a second press is refused and takes no second payment")
  void theSameStageIsRefused() throws Exception {
    String lead = lead(exec, "07700 903004");
    moved(exec, lead, deposit("99", "CARD_MACHINE"));
    assertThat(refused(exec, lead, deposit("99", "CARD_MACHINE"))).contains("already in");
    assertThat(payments()).isEqualTo(1);
  }

  // --- Viewing and Handover ------------------------------------------------

  @Test
  @DisplayName(
      "Viewing asks for the day and time and books a Test Drive / Viewing with the lead's"
          + " salesperson, on the lead's car, where reception sees it in the diary")
  void viewingIsBooked() throws Exception {
    String lead = lead(exec, "07700 903005");
    Instant start = at(26);

    assertThat(refused(manager, lead, Map.of("stageCode", "BOOKING_VIEWING")))
        .contains("Choose the day and time of the viewing");
    refused(manager, lead, booking("BOOKING_VIEWING", start, start.minus(Duration.ofMinutes(15))));
    assertThat(stageOf(lead)).isEqualTo("NEW_LEAD");
    assertThat(bookings()).isZero();

    // The manager moves it; the viewing is still the salesperson's.
    JsonNode moved =
        moved(manager, lead, booking("BOOKING_VIEWING", start, start.plus(Duration.ofMinutes(30))));
    assertThat(moved.get("stageHistory").get(0).get("reason").asText()).startsWith("Booked for ");
    assertThat(Instant.parse(moved.get("onRecord").get("viewing").get("dueAt").asText()))
        .isEqualTo(start);

    JsonNode diary = diary(start);
    assertThat(diary).hasSize(1);
    JsonNode entry = diary.get(0);
    assertThat(entry.get("typeCode").asText()).isEqualTo("TEST_DRIVE");
    assertThat(entry.get("typeLabel").asText()).isEqualTo("Test Drive / Viewing");
    assertThat(entry.get("subject").asText()).isEqualTo("Test Drive / Viewing");
    assertThat(entry.get("leadPublicId").asText()).isEqualTo(lead);
    assertThat(entry.get("vehicleRegistration").asText()).isEqualTo("AB12CDE");
    assertThat(entry.get("responsibleUserId").asLong()).isEqualTo(userId(execEmail));
    assertThat(entry.get("onPremises").asBoolean()).isTrue();
    assertThat(Instant.parse(entry.get("dueAt").asText())).isEqualTo(start);
    // Reception marks the customer arrived, as for any other booking.
    assertThat(
            reception
                .post(ACTIVITIES + "/" + entry.get("id").asLong() + "/arrived", Map.of())
                .getStatusCode()
                .value())
        .isEqualTo(200);
  }

  @Test
  @DisplayName(
      "Handover books a vehicle handover the same way; a lead nobody has is booked with whoever"
          + " moves it")
  void handoverIsBooked() throws Exception {
    String own = lead(exec, "07700 903006");
    Instant start = at(30);
    assertThat(refused(exec, own, Map.of("stageCode", "HANDOVER")))
        .contains("Choose the day and time of the handover");
    moved(exec, own, booking("HANDOVER", start, start.plus(Duration.ofHours(1))));
    JsonNode entry = diary(start).get(0);
    assertThat(entry.get("typeCode").asText()).isEqualTo("HANDOVER");
    assertThat(entry.get("responsibleUserId").asLong()).isEqualTo(userId(execEmail));

    String nobodys = lead(exec, "07700 903007");
    Map<String, Object> nobody = new HashMap<>();
    nobody.put("userId", null);
    assertThat(manager.post(LEADS + "/" + nobodys + "/assign", nobody).getStatusCode().value())
        .isEqualTo(200);
    Instant later = at(100);
    moved(manager, nobodys, booking("HANDOVER", later, null));
    assertThat(diary(later).get(0).get("responsibleUserId").asLong())
        .isEqualTo(userId(managerEmail));
  }

  @Test
  @DisplayName(
      "a handover may carry a further payment, kept with the booking or not at all; the lead, its"
          + " card and other leads on the car then show the total, and it counts towards Won")
  void aPaymentIsTakenWithTheHandover() throws Exception {
    String lead = lead(exec, "07700 903011");
    String other = lead(manager, "07700 903012");
    moved(exec, lead, deposit("99", "CARD_MACHINE"));
    Instant start = at(30);

    // Cash is for a Sales Manager (ADR-148), and nothing is kept when either part is refused.
    assertThat(status(exec, lead, handover(start, "401", "CASH"))).isEqualTo(403);
    refused(exec, lead, handover(start, "401", "CHEQUE"));
    assertThat(status(exec, lead, handover(start, "0", "BANK_TRANSFER"))).isBetween(400, 422);
    refused(
        exec,
        lead,
        Map.of("stageCode", "HANDOVER", "deposit", Map.of("amount", "401", "method", "CASH")));
    assertThat(stageOf(lead)).isEqualTo("RESERVED_DEPOSIT");
    assertThat(payments()).isEqualTo(1);
    assertThat(bookings()).isZero();

    JsonNode moved = moved(exec, lead, handover(start, "401", "BANK_TRANSFER"));
    assertThat(moved.get("stageCode").asText()).isEqualTo("HANDOVER");
    assertThat(moved.get("stageHistory").get(0).get("reason").asText())
        .startsWith("Booked for ")
        .endsWith("; £401 by bank transfer");
    for (JsonNode marker : List.of(moved.get("reservation"), card(exec, lead).get("reservation"))) {
      assertThat(marker.get("total").asText()).isEqualTo("500.00");
      assertThat(marker.get("payments").asInt()).isEqualTo(2);
      assertThat(marker.get("amount").asText()).isEqualTo("401.00");
    }
    assertThat(moved.get("onRecord").has("neededForWon")).isFalse();
    JsonNode audited = mapper.readTree(lastStatusChange(lead));
    assertThat(audited.get("deposit").get("amount").asText()).isEqualTo("401.00");
    assertThat(audited.get("activityType").asText()).isEqualTo("HANDOVER");

    JsonNode elsewhere = card(manager, other).get("reservedElsewhere");
    assertThat(elsewhere).hasSize(1);
    assertThat(elsewhere.get(0).get("amount").asText()).isEqualTo("500.00");

    // Out and in again: the booking stands, and a payment can still be added.
    moved(exec, lead, StageMoves.into("QUALIFIED"));
    moved(
        manager,
        lead,
        Map.of("stageCode", "HANDOVER", "deposit", Map.of("amount", "50.50", "method", "CASH")));
    assertThat(bookings()).isEqualTo(1);
    assertThat(card(exec, lead).get("reservation").get("total").asText()).isEqualTo("550.50");
    // Without a payment, a handover is booked as before.
    moved(manager, other, booking("HANDOVER", at(50), null));
    assertThat(payments()).isEqualTo(3);
  }

  @Test
  @DisplayName(
      "a viewing already in the diary is not asked for again, until it is cancelled or its day has"
          + " passed")
  void bookingIsNotAskedForTwice() throws Exception {
    String lead = lead(exec, "07700 903008");
    Instant start = at(26);
    ResponseEntity<String> scheduled =
        exec.post(
            ACTIVITIES,
            Map.of("leadPublicId", lead, "typeCode", "TEST_DRIVE", "dueAt", start.toString()));
    assertThat(scheduled.getStatusCode().value()).as(scheduled.getBody()).isEqualTo(201);
    long id = mapper.readTree(scheduled.getBody()).get("id").asLong();

    JsonNode moved = moved(exec, lead, Map.of("stageCode", "BOOKING_VIEWING"));
    assertThat(moved.get("stageHistory").get(0).get("reason").asText())
        .startsWith("Already booked for ");
    assertThat(bookings()).isEqualTo(1);

    moved(exec, lead, StageMoves.into("QUALIFIED"));
    jdbc.update("UPDATE crm_activities SET due_at = now() - interval '3 days' WHERE id = ?", id);
    refused(exec, lead, Map.of("stageCode", "BOOKING_VIEWING"));
    jdbc.update("UPDATE crm_activities SET due_at = now() + interval '3 days' WHERE id = ?", id);
    assertThat(
            exec.post(ACTIVITIES + "/" + id + "/cancel", Map.of("reason", "Customer is away"))
                .getStatusCode()
                .value())
        .isEqualTo(200);
    refused(exec, lead, Map.of("stageCode", "BOOKING_VIEWING"));
  }

  // --- whose question it is ------------------------------------------------

  @Test
  @DisplayName(
      "only the stage the lead lands in asks, whatever it skipped and whatever order the stages"
          + " are in; details for another stage are refused, not dropped")
  void onlyTheStageItLandsInAsks() throws Exception {
    List<Map<String, Object>> order =
        jdbc.queryForList("SELECT id, position FROM pipeline_stages WHERE board = 'LEAD'");
    try {
      jdbc.update(
          "UPDATE pipeline_stages SET position = CASE code WHEN 'BOOKING_VIEWING' THEN 3"
              + " WHEN 'RESERVED_DEPOSIT' THEN 4 ELSE position END WHERE board = 'LEAD'");
      String lead = lead(exec, "07700 903009");
      // Straight past Commu. Started and Reserved / Deposit: only the handover is asked for.
      moved(exec, lead, StageMoves.into("HANDOVER"));
      assertThat(payments()).isZero();
      // And back: the viewing's own question.
      refused(exec, lead, Map.of("stageCode", "BOOKING_VIEWING"));
      moved(exec, lead, StageMoves.into("BOOKING_VIEWING"));
      moved(exec, lead, StageMoves.into("RESERVED_DEPOSIT"));
      assertThat(payments()).isEqualTo(1);
      // New Lead asks for nothing.
      moved(exec, lead, Map.of("stageCode", "NEW_LEAD"));

      Map<String, Object> mixed = new HashMap<>(StageMoves.into("QUALIFIED"));
      mixed.put("deposit", Map.of("amount", "50.00", "method", "CASH"));
      assertThat(refused(exec, lead, mixed)).contains("do not belong to");
      assertThat(payments()).isEqualTo(1);
      moved(exec, lead, StageMoves.into("WON"));
    } finally {
      order.forEach(
          s ->
              jdbc.update(
                  "UPDATE pipeline_stages SET position = ? WHERE id = ?",
                  s.get("position"),
                  s.get("id")));
    }
  }

  @Test
  @DisplayName(
      "without crm.move_lead, on a colleague's lead or from another dealership, nothing moves and"
          + " nothing is paid or booked")
  void nothingIsKeptWithoutTheRight() throws Exception {
    String lead = lead(exec, "07700 903010");
    HttpSession colleague = as("sd.exec.b" + run + "@example.test", "SALES_EXECUTIVE");
    SecondDealership.Ids other = dealerships.create();
    String otherEmail = "sd.other" + run + "@example.test";
    users.createActiveIn(other.id(), otherEmail, "SYSTEM_ADMIN");
    HttpSession otherAdmin = asAnonymous();
    otherAdmin.login(otherEmail, TestUserFactory.PASSWORD);

    for (String stage : List.of("QUALIFIED", "RESERVED_DEPOSIT", "BOOKING_VIEWING", "HANDOVER")) {
      Map<String, Object> body = StageMoves.into(stage);
      assertThat(status(reception, lead, body)).as("reception " + stage).isEqualTo(403);
      assertThat(status(colleague, lead, body)).as("colleague " + stage).isIn(403, 404);
      assertThat(status(otherAdmin, lead, body)).as("other " + stage).isEqualTo(404);
    }
    assertThat(stageOf(lead)).isEqualTo("NEW_LEAD");
    assertThat(payments()).isZero();
    assertThat(bookings()).isZero();
  }

  // --- helpers -------------------------------------------------------------

  private static Map<String, Object> contact(List<String> channels) {
    return Map.of("stageCode", "QUALIFIED", "contact", Map.of("channels", channels));
  }

  private static Map<String, Object> deposit(String amount, String method) {
    return Map.of(
        "stageCode", "RESERVED_DEPOSIT", "deposit", Map.of("amount", amount, "method", method));
  }

  private static Map<String, Object> booking(String stage, Instant start, Instant end) {
    Map<String, Object> when = new HashMap<>();
    when.put("dueAt", start.toString());
    if (end != null) {
      when.put("endsAt", end.toString());
    }
    return Map.of("stageCode", stage, "booking", when);
  }

  private static Map<String, Object> handover(Instant start, String amount, String method) {
    Map<String, Object> body = new HashMap<>(booking("HANDOVER", start, null));
    body.put("deposit", Map.of("amount", amount, "method", method));
    return body;
  }

  private static Instant at(int hoursAhead) {
    return Instant.now().plus(Duration.ofHours(hoursAhead)).truncatedTo(ChronoUnit.MINUTES);
  }

  private String lead(HttpSession who, String phone) throws Exception {
    ResponseEntity<String> created =
        who.post(
            LEADS,
            Map.of(
                "phone",
                phone,
                "sourceCode",
                "WEBSITE",
                "firstName",
                "Sam",
                "vehicleRegistration",
                "AB12 CDE"));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);
    return mapper.readTree(created.getBody()).get("publicId").asText();
  }

  private int status(HttpSession who, String lead, Map<String, Object> body) {
    return who.post(LEADS + "/" + lead + "/stage", body).getStatusCode().value();
  }

  private JsonNode moved(HttpSession who, String lead, Map<String, Object> body) throws Exception {
    ResponseEntity<String> r = who.post(LEADS + "/" + lead + "/stage", body);
    assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(200);
    return mapper.readTree(r.getBody());
  }

  /** The refusal's body. */
  private String refused(HttpSession who, String lead, Map<String, Object> body) {
    ResponseEntity<String> r = who.post(LEADS + "/" + lead + "/stage", body);
    assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(422);
    return r.getBody();
  }

  private String stageOf(String lead) throws Exception {
    return mapper.readTree(manager.getRaw(LEADS + "/" + lead).getBody()).get("stageCode").asText();
  }

  private JsonNode card(HttpSession who, String lead) throws Exception {
    for (JsonNode column :
        mapper.readTree(who.getRaw("/api/v1/crm/board").getBody()).get("columns")) {
      for (JsonNode c : column.get("leads")) {
        if (c.get("publicId").asText().equals(lead)) {
          return c;
        }
      }
    }
    throw new AssertionError("no card for " + lead);
  }

  /** Reception's diary for the hours around a time. */
  private JsonNode diary(Instant around) throws Exception {
    return mapper.readTree(
        reception
            .getRaw(
                "/api/v1/crm/diary?from="
                    + around.minus(Duration.ofHours(1))
                    + "&to="
                    + around.plus(Duration.ofHours(1)))
            .getBody());
  }

  private String lastStatusChange(String lead) {
    return jdbc.queryForObject(
        "SELECT a.changes::text FROM audit_logs a JOIN leads l ON l.id = a.entity_id"
            + " WHERE a.entity_type = 'LEAD' AND a.action = 'STATUS_CHANGED'"
            + " AND l.public_id = ?::uuid ORDER BY a.id DESC LIMIT 1",
        String.class,
        lead);
  }

  private int payments() {
    return jdbc.queryForObject("SELECT count(*) FROM lead_reservations", Integer.class);
  }

  private int bookings() {
    return jdbc.queryForObject("SELECT count(*) FROM crm_activities", Integer.class);
  }

  private long userId(String email) {
    return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
  }
}
