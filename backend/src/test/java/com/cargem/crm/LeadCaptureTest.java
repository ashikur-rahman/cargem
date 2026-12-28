package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.StageMoves;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * The one capture path for an enquiry (MD-14, EP-LBC-003): a lead may exist without a customer, an
 * uncertain match is never merged, a repeat enquiry is attached to the open lead it repeats, every
 * arrival is a source touch, and stock is linked only on a confirmed match.
 */
@Tag("integration")
class LeadCaptureTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String CUSTOMERS = "/api/v1/crm/customers";
  private static final AtomicInteger RUN = new AtomicInteger();

  private HttpSession staff;
  private String tag;

  @BeforeEach
  void signIn() {
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    jdbc.update("DELETE FROM vehicles WHERE stock_id LIKE 'T-%'");
    int run = RUN.incrementAndGet();
    staff = as("capture.staff" + run + "@example.test", "SALES_MANAGER");
    tag = UUID.randomUUID().toString().substring(0, 8);
  }

  @Test
  @DisplayName("an enquiry with no phone or email is a lead without a customer, kept as received")
  void leadWithoutContactHasNoCustomer() throws Exception {
    ResponseEntity<String> created =
        staff.post(
            LEADS,
            "{\"firstName\":\"Sam\",\"vehicleRegistration\":\"ab12 cde\",\"sourceCode\":\"AUTOTRADER\"}");
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);
    JsonNode lead = mapper.readTree(created.getBody());

    assertThat(lead.get("outcome").asText()).isEqualTo("CREATED");
    assertThat(lead.has("customerPublicId")).isFalse();
    assertThat(lead.get("customerMatch").asText()).isEqualTo("NONE");
    assertThat(lead.get("intakeFirstName").asText()).isEqualTo("Sam");
    assertThat(lead.get("vehicleRegistration").asText()).isEqualTo("AB12CDE");
    assertThat(lead.get("customerName").asText()).isEqualTo("Sam");
    assertThat(lead.get("stockVehicleLinked").asBoolean()).isFalse();
    assertThat(lead.get("sourceTouches")).hasSize(1);
    assertThat(lead.get("sourceTouches").get(0).get("channel").asText()).isEqualTo("STAFF");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class)).isZero();
  }

  @Test
  @DisplayName("an enquiry with nothing to identify it is refused")
  void emptyEnquiryIsRefused() {
    assertThat(staff.problem(staff.post(LEADS, "{\"lastName\":\"Only\"}")).code())
        .isEqualTo("VALIDATION_FAILED");
  }

  @Test
  @DisplayName(
      "a new email creates a customer; the same email again, about another car from another"
          + " source, goes onto that customer's open lead: no second profile, no second lead"
          + " (ADR-135 rule 2)")
  void secondEnquiryGoesOntoTheOpenLead() throws Exception {
    JsonNode first = create("Alex", email(), null, "AB12CDE", "AUTOTRADER");
    ResponseEntity<String> again =
        staff.post(LEADS, body("Alex", email().toUpperCase(), null, "XY34ZZZ", "CARGURUS"));
    assertThat(again.getStatusCode().value()).as(again.getBody()).isEqualTo(200);
    JsonNode second = mapper.readTree(again.getBody());

    assertThat(first.get("customerMatch").asText()).isEqualTo("CREATED");
    assertThat(second.get("outcome").asText()).isEqualTo("ATTACHED");
    assertThat(second.get("publicId").asText()).isEqualTo(first.get("publicId").asText());
    assertThat(second.get("customerPublicId").asText())
        .isEqualTo(first.get("customerPublicId").asText());
    // 2a: the first source and registration stay primary; the new ones are on the lead too.
    assertThat(second.get("sourceCode").asText()).isEqualTo("AUTOTRADER");
    assertThat(second.get("vehicleRegistration").asText()).isEqualTo("AB12CDE");
    assertThat(second.get("registrations").findValuesAsText("vrm"))
        .containsExactly("AB12CDE", "XY34ZZZ");
    assertThat(second.get("sourceTouches").findValuesAsText("sourceCode"))
        .containsExactly("AUTOTRADER", "CARGURUS");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(1);
  }

  @Test
  @DisplayName(
      "after a lead is lost or won, the customer's next enquiry is a new lead on the same profile,"
          + " its own source and registration primary, even for the same car (ADR-135 rule 3)")
  void afterALeadClosesTheNextEnquiryIsANewLead() throws Exception {
    JsonNode first = create("Sam", email(), null, "AB12CDE", "AUTOTRADER");
    ResponseEntity<String> lost =
        staff.post(
            LEADS + "/" + first.get("publicId").asText() + "/lost",
            "{\"reasonCode\":\"" + anyLostReason() + "\"}");
    assertThat(lost.getStatusCode().value()).as(lost.getBody()).isEqualTo(200);

    JsonNode second = create("Sam", email(), null, "AB12CDE", "CARGURUS");
    assertThat(second.get("outcome").asText()).isEqualTo("CREATED");
    assertThat(second.get("customerMatch").asText()).isEqualTo("MATCHED");
    assertThat(second.get("publicId").asText()).isNotEqualTo(first.get("publicId").asText());
    assertThat(second.get("customerPublicId").asText())
        .isEqualTo(first.get("customerPublicId").asText());
    assertThat(second.get("sourceCode").asText()).isEqualTo("CARGURUS");
    assertThat(second.get("vehicleRegistration").asText()).isEqualTo("AB12CDE");

    // Won is the same: the customer may want another car.
    jdbc.update(
        "UPDATE leads SET won_at = now() WHERE public_id = ?::uuid",
        second.get("publicId").asText());
    JsonNode third = create("Sam", email(), null, "XY34ZZZ", "WEBSITE");
    assertThat(third.get("outcome").asText()).isEqualTo("CREATED");
    assertThat(third.get("sourceCode").asText()).isEqualTo("WEBSITE");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(DISTINCT customer_id) || '/' || count(*) FROM leads", String.class))
        .isEqualTo("1/3");

    // LEAD-R-27: the salesperson sees every vehicle the customer has asked about.
    assertThat(third.get("customerEnquiries")).hasSize(3);
    assertThat(third.get("customerEnquiries").findValuesAsText("vehicleRegistration"))
        .containsExactlyInAnyOrder("AB12CDE", "AB12CDE", "XY34ZZZ");
  }

  @Test
  @DisplayName("a repeat enquiry for the same open lead is attached, keeping its first source")
  void repeatEnquiryIsAttached() throws Exception {
    JsonNode first = create("Jo", email(), null, "AB12CDE", "AUTOTRADER");

    ResponseEntity<String> again =
        staff.post(LEADS, body("Jo", email(), null, "AB12 CDE", "WEBSITE"));
    assertThat(again.getStatusCode().value()).as(again.getBody()).isEqualTo(200);
    JsonNode attached = mapper.readTree(again.getBody());

    assertThat(attached.get("outcome").asText()).isEqualTo("ATTACHED");
    assertThat(attached.get("publicId").asText()).isEqualTo(first.get("publicId").asText());
    assertThat(attached.get("sourceCode").asText()).isEqualTo("AUTOTRADER");
    assertThat(attached.get("sourceTouches").findValuesAsText("sourceCode"))
        .containsExactly("AUTOTRADER", "WEBSITE");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(1);
  }

  @Test
  @DisplayName("an enquiry matching two customers links neither and changes neither (LEAD-R-12)")
  void ambiguousMatchMergesNothing() throws Exception {
    String byEmail = customer("One", email(), "07700900001");
    String byPhone = customer("Two", "other-" + email(), "07700900002");

    JsonNode lead = create("Who", email(), "07700 900002", "AB12CDE", "PHONE");

    assertThat(lead.get("customerMatch").asText()).isEqualTo("AMBIGUOUS");
    assertThat(lead.has("customerPublicId")).isFalse();
    assertThat(lead.get("intakeFirstName").asText()).isEqualTo("Who");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(2);
    assertThat(
            jdbc.queryForList(
                "SELECT first_name FROM customers WHERE public_id IN (?::uuid, ?::uuid)"
                    + " ORDER BY first_name",
                String.class,
                byEmail,
                byPhone))
        .containsExactly("One", "Two");
  }

  @Test
  @DisplayName("a registration links stock only when exactly one live vehicle has it (INT-R-48)")
  void registrationLinksStockOnlyOnConfirmedMatch() throws Exception {
    insertVehicle("AB12 CDE");

    JsonNode inStock = create("Kim", null, null, "ab12cde", "WALK_IN");
    JsonNode notInStock = create("Lee", null, null, "ZZ99ZZZ", "WALK_IN");

    assertThat(inStock.get("stockVehicleLinked").asBoolean()).isTrue();
    assertThat(notInStock.get("stockVehicleLinked").asBoolean()).isFalse();
    assertThat(notInStock.get("vehicleRegistration").asText()).isEqualTo("ZZ99ZZZ");
  }

  @Test
  @DisplayName("working a lead leaves its intake values and source rows exactly as received")
  void updatingALeadKeepsIntakeAndSources() throws Exception {
    JsonNode lead = create("Robin", null, null, "AB12CDE", "AUTOTRADER");
    String id = lead.get("publicId").asText();

    ResponseEntity<String> moved =
        staff.post(LEADS + "/" + id + "/stage", StageMoves.into("QUALIFIED"));
    assertThat(moved.getStatusCode().value()).as(moved.getBody()).isEqualTo(200);

    JsonNode after = mapper.readTree(staff.getRaw(LEADS + "/" + id).getBody());
    assertThat(after.get("stageCode").asText()).isEqualTo("QUALIFIED");
    assertThat(after.get("intakeFirstName").asText()).isEqualTo("Robin");
    assertThat(after.get("vehicleRegistration").asText()).isEqualTo("AB12CDE");
    assertThat(after.get("sourceCode").asText()).isEqualTo("AUTOTRADER");
    assertThat(after.get("sourceTouches")).hasSize(1);
    // An unknown registration created no vehicle and no stock link (MD-14).
    assertThat(jdbc.queryForObject("SELECT count(*) FROM lead_vehicles", Integer.class)).isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM vehicles WHERE registration_number = 'AB12CDE'",
                Integer.class))
        .isZero();
  }

  @Test
  @DisplayName("source touches are append-only and survive only with their lead")
  void sourceTouchesAreAppendOnly() throws Exception {
    create("Ash", email(), null, null, "EMAIL");

    assertThatThrownBy(() -> jdbc.update("UPDATE lead_source_touches SET channel = 'API'"))
        .hasMessageContaining("append-only");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM lead_source_touches"))
        .hasMessageContaining("append-only");
    // Removing the lead itself still removes its touches (the cascade is allowed).
    jdbc.update("DELETE FROM lead_stage_history");
    jdbc.update("DELETE FROM lead_assignments");
    jdbc.update("DELETE FROM leads");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM lead_source_touches", Integer.class))
        .isZero();
  }

  @Test
  @DisplayName("the customer 360 lists every enquiry and every source that touched the customer")
  void customer360ShowsEnquiriesAndSources() throws Exception {
    JsonNode first = create("Pat", email(), null, "AB12CDE", "AUTOTRADER");
    staff.post(LEADS, body("Pat", email(), null, "AB12CDE", "WEBSITE"));
    // The first lead is lost, so the next enquiry is a lead of its own (ADR-135).
    jdbc.update(
        "UPDATE leads SET lost_at = now(),"
            + " lost_reason_id = (SELECT min(id) FROM lost_reasons WHERE is_active)");
    create("Pat", email(), null, "XY34ZZZ", "CARGURUS");

    JsonNode customer =
        mapper.readTree(
            staff.getRaw(CUSTOMERS + "/" + first.get("customerPublicId").asText()).getBody());
    assertThat(customer.get("enquiries")).hasSize(2);
    assertThat(customer.get("sources").findValuesAsText("sourceCode"))
        .containsExactly("AUTOTRADER", "WEBSITE", "CARGURUS");
    assertThat(customer.get("vrms").toString()).contains("AB12CDE", "XY34ZZZ");
  }

  @Test
  @DisplayName("without crm.view_lead the customer 360 has no enquiries or sources at all")
  void customer360HidesLeadsWithoutLeadAccess() throws Exception {
    JsonNode lead = create("Pat", email(), null, "AB12CDE", "AUTOTRADER");
    HttpSession finance = as("capture.finance" + RUN.get() + "@example.test", "FINANCE_OFFICER");

    ResponseEntity<String> read =
        finance.getRaw(CUSTOMERS + "/" + lead.get("customerPublicId").asText());
    assertThat(read.getStatusCode().value()).as(read.getBody()).isEqualTo(200);
    JsonNode customer = mapper.readTree(read.getBody());
    assertThat(customer.has("enquiries")).isFalse();
    assertThat(customer.has("sources")).isFalse();
  }

  @Test
  @DisplayName("the source summary counts a lead under its first source and every touch")
  void sourceSummaryView() throws Exception {
    create("Pat", email(), null, "AB12CDE", "AUTOTRADER");
    staff.post(LEADS, body("Pat", email(), null, "AB12CDE", "WEBSITE"));

    assertThat(
            jdbc.queryForObject(
                "SELECT leads_first_source || '/' || leads_open || '/' || touches"
                    + " FROM v_lead_source_summary WHERE source_code = 'AUTOTRADER'",
                String.class))
        .isEqualTo("1/1/1");
    assertThat(
            jdbc.queryForObject(
                "SELECT leads_first_source || '/' || touches || '/' || customers_touched"
                    + " FROM v_lead_source_summary WHERE source_code = 'WEBSITE'",
                String.class))
        .isEqualTo("0/1/1");
  }

  // --- helpers ---------------------------------------------------------------

  private String anyLostReason() {
    return jdbc.queryForObject(
        "SELECT code FROM lost_reasons WHERE is_active ORDER BY code LIMIT 1", String.class);
  }

  private String email() {
    return "lead-" + tag + "@example.test";
  }

  private JsonNode create(String first, String email, String phone, String vrm, String source)
      throws Exception {
    ResponseEntity<String> created = staff.post(LEADS, body(first, email, phone, vrm, source));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);
    return mapper.readTree(created.getBody());
  }

  private String body(String first, String email, String phone, String vrm, String source)
      throws Exception {
    java.util.Map<String, String> body = new java.util.LinkedHashMap<>();
    body.put("firstName", first);
    body.put("email", email);
    body.put("phone", phone);
    body.put("vehicleRegistration", vrm);
    body.put("sourceCode", source);
    return mapper.writeValueAsString(body);
  }

  private String customer(String first, String email, String mobile) throws Exception {
    ResponseEntity<String> created =
        staff.post(
            CUSTOMERS,
            mapper.writeValueAsString(
                java.util.Map.of(
                    "firstName", first, "lastName", "Customer", "email", email, "mobile", mobile)));
    assertThat(created.getStatusCode().value()).as(created.getBody()).isEqualTo(201);
    return mapper.readTree(created.getBody()).get("publicId").asText();
  }

  private void insertVehicle(String registration) {
    jdbc.update(
        """
        INSERT INTO vehicles (stock_id, make_id, model_id, year, fuel_type, transmission, body_type,
                              colour, registration_number, dealership_id)
        SELECT 'T-' || substr(md5(random()::text), 1, 8), m.make_id, m.id, 2020, 'PETROL',
               'MANUAL', 'HATCHBACK', 'Blue', ?, d.id
        FROM vehicle_models m, dealerships d
        WHERE d.code = 'CARGEM'
        ORDER BY m.id LIMIT 1
        """,
        registration);
  }
}
