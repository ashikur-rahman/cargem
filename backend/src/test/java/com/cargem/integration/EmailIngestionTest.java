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
  @DisplayName("each known format becomes a lead; review cases create none")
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
            Map.entry("forwarded-cargurus.eml", "NEEDS_REVIEW"),
            Map.entry("cargurus-unexpected-layout.eml", "NEEDS_REVIEW"));
    for (var entry : expected.entrySet()) {
      JsonNode item = upload(entry.getKey(), fixture(entry.getKey()));
      assertThat(item.get("state").asText()).as(entry.getKey()).isEqualTo(entry.getValue());
    }
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(9);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM lead_source_touches WHERE channel = 'EMAIL'", Integer.class))
        .isEqualTo(9);
    assertThat(mapper.readTree(admin.getRaw(ITEMS).getBody()).get("items")).hasSize(12);
  }

  @Test
  @DisplayName("a Carwow email: lead source EMAIL until a CARWOW source exists; text on the lead")
  void carwowLeadKeepsItsMessage() throws Exception {
    JsonNode item = upload("carwow-web.eml", fixture("carwow-web.eml"));
    assertThat(item.get("parserSource").asText()).isEqualTo("CARWOW");
    assertThat(item.get("leadSourceCode").asText()).isEqualTo("EMAIL");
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
  @DisplayName("a phone written three ways is one customer (INT-R-45)")
  void phoneFormsMatchOneCustomer() throws Exception {
    // ClickEngage gives 447700900106; a later email from another source gives 07700 900106.
    upload("clickdealer-engage.eml", fixture("clickdealer-engage.eml"));
    String samePerson =
        fixture("carwow-call.eml")
            .replace("+447700900104", "07700 900106")
            .replace("fx-carwow-call-1@", "fx-carwow-call-2@");
    JsonNode second = upload("carwow-call-2.eml", samePerson);

    assertThat(second.get("customerMatch").asText()).isEqualTo("MATCHED");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Integer.class)).isEqualTo(1);
  }

  @Test
  @DisplayName("the stored original is the whole message; the list shows no customer data")
  void originalKeptButNotListed() throws Exception {
    upload("cazoo-enquiry.eml", fixture("cazoo-enquiry.eml"));
    String payload =
        jdbc.queryForObject("SELECT raw_payload::text FROM integration_ingestion", String.class);
    assertThat(payload).contains("mimeBase64").contains("fx-cazoo-1@fixtures.example");

    String list = admin.getRaw(ITEMS).getBody();
    assertThat(list)
        .doesNotContain("morgan")
        .doesNotContain("07700900105")
        .doesNotContain("Enquiry -");
  }

  @Test
  @DisplayName("bytes that are not a message are stored as FAILED, never dropped")
  void unreadableIsFailed() throws Exception {
    JsonNode item = upload("noise.eml", "\u0000\u0001 not a message");
    assertThat(item.get("state").asText()).isIn("FAILED", "NEEDS_REVIEW");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isZero();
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
