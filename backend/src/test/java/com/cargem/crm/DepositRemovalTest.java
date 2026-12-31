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

/** A deposit is taken off a lead with a reason, and nothing is lost (ADR-162, EP-LBC-037). */
@Tag("integration")
class DepositRemovalTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private String managerEmail;
  private HttpSession exec;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    managerEmail = "dr.mgr" + run + "@example.test";
    exec = as("dr.exec" + run + "@example.test", "SALES_EXECUTIVE");
    manager = as(managerEmail, "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  @Test
  @DisplayName(
      "a removed deposit no longer counts anywhere, the lead keeps its stage, and who removed it,"
          + " when and why stay on the lead")
  void aManagerRemoves() throws Exception {
    String lead = leadWithDeposit("07700 906001", "99");
    moved(exec, lead, StageMoves.into("QUALIFIED"));
    moved(exec, lead, deposit("250"));
    JsonNode wrong = deposits(lead).get(0);

    JsonNode after = removed(lead, wrong, "  Paid on another lead  ");

    assertThat(after.get("stageCode").asText()).isEqualTo("RESERVED_DEPOSIT");
    assertThat(after.get("reservation").get("amount").asText()).isEqualTo("99.00");
    assertThat(after.get("reservation").get("total").asText()).isEqualTo("99.00");
    assertThat(after.get("onRecord").get("neededForWon").asText()).isEqualTo("401.00");
    JsonNode gone = after.get("deposits").get(0);
    assertThat(gone.get("amount").asText()).isEqualTo("250.00");
    assertThat(gone.get("removed").get("reason").asText()).isEqualTo("Paid on another lead");
    assertThat(gone.get("removed").get("byName").asText()).isEqualTo(nameOf(managerEmail));
    assertThat(gone.get("removed").get("at").asText()).isNotBlank();
    assertThat(after.get("deposits").get(1).has("removed")).isFalse();

    // Without its last deposit the lead shows none, and a stage that needs one asks again.
    JsonNode none = removed(lead, after.get("deposits").get(1), "Paid back");
    assertThat(none.has("reservation")).isFalse();
    assertThat(none.get("onRecord").has("deposit")).isFalse();
    assertThat(none.get("deposits")).hasSize(2);
    moved(exec, lead, StageMoves.into("QUALIFIED"));
    assertThat(
            exec.post(LEADS + "/" + lead + "/stage", Map.of("stageCode", "RESERVED_DEPOSIT"))
                .getBody())
        .contains("Enter the deposit amount");
  }

  @Test
  @DisplayName(
      "a payment a reservation email reported can be removed too, and other leads on the car are no"
          + " longer told it is reserved")
  void anEmailsPaymentIsRemoved() throws Exception {
    String lead = lead("07700 906002");
    String other = lead("07700 906003");
    moved(exec, lead, StageMoves.into("HANDOVER"));
    jdbc.update(
        "INSERT INTO lead_reservations (dealership_id, lead_id, vrm, amount, reserved_at)"
            + " SELECT dealership_id, id, vehicle_vrm, 99.00, now() FROM leads"
            + " WHERE public_id = ?::uuid",
        lead);
    assertThat(detail(other).get("reservedElsewhere")).hasSize(1);
    assertThat(detail(other).get("openElsewhere").get(0).get("reserved").asBoolean()).isTrue();

    removed(lead, deposits(lead).get(0), "Reported twice");

    assertThat(detail(other).get("reservedElsewhere")).isEmpty();
    assertThat(detail(other).get("openElsewhere").get(0).get("reserved").asBoolean()).isFalse();
  }

  @Test
  @DisplayName("the audit says who removed what, that a reason was given, and never its words")
  void itIsAudited() throws Exception {
    String lead = leadWithDeposit("07700 906004", "99");
    removed(lead, deposits(lead).get(0), "Mrs Example rang");
    Map<String, Object> row =
        jdbc.queryForMap(
            "SELECT a.actor_user_id, a.changes::text AS changes, a.reason FROM audit_logs a"
                + " JOIN leads l ON l.id = a.entity_id WHERE a.entity_type = 'LEAD'"
                + " AND a.action = 'LEAD_DEPOSIT_REMOVED' AND l.public_id = ?::uuid",
            lead);
    assertThat(row.get("actor_user_id")).isEqualTo(userId(managerEmail));
    assertThat(String.valueOf(row)).doesNotContain("Example");
    JsonNode changes = mapper.readTree((String) row.get("changes"));
    assertThat(changes.get("removed").toString()).contains("\"99.00\"", "\"CARD_MACHINE\"");
    assertThat(changes.get("reasonGiven").asBoolean()).isTrue();
  }

  @Test
  @DisplayName(
      "without a reason, over figures corrected since, twice, or from another lead it is refused; a"
          + " removed deposit is not corrected")
  void whatIsRefused() throws Exception {
    String lead = leadWithDeposit("07700 906005", "990");
    JsonNode typed = deposits(lead).get(0);
    for (String reason : new String[] {null, "   ", "x".repeat(501)}) {
      assertThat(status(manager, lead, typed, reason)).isEqualTo(422);
    }
    String other = lead("07700 906006");
    assertThat(status(manager, other, typed, "Wrong lead")).isEqualTo(404);

    ResponseEntity<String> corrected = correct(lead, typed, "99");
    assertThat(corrected.getStatusCode().value()).as(corrected.getBody()).isEqualTo(200);
    assertThat(status(manager, lead, typed, "Not seen the correction")).isEqualTo(412);
    assertThat(deposits(lead).get(0).has("removed")).isFalse();

    removed(lead, deposits(lead).get(0), "Paid back");
    JsonNode gone = deposits(lead).get(0);
    assertThat(status(manager, lead, gone, "Again")).isEqualTo(422);
    assertThat(correct(lead, gone, "98").getStatusCode().value()).isEqualTo(422);
    assertThat(gone.get("corrections")).as("its correction is kept").hasSize(1);
  }

  @Test
  @DisplayName(
      "a correction decides anew which reservation emails are about the deposit: £990 put right to"
          + " £99 is the £99 an email reported, and £199 is not")
  void aCorrectionMatchesTheEmails() throws Exception {
    String lead = leadWithDeposit("07700 906007", "990");
    jdbc.update(
        "INSERT INTO lead_reservations (dealership_id, lead_id, vrm, amount, reserved_at)"
            + " SELECT dealership_id, id, vehicle_vrm, 99.00, now() - interval '1 hour' FROM leads"
            + " WHERE public_id = ?::uuid",
        lead);
    assertThat(total(lead)).isEqualTo("1089.00");

    assertThat(correct(lead, deposits(lead).get(0), "99").getStatusCode().value()).isEqualTo(200);
    assertThat(total(lead)).isEqualTo("99.00");
    assertThat(deposits(lead)).hasSize(1);
    assertThat(deposits(lead).get(0).get("emailReports")).hasSize(1);

    assertThat(correct(lead, deposits(lead).get(0), "199").getStatusCode().value()).isEqualTo(200);
    assertThat(total(lead)).isEqualTo("298.00");
    assertThat(deposits(lead)).hasSize(2);
  }

  @Test
  @DisplayName(
      "only a Sales Manager and a System Admin may, whatever stage or outcome the lead has; another"
          + " dealership does not find it")
  void whoMay() throws Exception {
    String lead = leadWithDeposit("07700 906008", "500");
    moved(exec, lead, Map.of("stageCode", "WON"));
    JsonNode deposit = deposits(lead).get(0);
    assertThat(status(exec, lead, deposit, "Mine")).as("who typed it").isEqualTo(403);
    for (String role : List.of("SALES_CONTROLLER", "RECEPTIONIST", "LOGISTICS")) {
      HttpSession other = as("dr." + role.toLowerCase() + run + "@example.test", role);
      assertThat(status(other, lead, deposit, "Mine")).as(role).isEqualTo(403);
    }
    assertThat(status(asAnonymous(), lead, deposit, "Mine")).as("signed out").isIn(401, 403);
    SecondDealership.Ids second = dealerships.create();
    String otherEmail = "dr.other" + run + "@example.test";
    users.createActiveIn(second.id(), otherEmail, "SYSTEM_ADMIN");
    HttpSession otherAdmin = asAnonymous();
    otherAdmin.login(otherEmail, TestUserFactory.PASSWORD);
    assertThat(status(otherAdmin, lead, deposit, "Mine")).as("another dealership").isEqualTo(404);
    assertThat(deposits(lead).get(0).has("removed")).isFalse();

    HttpSession admin = as("dr.admin" + run + "@example.test", "SYSTEM_ADMIN");
    assertThat(status(admin, lead, deposit, "Paid back")).as("System Admin").isEqualTo(200);
    JsonNode sold = detail(lead);
    assertThat(sold.has("wonAt")).as("still won").isTrue();
    assertThat(sold.has("reservation")).isFalse();
  }

  // --- helpers -------------------------------------------------------------

  private ResponseEntity<String> remove(
      HttpSession who, String lead, JsonNode deposit, String reason) {
    Map<String, Object> body = new HashMap<>();
    body.put("reason", reason);
    body.put("version", deposit.get("version").asLong());
    return who.post(
        LEADS + "/" + lead + "/deposits/" + deposit.get("id").asLong() + "/remove", body);
  }

  private int status(HttpSession who, String lead, JsonNode deposit, String reason) {
    return remove(who, lead, deposit, reason).getStatusCode().value();
  }

  private JsonNode removed(String lead, JsonNode deposit, String reason) throws Exception {
    ResponseEntity<String> r = remove(manager, lead, deposit, reason);
    assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(200);
    return mapper.readTree(r.getBody());
  }

  private ResponseEntity<String> correct(String lead, JsonNode deposit, String amount) {
    return manager.patch(
        LEADS + "/" + lead + "/deposits/" + deposit.get("id").asLong(),
        Map.of(
            "amount",
            amount,
            "method",
            "CARD_MACHINE",
            "reason",
            "Typed wrongly",
            "version",
            deposit.get("version").asLong()));
  }

  private String leadWithDeposit(String phone, String amount) throws Exception {
    String lead = lead(phone);
    moved(exec, lead, deposit(amount));
    return lead;
  }

  private static Map<String, Object> deposit(String amount) {
    return Map.of(
        "stageCode",
        "RESERVED_DEPOSIT",
        "deposit",
        Map.of("amount", amount, "method", "CARD_MACHINE"));
  }

  private String lead(String phone) throws Exception {
    ResponseEntity<String> created =
        exec.post(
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

  private void moved(HttpSession who, String lead, Map<String, Object> body) {
    ResponseEntity<String> r = who.post(LEADS + "/" + lead + "/stage", body);
    assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(200);
  }

  private JsonNode detail(String lead) throws Exception {
    return mapper.readTree(manager.getRaw(LEADS + "/" + lead).getBody());
  }

  private JsonNode deposits(String lead) throws Exception {
    return detail(lead).get("deposits");
  }

  private String total(String lead) throws Exception {
    return detail(lead).get("reservation").get("total").asText();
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
