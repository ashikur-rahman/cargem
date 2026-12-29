package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.StageMoves;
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
import org.springframework.http.ResponseEntity;

/**
 * A deposit typed wrongly is put right with a reason, and nothing is lost (ADR-146, EP-LBC-033).
 */
@Tag("integration")
class DepositCorrectionTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private String execEmail;
  private String managerEmail;
  private HttpSession exec;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    execEmail = "dc.exec" + run + "@example.test";
    managerEmail = "dc.mgr" + run + "@example.test";
    exec = as(execEmail, "SALES_EXECUTIVE");
    manager = as(managerEmail, "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  @Test
  @DisplayName(
      "a manager corrects the amount and how it was paid: every screen shows the corrected figure,"
          + " and what was typed first stays in the lead's history")
  void aManagerCorrects() throws Exception {
    String lead = leadWithDeposit("07700 904001", "990", "BANK_TRANSFER");
    JsonNode typed = deposits(exec, lead).get(0);
    assertThat(typed.get("amount").asText()).isEqualTo("990.00");
    assertThat(typed.get("recordedByName").asText()).isEqualTo(nameOf(execEmail));
    assertThat(typed.get("corrections")).isEmpty();

    JsonNode after =
        corrected(manager, lead, typed, "99", "card_machine", "  One nought too many  ");

    assertThat(after.get("reservation").get("amount").isTextual()).isTrue();
    assertThat(after.get("reservation").get("amount").asText()).isEqualTo("99.00");
    assertThat(after.get("reservation").get("method").asText()).isEqualTo("CARD_MACHINE");
    assertThat(after.get("onRecord").get("deposit").get("amount").asText()).isEqualTo("99.00");
    assertThat(card(exec, lead).get("reservation").get("amount").asText()).isEqualTo("99.00");
    assertThat(after.get("stageHistory").get(0).get("reason").asText())
        .isEqualTo("£990 by bank transfer");

    assertThat(after.get("deposits")).hasSize(1);
    JsonNode now = after.get("deposits").get(0);
    assertThat(now.get("id")).isEqualTo(typed.get("id"));
    assertThat(now.get("reservedAt")).isEqualTo(typed.get("reservedAt"));
    assertThat(now.get("recordedByName").asText()).isEqualTo(nameOf(execEmail));
    assertThat(now.get("version").asLong()).isEqualTo(typed.get("version").asLong() + 1);
    assertThat(now.get("corrections")).hasSize(1);
    JsonNode kept = now.get("corrections").get(0);
    assertThat(kept.get("byName").asText()).isEqualTo(nameOf(managerEmail));
    assertThat(kept.get("reason").asText()).isEqualTo("One nought too many");
    assertThat(kept.get("oldAmount").asText()).isEqualTo("990.00");
    assertThat(kept.get("oldMethod").asText()).isEqualTo("BANK_TRANSFER");
    assertThat(kept.get("newAmount").asText()).isEqualTo("99.00");
    assertThat(kept.get("newMethod").asText()).isEqualTo("CARD_MACHINE");
    // The salesperson reads the same history.
    assertThat(deposits(exec, lead).get(0).get("corrections")).hasSize(1);
  }

  @Test
  @DisplayName(
      "the audit says who corrected it and both figures, that a reason was given, and never the"
          + " reason's words")
  void itIsAudited() throws Exception {
    String lead = leadWithDeposit("07700 904002", "990", "BANK_TRANSFER");
    corrected(manager, lead, deposits(manager, lead).get(0), "99", "CASH", "Mrs Example rang");

    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT a.actor_user_id, a.changes::text AS changes, a.reason FROM audit_logs a"
                + " JOIN leads l ON l.id = a.entity_id WHERE a.entity_type = 'LEAD'"
                + " AND a.action = 'LEAD_DEPOSIT_CORRECTED' AND l.public_id = ?::uuid",
            lead);
    assertThat(row.get("actor_user_id")).isEqualTo(userId(managerEmail));
    assertThat(String.valueOf(row)).doesNotContain("Example");
    JsonNode changes = mapper.readTree((String) row.get("changes"));
    assertThat(changes.get("from").toString()).contains("\"990.00\"", "\"BANK_TRANSFER\"");
    assertThat(changes.get("to").toString()).contains("\"99.00\"", "\"CASH\"");
    assertThat(changes.get("reasonGiven").asBoolean()).isTrue();
  }

  @Test
  @DisplayName(
      "it can be corrected again, and each correction is kept, latest first; a second person who"
          + " had not seen the first is refused")
  void everyCorrectionIsKept() throws Exception {
    String lead = leadWithDeposit("07700 904003", "990", "BANK_TRANSFER");
    JsonNode first = deposits(manager, lead).get(0);
    JsonNode second = corrected(manager, lead, first, "99", "CASH", "One nought too many");

    ResponseEntity<String> late = correct(manager, lead, first, "199", "CASH", "Looked again");
    assertThat(late.getStatusCode().value()).as(late.getBody()).isEqualTo(412);
    assertThat(deposits(manager, lead).get(0).get("amount").asText()).isEqualTo("99.00");

    JsonNode third =
        corrected(
            manager,
            lead,
            second.get("deposits").get(0),
            "99.00",
            "BANK_TRANSFER",
            "It was a transfer");
    JsonNode kept = third.get("deposits").get(0).get("corrections");
    assertThat(kept).hasSize(2);
    assertThat(kept.get(0).get("reason").asText()).isEqualTo("It was a transfer");
    assertThat(kept.get(0).get("oldAmount").asText()).isEqualTo("99.00");
    assertThat(kept.get(0).get("newMethod").asText()).isEqualTo("BANK_TRANSFER");
    assertThat(kept.get(1).get("reason").asText()).isEqualTo("One nought too many");
    assertThat(corrections()).isEqualTo(2);
  }

  @Test
  @DisplayName(
      "without a reason, with nothing changed, or with an amount or way of paying a deposit cannot"
          + " have, it is refused and stays as it was")
  void whatIsRefused() throws Exception {
    String lead = leadWithDeposit("07700 904004", "990", "BANK_TRANSFER");
    JsonNode deposit = deposits(manager, lead).get(0);

    assertThat(refused(lead, deposit, "99", "CASH", null)).contains("Give a reason");
    assertThat(refused(lead, deposit, "99", "CASH", "   ")).contains("Give a reason");
    refused(lead, deposit, "99", "CASH", "x".repeat(501));
    assertThat(refused(lead, deposit, "990.00", "BANK_TRANSFER", "Nothing to put right"))
        .contains("Change the amount or how it was paid");
    for (String amount : List.of("0", "-5", "10.005")) {
      refused(lead, deposit, amount, "CASH", "Typed wrongly");
    }
    assertThat(refused(lead, deposit, "99", "CHEQUE", "Typed wrongly"))
        .contains("card machine, bank transfer, Stripe link or cash");
    refused(lead, deposit, "99", null, "Typed wrongly");
    Map<String, Object> noVersion = body("99", "CASH", "Typed wrongly", null);
    assertThat(manager.patch(path(lead, deposit), noVersion).getStatusCode().value())
        .isEqualTo(422);

    JsonNode still = deposits(manager, lead).get(0);
    assertThat(still.get("amount").asText()).isEqualTo("990.00");
    assertThat(still.get("version")).isEqualTo(deposit.get("version"));
    assertThat(corrections()).isZero();
  }

  @Test
  @DisplayName(
      "a payment a reservation email reported is not corrected, and a deposit is only found on its"
          + " own lead")
  void onlyATypedDepositOfThisLead() throws Exception {
    String lead = leadWithDeposit("07700 904005", "990", "BANK_TRANSFER");
    JsonNode typed = deposits(manager, lead).get(0);
    String other = leadWithDeposit("07700 904006", "250", "BANK_TRANSFER");
    jdbc.update(
        "INSERT INTO lead_reservations (dealership_id, lead_id, vrm, amount, reserved_at)"
            + " SELECT dealership_id, id, vehicle_vrm, 99.00, now() + interval '1 minute'"
            + " FROM leads WHERE public_id = ?::uuid",
        other);
    JsonNode emailed = deposits(manager, other).get(0);
    assertThat(emailed.has("method")).isFalse();
    assertThat(refused(other, emailed, "98", "CASH", "Typed wrongly"))
        .contains("reservation email");

    ResponseEntity<String> elsewhere = correct(manager, other, typed, "99", "CASH", "Wrong lead");
    assertThat(elsewhere.getStatusCode().value()).as(elsewhere.getBody()).isEqualTo(404);
    assertThat(corrections()).isZero();
  }

  @Test
  @DisplayName("with two deposits, the older one is corrected and the lead still shows the latest")
  void oneOfSeveral() throws Exception {
    String lead = leadWithDeposit("07700 904007", "990", "BANK_TRANSFER");
    moved(exec, lead, StageMoves.into("QUALIFIED"));
    moved(exec, lead, deposit("401", "STRIPE_LINK"));
    JsonNode both = deposits(manager, lead);
    assertThat(both).hasSize(2);

    JsonNode after = corrected(manager, lead, both.get(1), "99", "CASH", "One nought too many");
    assertThat(after.get("reservation").get("amount").asText()).isEqualTo("401.00");
    assertThat(after.get("deposits").get(0).get("corrections")).isEmpty();
    assertThat(after.get("deposits").get(1).get("amount").asText()).isEqualTo("99.00");
    assertThat(after.get("deposits").get(1).get("corrections")).hasSize(1);
  }

  @Test
  @DisplayName("what was paid can be put right wherever the lead stands: moved back, won or lost")
  void whereverTheLeadStands() throws Exception {
    String back = leadWithDeposit("07700 904008", "990", "BANK_TRANSFER");
    moved(exec, back, StageMoves.into("QUALIFIED"));
    JsonNode onRecord =
        corrected(manager, back, deposits(manager, back).get(0), "99", "CASH", "Typed wrongly")
            .get("onRecord");
    assertThat(onRecord.get("deposit").get("amount").asText()).isEqualTo("99.00");

    String won = leadWithDeposit("07700 904009", "990", "BANK_TRANSFER");
    moved(exec, won, Map.of("stageCode", "WON"));
    JsonNode sold =
        corrected(manager, won, deposits(manager, won).get(0), "99", "CASH", "Typed wrongly");
    assertThat(sold.has("wonAt")).isTrue();
    assertThat(sold.get("reservation").get("amount").asText()).isEqualTo("99.00");

    String lost = leadWithDeposit("07700 904010", "990", "BANK_TRANSFER");
    lose(lost);
    JsonNode gone =
        corrected(manager, lost, deposits(manager, lost).get(0), "99", "CASH", "Typed wrongly");
    assertThat(gone.has("lostAt")).isTrue();
    assertThat(gone.get("deposits").get(0).get("amount").asText()).isEqualTo("99.00");
  }

  @Test
  @DisplayName("the customer's next lead shows the correction with the earlier enquiry")
  void theNextLeadShowsIt() throws Exception {
    String earlier = leadWithDeposit("07700 904011", "990", "BANK_TRANSFER");
    corrected(manager, earlier, deposits(manager, earlier).get(0), "99", "CASH", "Typed wrongly");
    lose(earlier);
    String next = lead(exec, "07700 904011");

    JsonNode previous = mapper.readTree(exec.getRaw(LEADS + "/" + next + "/previous").getBody());
    assertThat(previous).hasSize(1);
    JsonNode deposit = previous.get(0).get("deposits").get(0);
    assertThat(deposit.get("amount").asText()).isEqualTo("99.00");
    assertThat(deposit.get("corrections").get(0).get("oldAmount").asText()).isEqualTo("990.00");
    assertThat(deposit.get("corrections").get(0).get("byName").asText())
        .isEqualTo(nameOf(managerEmail));
  }

  @Test
  @DisplayName(
      "only a Sales Manager and a System Admin may: not the salesperson who typed it, nor anyone"
          + " else, and another dealership does not find it")
  void whoMay() throws Exception {
    String lead = leadWithDeposit("07700 904012", "990", "BANK_TRANSFER");
    JsonNode deposit = deposits(manager, lead).get(0);
    assertThat(
            jdbc.queryForList(
                "SELECT r.code FROM roles r JOIN role_permissions rp ON rp.role_id = r.id"
                    + " JOIN permissions p ON p.id = rp.permission_id"
                    + " WHERE p.code = 'crm.configure'",
                String.class))
        .containsExactlyInAnyOrder("SALES_MANAGER", "SYSTEM_ADMIN");

    assertThat(status(exec, lead, deposit)).as("who typed it").isEqualTo(403);
    for (String role : List.of("SALES_CONTROLLER", "RECEPTIONIST", "LOGISTICS")) {
      HttpSession other = as("dc." + role.toLowerCase() + run + "@example.test", role);
      assertThat(status(other, lead, deposit)).as(role).isEqualTo(403);
    }
    assertThat(status(asAnonymous(), lead, deposit)).as("signed out").isIn(401, 403);

    SecondDealership.Ids second = dealerships.create();
    String otherEmail = "dc.other" + run + "@example.test";
    users.createActiveIn(second.id(), otherEmail, "SYSTEM_ADMIN");
    HttpSession otherAdmin = asAnonymous();
    otherAdmin.login(otherEmail, TestUserFactory.PASSWORD);
    assertThat(status(otherAdmin, lead, deposit)).as("another dealership").isEqualTo(404);

    assertThat(deposits(manager, lead).get(0).get("amount").asText()).isEqualTo("990.00");
    assertThat(corrections()).isZero();

    HttpSession admin = as("dc.admin" + run + "@example.test", "SYSTEM_ADMIN");
    assertThat(status(admin, lead, deposit)).as("System Admin").isEqualTo(200);
  }

  // --- helpers -------------------------------------------------------------

  private static String path(String lead, JsonNode deposit) {
    return LEADS + "/" + lead + "/deposits/" + deposit.get("id").asLong();
  }

  private static Map<String, Object> body(
      String amount, String method, String reason, JsonNode version) {
    Map<String, Object> body = new HashMap<>();
    body.put("amount", amount);
    body.put("method", method);
    body.put("reason", reason);
    body.put("version", version == null ? null : version.asLong());
    return body;
  }

  private ResponseEntity<String> correct(
      HttpSession who, String lead, JsonNode deposit, String amount, String method, String reason) {
    return who.patch(path(lead, deposit), body(amount, method, reason, deposit.get("version")));
  }

  private JsonNode corrected(
      HttpSession who, String lead, JsonNode deposit, String amount, String method, String reason)
      throws Exception {
    ResponseEntity<String> r = correct(who, lead, deposit, amount, method, reason);
    assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(200);
    return mapper.readTree(r.getBody());
  }

  /** The refusal's body. */
  private String refused(
      String lead, JsonNode deposit, String amount, String method, String reason) {
    ResponseEntity<String> r = correct(manager, lead, deposit, amount, method, reason);
    assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(422);
    return r.getBody();
  }

  private int status(HttpSession who, String lead, JsonNode deposit) {
    return correct(who, lead, deposit, "99", "CASH", "Typed wrongly").getStatusCode().value();
  }

  private JsonNode deposits(HttpSession who, String lead) throws Exception {
    return mapper.readTree(who.getRaw(LEADS + "/" + lead).getBody()).get("deposits");
  }

  private String leadWithDeposit(String phone, String amount, String method) throws Exception {
    String lead = lead(exec, phone);
    moved(exec, lead, deposit(amount, method));
    return lead;
  }

  private static Map<String, Object> deposit(String amount, String method) {
    return Map.of(
        "stageCode", "RESERVED_DEPOSIT", "deposit", Map.of("amount", amount, "method", method));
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

  private JsonNode moved(HttpSession who, String lead, Map<String, Object> body) throws Exception {
    ResponseEntity<String> r = who.post(LEADS + "/" + lead + "/stage", body);
    assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(200);
    return mapper.readTree(r.getBody());
  }

  private void lose(String lead) {
    String reason =
        jdbc.queryForObject(
            "SELECT code FROM lost_reasons WHERE is_active ORDER BY id LIMIT 1", String.class);
    ResponseEntity<String> r =
        exec.post(LEADS + "/" + lead + "/lost", Map.of("reasonCode", reason));
    assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(200);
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

  private int corrections() {
    return jdbc.queryForObject("SELECT count(*) FROM lead_reservation_edits", Integer.class);
  }

  private String nameOf(String email) {
    return jdbc.queryForObject(
        "SELECT trim(concat(first_name, ' ', last_name)) FROM users WHERE email = ?",
        String.class,
        email);
  }

  private long userId(String email) {
    return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
  }
}
