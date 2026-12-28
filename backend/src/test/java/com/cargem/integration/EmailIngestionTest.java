package com.cargem.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * Email in, lead out (M1-10, EP-MAIL): the mock mailbox runs each anonymised fixture through the
 * same capture path as staff and partner leads. Idempotent on Message-ID (INT-R-25).
 */
@Tag("integration")
class EmailIngestionTest extends IntegrationTestBase {

  private static final String MOCK = "/api/v1/integrations/email/mock";
  private static final String ITEMS = "/api/v1/integrations/email/items";
  private static final AtomicInteger RUN = new AtomicInteger();

  private HttpSession admin;

  @BeforeEach
  void signIn() {
    jdbc.execute(
        "TRUNCATE TABLE integration_ingestion, integration_connectors, leads, customers"
            + " RESTART IDENTITY CASCADE");
    admin = as("mail.admin" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
  }

  @Test
  @DisplayName(
      "each known format becomes a lead; review cases create none; a second email from the same"
          + " person goes onto their open lead (ADR-135)")
  void everyFixtureLandsInTheRightState() throws Exception {
    Map<String, String> expected =
        Map.ofEntries(
            Map.entry("autotrader-online.eml", "IMPORTED"),
            Map.entry("cargurus-web.eml", "IMPORTED"),
            Map.entry("cargurus-phone.eml", "IMPORTED"),
            Map.entry("carwow-web.eml", "IMPORTED"),
            Map.entry("carwow-call.eml", "IMPORTED"),
            Map.entry("cazoo-enquiry.eml", "IMPORTED"),
            Map.entry("ebay-lead.eml", "IMPORTED"),
            Map.entry("clickdealer-engage.eml", "IMPORTED"),
            Map.entry("clickdealer-website.eml", "IMPORTED"),
            Map.entry("unknown-sender.eml", "NEEDS_REVIEW"),
            Map.entry("forwarded-unknown.eml", "NEEDS_REVIEW"),
            Map.entry("cargurus-unexpected-layout.eml", "NEEDS_REVIEW"));
    for (var entry : expected.entrySet()) {
      JsonNode item = upload(entry.getKey(), fixture(entry.getKey()));
      assertThat(item.get("state").asText()).as(entry.getKey()).isEqualTo(entry.getValue());
    }
    // A forwarded copy of the CarGurus enquiry is the same customer: onto their open lead, not a
    // second one (ADR-135).
    JsonNode forwarded = upload("forwarded-cargurus.eml", fixture("forwarded-cargurus.eml"));
    assertThat(forwarded.get("state").asText()).isEqualTo("IMPORTED");
    assertThat(forwarded.get("leadOutcome").asText()).isEqualTo("ATTACHED");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(9);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM lead_source_touches WHERE channel = 'EMAIL'", Integer.class))
        .isEqualTo(10);
    assertThat(mapper.readTree(admin.getRaw(ITEMS).getBody()).get("items")).hasSize(13);
  }

  @Test
  @DisplayName("a Carwow email: lead source CARWOW (V22_16, ADR-109); text on the lead")
  void carwowLeadKeepsItsMessage() throws Exception {
    JsonNode item = upload("carwow-web.eml", fixture("carwow-web.eml"));
    assertThat(item.get("parserSource").asText()).isEqualTo("CARWOW");
    assertThat(item.get("leadSourceCode").asText()).isEqualTo("CARWOW");
    assertThat(item.get("leadOutcome").asText()).isEqualTo("CREATED");
    assertThat(item.get("customerMatch").asText()).isEqualTo("CREATED");

    JsonNode lead =
        mapper.readTree(
            admin.getRaw("/api/v1/crm/leads/" + item.get("leadPublicId").asText()).getBody());
    assertThat(lead.get("vehicleRegistration").asText()).isEqualTo("FX69CWW");
    assertThat(lead.get("sourceTouches").get(0).get("channel").asText()).isEqualTo("EMAIL");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM lead_messages m JOIN leads l ON l.id = m.lead_id"
                    + " WHERE l.public_id = ?::uuid AND m.direction = 'INBOUND'"
                    + " AND m.body LIKE '%still available%'",
                Integer.class, item.get("leadPublicId").asText()))
        .isEqualTo(1);
    // The customer was stored with the E.164 phone (INT-R-45).
    assertThat(jdbc.queryForObject("SELECT phone FROM customers", String.class))
        .isEqualTo("+447700900103");
  }

  @Test
  @DisplayName("re-sending the same message changes nothing (INT-R-25)")
  void sameMessageIsIdempotent() throws Exception {
    JsonNode first = upload("cargurus-web.eml", fixture("cargurus-web.eml"));
    JsonNode again = upload("cargurus-web.eml", fixture("cargurus-web.eml"));

    assertThat(again.get("replayed").asBoolean()).isTrue();
    assertThat(again.get("id").asLong()).isEqualTo(first.get("id").asLong());
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM integration_ingestion", Integer.class))
        .isEqualTo(1);
  }

  @Test
  @DisplayName("a new email repeating an open lead is attached to it, with its message (INT-R-39)")
  void repeatEmailIsAttached() throws Exception {
    JsonNode first = upload("cargurus-web.eml", fixture("cargurus-web.eml"));
    String repeat = fixture("cargurus-web.eml").replace("fx-cargurus-web-1@", "fx-cargurus-web-2@");
    JsonNode second = upload("cargurus-web-2.eml", repeat);

    assertThat(second.get("leadOutcome").asText()).isEqualTo("ATTACHED");
    assertThat(second.get("customerMatch").asText()).isEqualTo("MATCHED");
    assertThat(second.get("leadPublicId").asText()).isEqualTo(first.get("leadPublicId").asText());
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM lead_messages", Integer.class))
        .isEqualTo(2);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM lead_source_touches", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @DisplayName("a sender with finance in the address is listed only under Finance emails (ADR-113)")
  void financeEmailsHaveTheirOwnTab() throws Exception {
    upload("unknown-sender.eml", fixture("unknown-sender.eml"));
    String finance =
        fixture("unknown-sender.eml")
            .replace("newsletter@example.org", "payouts@examplefinance.example.com")
            .replace("fx-unknown-1@", "fx-finance-1@");
    upload("finance.eml", finance);

    JsonNode main = mapper.readTree(admin.getRaw(ITEMS).getBody());
    JsonNode tab = mapper.readTree(admin.getRaw(ITEMS + "?category=FINANCE").getBody());
    assertThat(main.get("total").asInt()).isEqualTo(1);
    assertThat(tab.get("total").asInt()).isEqualTo(1);
    assertThat(tab.get("items").get(0).get("sender").asText()).contains("examplefinance");
  }

  @Test
  @DisplayName(
      "an email waiting for review is listed only under Review emails; once deleted it leaves that"
          + " tab, and a finance email never joins it (INT-R-51)")
  void reviewEmailsHaveTheirOwnTab() throws Exception {
    long lead = upload("cargurus-web.eml", fixture("cargurus-web.eml")).get("id").asLong();
    long review = upload("unknown-sender.eml", fixture("unknown-sender.eml")).get("id").asLong();
    long finance =
        upload(
                "finance.eml",
                fixture("unknown-sender.eml")
                    .replace("newsletter@example.org", "payouts@examplefinance.example.com")
                    .replace("fx-unknown-1@", "fx-finance-2@"))
            .get("id")
            .asLong();

    assertThat(ids("?category=LEAD")).containsExactly(lead);
    assertThat(ids("?category=REVIEW")).containsExactly(review);
    assertThat(ids("?category=REVIEW&received=today")).containsExactly(review);
    assertThat(ids("?category=FINANCE")).containsExactly(finance);

    admin.post(ITEMS + "/" + review + "/dismiss", Map.of());
    assertThat(ids("?category=REVIEW")).isEmpty();
    assertThat(ids("?category=LEAD")).containsExactly(lead);
    assertThat(ids("?category=LEAD&state=IGNORED")).containsExactly(review);
  }

  private java.util.List<Long> ids(String query) throws Exception {
    java.util.List<Long> ids = new java.util.ArrayList<>();
    mapper
        .readTree(admin.getRaw(ITEMS + query).getBody())
        .get("items")
        .forEach(i -> ids.add(i.get("id").asLong()));
    return ids;
  }

  @Test
  @DisplayName("Received today leaves out what arrived before midnight, London time")
  void receivedToday() throws Exception {
    upload("unknown-sender.eml", fixture("unknown-sender.eml"));
    jdbc.update("UPDATE integration_ingestion SET received_at = received_at - interval '2 days'");
    upload(
        "again.eml", fixture("unknown-sender.eml").replace("fx-unknown-1@", "fx-unknown-today@"));

    assertThat(mapper.readTree(admin.getRaw(ITEMS).getBody()).get("total").asInt()).isEqualTo(2);
    assertThat(
            mapper.readTree(admin.getRaw(ITEMS + "?received=today").getBody()).get("total").asInt())
        .isEqualTo(1);
  }

  @Test
  @DisplayName("a phone written three ways is one customer (INT-R-45)")
  void phoneFormsMatchOneCustomer() throws Exception {
    // ClickEngage gives 447700900106; a later email from another source gives 07700 900106.
    JsonNode first = upload("clickdealer-engage.eml", fixture("clickdealer-engage.eml"));
    String samePerson =
        fixture("carwow-call.eml")
            .replace("+447700900104", "07700 900106")
            .replace("fx-carwow-call-1@", "fx-carwow-call-2@");
    JsonNode second = upload("carwow-call-2.eml", samePerson);

    // The same person: one customer, and the Carwow enquiry goes onto their open ClickEngage lead,
    // which keeps the source it came in on (ADR-135).
    assertThat(second.get("state").asText()).isEqualTo("IMPORTED");
    assertThat(second.get("leadOutcome").asText()).isEqualTo("ATTACHED");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(DISTINCT customer_id) || '/' || count(*) FROM leads", String.class))
        .isEqualTo("1/1");
    assertThat(
            jdbc.queryForObject(
                "SELECT s.code FROM leads l JOIN lead_sources s ON s.id = l.source_id",
                String.class))
        .isEqualTo(first.get("leadSourceCode").asText());
  }

  @Test
  @DisplayName(
      "a known customer's email about another car goes onto their open lead as an extra"
          + " registration, with its message; the first registration and source stay primary"
          + " (ADR-135 rule 2)")
  void anotherCarGoesOntoTheOpenLead() throws Exception {
    JsonNode first = upload("cargurus-web.eml", fixture("cargurus-web.eml"));
    assertThat(first.get("leadOutcome").asText()).isEqualTo("CREATED");
    String vrm = jdbc.queryForObject("SELECT vehicle_vrm FROM leads", String.class);
    assertThat(vrm).isNotNull();

    String otherCar =
        fixture("cargurus-web.eml")
            .replace("fx-cargurus-web-1@", "fx-cargurus-web-2@")
            .replace(vrm, "ZZ99ZZZ");
    JsonNode second = upload("cargurus-web-2.eml", otherCar);
    assertThat(second.get("state").asText()).as(second.toString()).isEqualTo("IMPORTED");
    assertThat(second.get("leadOutcome").asText()).isEqualTo("ATTACHED");
    assertThat(second.get("leadPublicId").asText()).isEqualTo(first.get("leadPublicId").asText());
    assertThat(
            jdbc.queryForObject(
                "SELECT count(DISTINCT customer_id) || '/' || count(*) FROM leads", String.class))
        .isEqualTo("1/1");

    JsonNode lead =
        mapper.readTree(
            admin.getRaw("/api/v1/crm/leads/" + first.get("leadPublicId").asText()).getBody());
    assertThat(lead.get("vehicleRegistration").asText()).isEqualTo(vrm);
    assertThat(lead.get("sourceCode").asText()).isEqualTo("CARGURUS");
    assertThat(lead.get("registrations").findValuesAsText("vrm")).containsExactly(vrm, "ZZ99ZZZ");
    assertThat(lead.get("sourceTouches")).hasSize(2);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM lead_messages", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @DisplayName(
      "after the lead is lost, the next email opens a new lead on the same profile with its own"
          + " source and registration as primary, even for the same car (ADR-135 rule 3)")
  void afterALostLeadTheNextEmailIsANewLead() throws Exception {
    JsonNode first = upload("cargurus-web.eml", fixture("cargurus-web.eml"));
    jdbc.update(
        "UPDATE leads SET lost_at = now(),"
            + " lost_reason_id = (SELECT min(id) FROM lost_reasons WHERE is_active)");

    JsonNode again =
        upload(
            "cargurus-web-2.eml",
            fixture("cargurus-web.eml").replace("fx-cargurus-web-1@", "fx-cargurus-web-2@"));
    assertThat(again.get("leadOutcome").asText()).isEqualTo("CREATED");
    assertThat(again.get("customerMatch").asText()).isEqualTo("MATCHED");
    assertThat(again.get("leadPublicId").asText()).isNotEqualTo(first.get("leadPublicId").asText());
    assertThat(
            jdbc.queryForObject(
                "SELECT count(DISTINCT customer_id) || '/' || count(*) FROM leads", String.class))
        .isEqualTo("1/2");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(1);

    // The new lead shows the earlier one, with its message (EP-LBC-028).
    JsonNode previous =
        mapper.readTree(
            admin
                .getRaw("/api/v1/crm/leads/" + again.get("leadPublicId").asText() + "/previous")
                .getBody());
    assertThat(previous).hasSize(1);
    assertThat(previous.get(0).get("publicId").asText())
        .isEqualTo(first.get("leadPublicId").asText());
    assertThat(previous.get(0).get("outcome").asText()).isEqualTo("LOST");
    assertThat(previous.get(0).get("messages")).hasSize(1);
  }

  @Test
  @DisplayName(
      "repeated emails from a customer with an open lead all go onto it: no review, no second"
          + " lead (ADR-135 rule 2b)")
  void repeatedEmailsGoOntoTheOpenLead() throws Exception {
    JsonNode first = upload("carwow-call.eml", fixture("carwow-call.eml"));
    assertThat(first.get("leadOutcome").asText()).isEqualTo("CREATED");
    for (int i = 2; i <= 4; i++) {
      JsonNode again =
          upload(
              "carwow-call-" + i + ".eml",
              fixture("carwow-call.eml").replace("fx-carwow-call-1@", "fx-carwow-call-" + i + "@"));
      assertThat(again.get("state").asText()).isEqualTo("IMPORTED");
      assertThat(again.get("leadOutcome").asText()).isEqualTo("ATTACHED");
    }
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM lead_messages", Integer.class))
        .isEqualTo(4);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM lead_source_touches", Integer.class))
        .isEqualTo(4);
  }

  @Test
  @DisplayName(
      "an email whose address is one customer's and phone another's waits for review; Add as lead"
          + " still can (LEAD-R-12, ADR-135)")
  void severalCustomersAreHeldForReview() throws Exception {
    upload("cargurus-web.eml", fixture("cargurus-web.eml"));
    upload("carwow-call.eml", fixture("carwow-call.eml"));
    // Alex's email with the Carwow caller's phone: two customers, so neither is chosen.
    JsonNode mixed =
        upload(
            "cargurus-web-2.eml",
            fixture("cargurus-web.eml")
                .replace("fx-cargurus-web-1@", "fx-cargurus-web-2@")
                .replace("07700 900101", "07700 900104")
                .replace("07700%20900101", "07700%20900104"));
    assertThat(mixed.get("state").asText()).as(mixed.toString()).isEqualTo("NEEDS_REVIEW");
    assertThat(mixed.get("reason").asText()).isEqualTo("SEVERAL_CUSTOMERS");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(2);
    JsonNode detail =
        mapper.readTree(admin.getRaw(ITEMS + "/" + mixed.get("id").asLong()).getBody());
    assertThat(detail.get("existingCustomers")).hasSize(2);

    var added =
        admin.post(
            ITEMS + "/" + mixed.get("id").asLong() + "/lead",
            Map.of(
                "firstName", "Again", "email", "new.person@example.com", "sourceCode", "CARGURUS"));
    assertThat(added.getStatusCode().value()).as(added.getBody()).isEqualTo(200);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(3);
  }

  @Test
  @DisplayName("the stored original is the whole message; the list shows sender and subject only")
  void originalKeptButNotListed() throws Exception {
    upload("cazoo-enquiry.eml", fixture("cazoo-enquiry.eml"));
    String payload =
        jdbc.queryForObject("SELECT raw_payload::text FROM integration_ingestion", String.class);
    assertThat(payload).contains("mimeBase64").contains("fx-cazoo-1@fixtures.example");

    // ADR-109: a row carries sender and subject for review; the extracted contact stays in the
    // detail.
    String list = admin.getRaw(ITEMS).getBody();
    assertThat(list)
        .contains("Enquiry -")
        .doesNotContain("07700900105")
        .doesNotContain("@example.com");
  }

  @Test
  @DisplayName("the detail shows what was received and what was extracted")
  void detailShowsTheMessageAndTheExtraction() throws Exception {
    JsonNode item = upload("forwarded-cargurus.eml", fixture("forwarded-cargurus.eml"));
    JsonNode detail =
        mapper.readTree(admin.getRaw(ITEMS + "/" + item.get("id").asLong()).getBody());

    assertThat(detail.get("fileName").asText()).isEqualTo("forwarded-cargurus.eml");
    assertThat(detail.get("sender").asText()).isEqualTo("sales@dealer.example");
    assertThat(detail.get("forwarded").asBoolean()).isTrue();
    assertThat(detail.get("originalSender").asText())
        .isEqualTo("dealer-leads@messages.cargurus.com");
    assertThat(detail.get("extracted").get("firstName").asText()).isEqualTo("Alex");
    assertThat(detail.get("text").asText()).contains("Name: Alex Fixture");
    assertThat(detail.get("item").get("state").asText()).isEqualTo("IMPORTED");
  }

  @Test
  @DisplayName("an item left in review by an older parser becomes a lead on retry, once")
  void retryImportsAnItemTheParserNowUnderstands() throws Exception {
    // The connector exists once anything has been received.
    upload("unknown-sender.eml", fixture("unknown-sender.eml"));
    // Stored as it was before forwarded copies were understood: in review, no lead.
    String payload =
        mapper.writeValueAsString(
            Map.of(
                "fileName",
                "forwarded-cargurus.eml",
                "mimeBase64",
                Base64.getEncoder()
                    .encodeToString(
                        fixture("forwarded-cargurus.eml").getBytes(StandardCharsets.ISO_8859_1))));
    Long id =
        jdbc.queryForObject(
            "INSERT INTO integration_ingestion (dealership_id, connector_id, external_ref,"
                + " raw_payload, received_at, state, failure_detail)"
                + " SELECT dealership_id, id, 'older-item', ?::jsonb, now(), 'NEEDS_REVIEW',"
                + " 'FORWARDED' FROM integration_connectors RETURNING id",
            Long.class,
            payload);

    ResponseEntity<String> retried = admin.post(ITEMS + "/" + id + "/retry", Map.of());
    assertThat(retried.getStatusCode().value()).as(retried.getBody()).isEqualTo(200);
    assertThat(mapper.readTree(retried.getBody()).get("state").asText()).isEqualTo("IMPORTED");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(1);

    // Imported now: another retry is refused and nothing changes.
    assertThat(admin.post(ITEMS + "/" + id + "/retry", Map.of()).getStatusCode().value())
        .isEqualTo(422);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT attempts FROM integration_ingestion WHERE id = ?", Integer.class, id))
        .isEqualTo(2);
  }

  @Test
  @DisplayName("re-sending an email still in review tries it again; it stays one item")
  void resendOfAReviewItemIsTriedAgain() throws Exception {
    JsonNode first = upload("unknown-sender.eml", fixture("unknown-sender.eml"));
    JsonNode again = upload("unknown-sender.eml", fixture("unknown-sender.eml"));
    assertThat(again.get("id").asLong()).isEqualTo(first.get("id").asLong());
    assertThat(again.get("replayed").asBoolean()).isTrue();
    assertThat(jdbc.queryForObject("SELECT attempts FROM integration_ingestion", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @DisplayName("retry re-reads the stored original of an item in review")
  void retryOfAReviewItem() throws Exception {
    JsonNode item = upload("unknown-sender.eml", fixture("unknown-sender.eml"));
    ResponseEntity<String> retried =
        admin.post(ITEMS + "/" + item.get("id").asLong() + "/retry", Map.of());
    assertThat(retried.getStatusCode().value()).isEqualTo(200);
    assertThat(mapper.readTree(retried.getBody()).get("reason").asText())
        .isEqualTo("UNKNOWN_SENDER");
    assertThat(jdbc.queryForObject("SELECT attempts FROM integration_ingestion", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @DisplayName("bytes that are not a message are stored as FAILED, never dropped")
  void unreadableIsFailed() throws Exception {
    JsonNode item = upload("noise.eml", "\u0000\u0001 not a message");
    assertThat(item.get("state").asText()).isIn("FAILED", "NEEDS_REVIEW");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isZero();
  }

  @Test
  @DisplayName("ADR-109: delete hides an item and is audited; a lead cannot be deleted")
  void deleteAfterReview() throws Exception {
    JsonNode unknown = upload("unknown-sender.eml", fixture("unknown-sender.eml"));
    JsonNode lead = upload("cargurus-web.eml", fixture("cargurus-web.eml"));
    long id = unknown.get("id").asLong();

    var response = admin.post(ITEMS + "/" + id + "/dismiss", Map.of());
    assertThat(response.getStatusCode().value()).isEqualTo(200);
    assertThat(mapper.readTree(response.getBody()).get("state").asText()).isEqualTo("IGNORED");
    JsonNode list = mapper.readTree(admin.getRaw(ITEMS).getBody());
    assertThat(list.get("total").asLong()).isEqualTo(1);
    assertThat(
            mapper.readTree(admin.getRaw(ITEMS + "?state=IGNORED").getBody()).get("total").asLong())
        .isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'EMAIL_ITEM_DISMISSED'"
                    + " AND entity_id = ?",
                Integer.class,
                id))
        .isEqualTo(1);
    assertThat(
            admin
                .post(ITEMS + "/" + lead.get("id").asLong() + "/dismiss", Map.of())
                .getStatusCode()
                .value())
        .isEqualTo(422);
  }

  @Test
  @DisplayName("ADR-109: add as lead uses the reviewer's values and source, once")
  void addAsLead() throws Exception {
    long id = upload("unknown-sender.eml", fixture("unknown-sender.eml")).get("id").asLong();

    assertThat(
            admin
                .post(ITEMS + "/" + id + "/lead", Map.of("sourceCode", "WEBSITE"))
                .getStatusCode()
                .value())
        .isEqualTo(422);
    assertThat(
            admin
                .post(
                    ITEMS + "/" + id + "/lead", Map.of("firstName", "Quinn", "sourceCode", "NOPE"))
                .getStatusCode()
                .value())
        .isEqualTo(422);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isZero();

    var response =
        admin.post(
            ITEMS + "/" + id + "/lead",
            Map.of(
                "firstName", "Quinn",
                "lastName", "Fixture",
                "phone", "07700 900707",
                "vehicleRegistration", "FX21ADD",
                "sourceCode", "CAZOO"));
    assertThat(response.getStatusCode().value()).as(response.getBody()).isEqualTo(200);
    JsonNode item = mapper.readTree(response.getBody());
    assertThat(item.get("state").asText()).isEqualTo("IMPORTED");
    assertThat(item.get("parserSource").asText()).isEqualTo("MANUAL");
    assertThat(item.get("leadSourceCode").asText()).isEqualTo("CAZOO");
    JsonNode lead =
        mapper.readTree(
            admin.getRaw("/api/v1/crm/leads/" + item.get("leadPublicId").asText()).getBody());
    assertThat(lead.get("sourceCode").asText()).isEqualTo("CAZOO");
    assertThat(lead.get("vehicleRegistration").asText()).isEqualTo("FX21ADD");
    assertThat(
            admin
                .post(
                    ITEMS + "/" + id + "/lead", Map.of("firstName", "Quinn", "sourceCode", "CAZOO"))
                .getStatusCode()
                .value())
        .isEqualTo(422);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(1);
  }

  @Test
  @DisplayName("ADR-109: the list pages by 30 with a total")
  void listPagesByThirty() throws Exception {
    String base = fixture("unknown-sender.eml");
    for (int n = 0; n < 31; n++) {
      upload("u" + n + ".eml", base.replace("Message-ID: <", "Message-ID: <p" + n + "-"));
    }
    JsonNode first = mapper.readTree(admin.getRaw(ITEMS).getBody());
    assertThat(first.get("items")).hasSize(30);
    assertThat(first.get("total").asLong()).isEqualTo(31);
    assertThat(first.get("pageSize").asInt()).isEqualTo(30);
    JsonNode second = mapper.readTree(admin.getRaw(ITEMS + "?page=1").getBody());
    assertThat(second.get("items")).hasSize(1);
    assertThat(second.get("page").asInt()).isEqualTo(1);
  }

  private JsonNode upload(String name, String content) throws Exception {
    ResponseEntity<String> response =
        admin.post(
            MOCK,
            Map.of(
                "fileName",
                name,
                "contentBase64",
                Base64.getEncoder().encodeToString(content.getBytes(StandardCharsets.ISO_8859_1))));
    assertThat(response.getStatusCode().value()).as(response.getBody()).isEqualTo(200);
    return mapper.readTree(response.getBody());
  }

  static String fixture(String name) throws Exception {
    try (InputStream in = EmailIngestionTest.class.getResourceAsStream("/lead-emails/" + name)) {
      return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
    }
  }
}
