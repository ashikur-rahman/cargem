package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.integration.internal.service.ReservationBackfill;
import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.StageMoves;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

/**
 * A reservation email (ADR-136, client 2026-12-21): the ClickDealer "A customer made a
 * reservation!" email moves the customer's open lead forward to Reserved / Deposit and marks it
 * "£99 reserved"; every other open lead on that registration is told, without naming the customer.
 * Forward only, never a closed lead, and no stock vehicle is reserved.
 */
@Tag("integration")
class LeadReservationTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String BOARD = "/api/v1/crm/board";
  private static final String MOCK = "/api/v1/integrations/email/mock";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private ReservationBackfill backfill;

  private int run;
  private HttpSession admin;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    jdbc.execute(
        "TRUNCATE TABLE integration_ingestion, integration_connectors, leads, customers"
            + " RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    admin = as("res.admin" + run + "@example.test", "SYSTEM_ADMIN");
    manager = as("res.manager" + run + "@example.test", "SALES_MANAGER");
  }

  @Test
  @DisplayName(
      "a reservation email moves the customer's open lead to Reserved / Deposit as a system move"
          + " and marks it with the amount; the same email again changes nothing")
  void reservationMovesTheOpenLeadForward() throws Exception {
    String lead = create("Robin", "robin.fixture@example.com", "FX19CDR");

    JsonNode item = upload(reservationEmail("res-a" + run));
    assertThat(item.get("state").asText()).isEqualTo("IMPORTED");
    assertThat(item.get("leadOutcome").asText()).isEqualTo("ATTACHED");
    assertThat(item.get("leadPublicId").asText()).isEqualTo(lead);

    JsonNode detail = detail(manager, lead);
    assertThat(detail.get("stageCode").asText()).isEqualTo("RESERVED_DEPOSIT");
    JsonNode reservation = detail.get("reservation");
    assertThat(reservation.get("registration").asText()).isEqualTo("FX19CDR");
    // Money is a string with two places (AGENTS §6.3).
    assertThat(reservation.get("amount").isTextual()).isTrue();
    assertThat(reservation.get("amount").asText()).isEqualTo("99.00");
    assertThat(reservation.get("reservedAt").asText()).isEqualTo("2026-12-14T17:22:00Z");
    JsonNode move = detail.get("stageHistory").get(0);
    assertThat(move.get("fromStageCode").asText()).isEqualTo("NEW_LEAD");
    assertThat(move.get("toStageCode").asText()).isEqualTo("RESERVED_DEPOSIT");
    assertThat(move.get("reason").asText()).isEqualTo("Reservation email");
    assertThat(move.has("actorUserId")).as("a system move has no actor").isFalse();
    assertThat(move.has("actorName")).isFalse();
    assertThat(move.get("siteName").asText()).isNotBlank();
    assertThat(detail.get("reservedElsewhere")).isEmpty();
    assertThat(card(manager, lead).get("reservation").get("amount").asText()).isEqualTo("99.00");
    assertThat(statusChanges(lead)).isEqualTo(1);

    // The same message again is the same item: nothing more is recorded or moved.
    JsonNode again = upload(reservationEmail("res-a" + run));
    assertThat(again.get("replayed").asBoolean()).isTrue();
    assertThat(count("lead_reservations")).isEqualTo(1);
    assertThat(statusChanges(lead)).isEqualTo(1);
  }

  @Test
  @DisplayName(
      "never backwards and never a closed lead: a lead at Handover stays there; after a loss the"
          + " reservation opens a new lead, which moves")
  void forwardOnlyAndNeverAClosedLead() throws Exception {
    String lead = create("Robin", "robin.fixture@example.com", "FX19CDR");
    ok(manager.post(LEADS + "/" + lead + "/stage", StageMoves.into("HANDOVER")));

    upload(reservationEmail("res-b" + run));
    JsonNode atHandover = detail(manager, lead);
    assertThat(atHandover.get("stageCode").asText()).isEqualTo("HANDOVER");
    assertThat(atHandover.get("reservation").get("amount").asText()).isEqualTo("99.00");
    assertThat(atHandover.get("stageHistory").findValuesAsText("reason"))
        .doesNotContain("Reservation email");

    ok(manager.post(LEADS + "/" + lead + "/lost", Map.of("reasonCode", anyLostReason())));
    JsonNode item = upload(reservationEmail("res-c" + run));
    assertThat(item.get("leadOutcome").asText()).isEqualTo("CREATED");
    String later = item.get("leadPublicId").asText();
    assertThat(later).isNotEqualTo(lead);
    JsonNode newLead = detail(manager, later);
    assertThat(newLead.get("stageCode").asText()).isEqualTo("RESERVED_DEPOSIT");
    assertThat(newLead.get("stageHistory").findValuesAsText("reason"))
        .containsExactlyInAnyOrder("Reservation email", "email");

    JsonNode lost = detail(manager, lead);
    assertThat(lost.get("stageCode").asText()).isEqualTo("HANDOVER");
    assertThat(lost.has("lostAt")).isTrue();
    assertThat(lost.has("reservation")).as("a lost lead is not reserved").isFalse();
  }

  @Test
  @DisplayName(
      "every other open lead on the registration is told, primary or not, without the customer's"
          + " name; only those who may open the reserving lead get its link")
  void otherLeadsOnTheRegistrationAreTold() throws Exception {
    HttpSession samsExec = as("res.exec.a" + run + "@example.test", "SALES_EXECUTIVE");
    as("res.exec.b" + run + "@example.test", "SALES_EXECUTIVE");
    String sam = create("Sam", "sam" + run + "@example.com", "FX19CDR");
    ok(manager.post(LEADS + "/" + sam + "/assign", Map.of("userId", userId("res.exec.a" + run))));
    String kim = create("Kim", "kim" + run + "@example.com", "AB12CDE");
    ok(manager.post(LEADS + "/" + kim + "/registrations", Map.of("vrm", "FX19CDR")));
    String robin = create("Robin", "robin.fixture@example.com", "FX19CDR");
    ok(manager.post(LEADS + "/" + robin + "/assign", Map.of("userId", userId("res.exec.b" + run))));
    // Before any reservation nobody is told anything.
    assertThat(detail(manager, sam).get("reservedElsewhere")).isEmpty();

    upload(reservationEmail("res-d" + run));

    // On the board: the registration, amount and date, nothing about the other lead.
    JsonNode samsCard = card(samsExec, sam);
    assertThat(samsCard.get("reservedElsewhere")).hasSize(1);
    JsonNode onCard = samsCard.get("reservedElsewhere").get(0);
    assertThat(onCard.get("registration").asText()).isEqualTo("FX19CDR");
    assertThat(onCard.get("amount").asText()).isEqualTo("99.00");
    assertThat(onCard.has("leadPublicId")).isFalse();
    assertThat(onCard.has("assignedUserName")).isFalse();
    assertThat(onCard.get("heldBy").asText()).hasSizeLessThanOrEqualTo(4).isNotBlank();
    assertThat(samsCard.has("reservation")).isFalse();

    // On the lead page: who holds it, but neither its customer nor, for this executive, a link.
    JsonNode samsLead = detail(samsExec, sam);
    JsonNode told = samsLead.get("reservedElsewhere").get(0);
    assertThat(told.get("registration").asText()).isEqualTo("FX19CDR");
    assertThat(told.get("assignedUserName").asText()).isNotBlank();
    assertThat(told.has("leadPublicId")).isFalse();
    assertThat(samsLead.get("reservedElsewhere").toString())
        .doesNotContain("Robin")
        .doesNotContain("robin.fixture");
    assertThat(detail(manager, sam).get("reservedElsewhere").get(0).get("leadPublicId").asText())
        .isEqualTo(robin);
    // A registration that is not the primary one counts as well.
    assertThat(detail(manager, kim).get("reservedElsewhere").get(0).get("registration").asText())
        .isEqualTo("FX19CDR");
    // The reserving lead is not told about itself.
    assertThat(detail(manager, robin).get("reservedElsewhere")).isEmpty();

    // Moved back before Reserved / Deposit, it is not reserved: the markers go.
    ok(manager.post(LEADS + "/" + robin + "/stage", StageMoves.into("QUALIFIED")));
    assertThat(detail(manager, robin).has("reservation")).isFalse();
    assertThat(detail(manager, sam).get("reservedElsewhere")).isEmpty();
    // Reserved again (the email's £99 is not asked for twice, ADR-145), then lost: the other
    // leads are no longer told.
    ok(manager.post(LEADS + "/" + robin + "/stage", Map.of("stageCode", "RESERVED_DEPOSIT")));
    assertThat(detail(manager, sam).get("reservedElsewhere")).hasSize(1);
    ok(manager.post(LEADS + "/" + robin + "/lost", Map.of("reasonCode", anyLostReason())));
    assertThat(detail(manager, sam).get("reservedElsewhere")).isEmpty();
    assertThat(card(manager, sam).has("reservedElsewhere")).isFalse();
  }

  @Test
  @DisplayName(
      "several leads may reserve the same car: each moves, every card shows \"Reserved by\" the"
          + " first four letters of each holder, and a reserved lead lists the other open leads")
  void severalReservationsOnOneCar() throws Exception {
    as("res.exec.c" + run + "@example.test", "SALES_EXECUTIVE");
    as("res.exec.d" + run + "@example.test", "SALES_EXECUTIVE");
    jdbc.update(
        "UPDATE users SET first_name = 'Ashikur', last_name = 'Rahman' WHERE username = ?",
        "res.exec.c" + run);
    jdbc.update(
        "UPDATE users SET first_name = 'Jo', last_name = 'Lee' WHERE username = ?",
        "res.exec.d" + run);
    String robin = create("Robin", "robin.fixture@example.com", "FX19CDR");
    ok(manager.post(LEADS + "/" + robin + "/assign", Map.of("userId", userId("res.exec.c" + run))));
    String sam = create("Sam", "sam" + run + "@example.com", "FX19CDR");
    ok(manager.post(LEADS + "/" + sam + "/assign", Map.of("userId", userId("res.exec.d" + run))));
    String kim = create("Kim", "kim" + run + "@example.com", "FX19CDR");

    upload(reservationEmail("res-j" + run));
    upload(reservationEmail("res-k" + run).replace("robin.fixture@", "sam" + run + "@"));

    // Both reservations stand and both leads move: nothing refuses a second one.
    assertThat(count("lead_reservations")).isEqualTo(2);
    assertThat(detail(manager, robin).get("stageCode").asText()).isEqualTo("RESERVED_DEPOSIT");
    assertThat(detail(manager, sam).get("stageCode").asText()).isEqualTo("RESERVED_DEPOSIT");

    // Kim's card shows both, newest first; each reserved card shows the other.
    assertThat(card(manager, kim).get("reservedElsewhere").findValuesAsText("heldBy"))
        .containsExactly("Jo", "Ashi");
    assertThat(card(manager, robin).get("reservedElsewhere").findValuesAsText("heldBy"))
        .containsExactly("Jo");
    assertThat(card(manager, sam).get("reservedElsewhere").findValuesAsText("heldBy"))
        .containsExactly("Ashi");

    // Robin's lead page lists the other open leads on FX19CDR, never their customers.
    JsonNode open = detail(manager, robin).get("openElsewhere");
    assertThat(open).hasSize(2);
    assertThat(open.findValuesAsText("registration")).containsOnly("FX19CDR");
    assertThat(open.get(0).get("leadPublicId").asText()).isEqualTo(kim);
    assertThat(open.get(0).get("reserved").asBoolean()).isFalse();
    // Kim's lead is held by the manager who created it: four letters at most.
    assertThat(open.get(0).get("heldBy").asText()).isNotBlank().hasSizeLessThanOrEqualTo(4);
    assertThat(open.get(1).get("heldBy").asText()).isEqualTo("Jo");
    assertThat(open.get(1).get("reserved").asBoolean()).isTrue();
    assertThat(open.toString()).doesNotContain("Sam").doesNotContain("Kim");
    // A lead that is not reserved lists the others on its own registration too (user 22 Dec).
    JsonNode kims = detail(manager, kim).get("openElsewhere");
    assertThat(kims).hasSize(2);
    assertThat(kims.findValuesAsText("reserved")).containsOnly("true");
    assertThat(kims.toString()).doesNotContain("Robin").doesNotContain("Sam");
    // A lost lead drops out of the others' lists, and has none of its own.
    ok(manager.post(LEADS + "/" + kim + "/lost", Map.of("reasonCode", anyLostReason())));
    assertThat(detail(manager, robin).get("openElsewhere")).hasSize(1);
    assertThat(detail(manager, kim).get("openElsewhere")).isEmpty();
  }

  @Test
  @DisplayName(
      "one £99 counts once however many emails report it (ADR-162): the deposit says when; another"
          + " amount or another car is another payment")
  void oneReservationReportedTwiceCountsOnce() throws Exception {
    String lead = create("Robin", "robin.fixture@example.com", "FX19CDR");
    upload(reservationEmail("res-l" + run));
    upload(reservationEmail("res-m" + run));

    JsonNode twice = detail(manager, lead);
    assertThat(twice.get("reservation").get("total").asText()).isEqualTo("99.00");
    assertThat(twice.get("reservation").get("payments").asInt()).isEqualTo(1);
    // The £99 is the reservation: Won still needs £401 besides it (ADR-148).
    assertThat(twice.get("onRecord").get("neededForWon").asText()).isEqualTo("401.00");
    assertThat(twice.get("deposits")).hasSize(1);
    assertThat(twice.get("deposits").get(0).get("emailReports")).hasSize(1);
    assertThat(count("lead_reservations")).as("neither email is dropped").isEqualTo(2);

    upload(reservationEmail("res-n" + run).replace("£99", "£150"));
    upload(reservationEmail("res-o" + run).replace("FX19CDR", "AB12CDE"));
    JsonNode more = detail(manager, lead);
    assertThat(more.get("reservation").get("total").asText()).isEqualTo("348.00");
    assertThat(more.get("deposits")).hasSize(3);
    assertThat(more.get("deposits").findValuesAsText("registration"))
        .containsExactlyInAnyOrder("FX19CDR", "FX19CDR", "AB12CDE");
  }

  @Test
  @DisplayName(
      "a £99 typed in before its email arrives is the same payment (ADR-162): it stays as typed and"
          + " Won asks for the rest")
  void aTypedReservationAndItsEmailAreOnePayment() throws Exception {
    String lead = create("Robin", "robin.fixture@example.com", "FX19CDR");
    String stage = LEADS + "/" + lead + "/stage";
    ok(manager.post(stage, StageMoves.into("RESERVED_DEPOSIT")));
    upload(reservationEmail("res-p" + run));

    JsonNode one = detail(manager, lead);
    assertThat(one.get("reservation").get("total").asText()).isEqualTo("99.00");
    assertThat(one.get("reservation").get("method").asText()).isEqualTo("CARD_MACHINE");
    assertThat(one.get("deposits")).hasSize(1);
    assertThat(one.get("deposits").get(0).get("emailReports")).hasSize(1);

    Map<String, Object> short99 =
        Map.of("stageCode", "WON", "deposit", Map.of("amount", "302.00", "method", "CARD_MACHINE"));
    assertThat(manager.post(stage, short99).getStatusCode().value()).isEqualTo(422);
    ok(manager.post(stage, StageMoves.into("WON")));
    assertThat(detail(manager, lead).get("reservation").get("total").asText()).isEqualTo("500.00");
  }

  @Test
  @DisplayName(
      "a payment typed over fewer payments than the lead has by now is refused and nothing is kept"
          + " (ADR-162)")
  void aPaymentTypedOverAnOldFigureIsRefused() throws Exception {
    String lead = create("Robin", "robin.fixture@example.com", "FX19CDR");
    String stage = LEADS + "/" + lead + "/stage";
    upload(reservationEmail("res-q" + run));

    ResponseEntity<String> late = manager.post(stage, won(0));
    assertThat(late.getStatusCode().value()).as(late.getBody()).isEqualTo(412);
    assertThat(late.getBody()).contains("The payments on this lead changed");
    assertThat(count("lead_reservations")).isEqualTo(1);
    assertThat(detail(manager, lead).get("stageCode").asText()).isEqualTo("RESERVED_DEPOSIT");

    ok(manager.post(stage, won(1)));
    assertThat(count("lead_reservations")).isEqualTo(2);
  }

  private static Map<String, Object> won(int paymentsSeen) {
    return Map.of(
        "stageCode",
        "WON",
        "deposit",
        Map.of("amount", "401.00", "method", "CARD_MACHINE", "paymentsSeen", paymentsSeen));
  }

  @Test
  @DisplayName("an enquiry email with no reservation records none and moves nothing")
  void anEnquiryIsNotAReservation() throws Exception {
    String lead = create("Robin", "robin.fixture@example.com", "FX19CDR");
    String enquiry =
        reservationEmail("res-e" + run)
            .replace(
                "Subject: A customer made a reservation!", "Subject: A customer made an enquiry!")
            .replace("A customer made a reservation!", "A customer made an enquiry!");
    upload(enquiry);
    assertThat(detail(manager, lead).get("stageCode").asText()).isEqualTo("NEW_LEAD");
    assertThat(count("lead_reservations")).isZero();
  }

  @Test
  @DisplayName(
      "the backfill applies reservation emails received before they were read, once each: an open"
          + " lead moves on, a lead a person moved since keeps its stage, a lost lead stays lost")
  void earlierReservationEmailsAreAppliedOnce() throws Exception {
    String robin = create("Robin", "robin.fixture@example.com", "FX19CDR");
    upload(reservationEmail("res-f" + run));
    String sam = create("Sam", "sam" + run + "@example.com", "AB12CDE");
    upload(reservationEmail("res-g" + run).replace("robin.fixture@", "sam" + run + "@"));
    String kim = create("Kim", "kim" + run + "@example.com", "CD34EFG");
    upload(reservationEmail("res-h" + run).replace("robin.fixture@", "kim" + run + "@"));
    upload(
        reservationEmail("res-i" + run)
            .replace(
                "Subject: A customer made a reservation!", "Subject: A customer made an enquiry!")
            .replace("A customer made a reservation!", "A customer made an enquiry!"));
    // As before reservation emails were read: each email on its lead, nothing recorded or moved.
    for (String lead : List.of(robin, sam, kim)) {
      asBefore(lead);
    }
    // Since the emails arrived, a person moved Sam's lead, and Kim's lead was lost.
    ok(manager.post(LEADS + "/" + sam + "/stage", StageMoves.into("QUALIFIED")));
    ok(manager.post(LEADS + "/" + kim + "/lost", Map.of("reasonCode", anyLostReason())));
    assertThat(count("lead_reservations")).isZero();

    ReservationBackfill.Result result = backfill.backfill();
    assertThat(result.checked()).isEqualTo(4);
    assertThat(result.recorded()).isEqualTo(3);

    JsonNode robins = detail(manager, robin);
    assertThat(robins.get("stageCode").asText()).isEqualTo("RESERVED_DEPOSIT");
    assertThat(robins.get("reservation").get("amount").asText()).isEqualTo("99.00");
    JsonNode move = robins.get("stageHistory").get(0);
    assertThat(move.get("reason").asText()).isEqualTo("Reservation email");
    assertThat(move.has("actorUserId")).isFalse();
    JsonNode sams = detail(manager, sam);
    assertThat(sams.get("stageCode").asText()).as("moved by a person since").isEqualTo("QUALIFIED");
    assertThat(sams.has("reservation")).as("recorded, but not at a reserved stage").isFalse();
    JsonNode kims = detail(manager, kim);
    assertThat(kims.has("lostAt")).isTrue();
    assertThat(kims.get("stageCode").asText()).isEqualTo("NEW_LEAD");
    assertThat(count("lead_reservations")).isEqualTo(3);

    // Run again: every email is recorded already, so nothing changes.
    assertThat(backfill.backfill().recorded()).isZero();
    assertThat(count("lead_reservations")).isEqualTo(3);
    assertThat(detail(manager, robin).get("stageHistory").findValuesAsText("reason"))
        .containsOnlyOnce("Reservation email");
  }

  // --- helpers ---------------------------------------------------------------

  /** The lead as it was before reservation emails were read: its email on it, nothing recorded. */
  private void asBefore(String lead) {
    jdbc.update(
        "DELETE FROM lead_reservations r USING leads l WHERE l.id = r.lead_id"
            + " AND l.public_id = ?::uuid",
        lead);
    jdbc.update(
        "DELETE FROM lead_stage_history h USING leads l WHERE l.id = h.lead_id"
            + " AND l.public_id = ?::uuid AND h.reason = 'Reservation email'",
        lead);
    jdbc.update(
        "UPDATE leads l SET stage_id = s.id FROM pipeline_stages s"
            + " WHERE s.dealership_id = l.dealership_id AND s.board = 'LEAD'"
            + " AND s.code = 'NEW_LEAD' AND l.public_id = ?::uuid",
        lead);
  }

  private String create(String firstName, String email, String vrm) throws Exception {
    ResponseEntity<String> created =
        manager.post(
            LEADS,
            Map.of(
                "firstName",
                firstName,
                "email",
                email,
                "vehicleRegistration",
                vrm,
                "sourceCode",
                "WEBSITE"));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);
    return mapper.readTree(created.getBody()).get("publicId").asText();
  }

  private JsonNode detail(HttpSession who, String lead) throws Exception {
    ResponseEntity<String> read = who.getRaw(LEADS + "/" + lead);
    assertThat(read.getStatusCode().value()).as(read.getBody()).isEqualTo(200);
    return mapper.readTree(read.getBody());
  }

  /** The lead's card on the caller's board. */
  private JsonNode card(HttpSession who, String lead) throws Exception {
    JsonNode board = mapper.readTree(who.getRaw(BOARD).getBody());
    for (JsonNode column : board.get("columns")) {
      for (JsonNode c : column.get("leads")) {
        if (c.get("publicId").asText().equals(lead)) {
          return c;
        }
      }
    }
    throw new AssertionError("no card for " + lead);
  }

  private JsonNode upload(String content) throws Exception {
    ResponseEntity<String> response =
        admin.post(
            MOCK,
            Map.of(
                "fileName",
                "reservation.eml",
                "contentBase64",
                Base64.getEncoder().encodeToString(content.getBytes(StandardCharsets.ISO_8859_1))));
    assertThat(response.getStatusCode().value()).as(response.getBody()).isEqualTo(200);
    return mapper.readTree(response.getBody());
  }

  /** The ClickDealer reservation fixture (Robin, FX19CDR, £99) with its own Message-ID. */
  private static String reservationEmail(String messageId) throws Exception {
    try (InputStream in =
        LeadReservationTest.class.getResourceAsStream("/lead-emails/clickdealer-reservation.eml")) {
      return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1)
          .replace("<fx-clickdealer-reservation@fixtures.example>", "<" + messageId + "@x.test>");
    }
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

  private int statusChanges(String lead) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_logs a JOIN leads l ON l.id = a.entity_id"
            + " WHERE a.entity_type = 'LEAD' AND a.action = 'STATUS_CHANGED'"
            + " AND l.public_id = ?::uuid",
        Integer.class,
        lead);
  }

  private String anyLostReason() {
    return jdbc.queryForObject(
        "SELECT code FROM lost_reasons WHERE is_active ORDER BY code LIMIT 1", String.class);
  }
}
