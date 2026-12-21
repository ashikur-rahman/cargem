package com.cargem.integration.internal.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.integration.internal.gateway.autotrader.AutotraderDealsProvider;
import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * ADR-132 end to end: Autotrader deals pulled from a fake Autotrader, through the gateway into
 * sandbox leads; idempotency, deal updates noted only, back-off, and the EP-GW endpoints with their
 * permissions and dealership scope.
 */
@Tag("integration")
class LeadGatewayTest extends IntegrationTestBase {

  private static final String CONNECTORS = "/api/v1/integrations/gateway/connectors";
  private static final String POLL = CONNECTORS + "/AUTOTRADER_DEALS/poll";
  private static final String ITEMS =
      "/api/v1/integrations/gateway/items?connector=AUTOTRADER_DEALS";
  private static final AtomicInteger RUN = new AtomicInteger();
  private static final FakeAutotrader FAKE;

  static {
    try {
      FAKE = new FakeAutotrader();
    } catch (java.io.IOException ex) {
      throw new IllegalStateException(ex);
    }
  }

  @DynamicPropertySource
  static void autotrader(DynamicPropertyRegistry registry) {
    registry.add("cargem.integration.autotrader.environment", () -> "sandbox");
    registry.add("cargem.integration.autotrader.api-key", () -> FakeAutotrader.KEY);
    registry.add("cargem.integration.autotrader.api-secret", () -> FakeAutotrader.SECRET);
    registry.add("cargem.integration.autotrader.advertiser-ids", () -> FakeAutotrader.ADVERTISER);
    registry.add("cargem.integration.autotrader.base-url", FAKE::base);
  }

  @AfterAll
  static void stopFake() {
    FAKE.close();
  }

  @Autowired private LeadGateway gateway;
  @Autowired private AutotraderDealsProvider autotrader;
  @Autowired private SecondDealership dealerships;

  @BeforeEach
  void reset() throws Exception {
    dealerships.removeAllButCargem();
    jdbc.execute(
        "TRUNCATE TABLE integration_ingestion, integration_connectors, leads, customers"
            + " RESTART IDENTITY CASCADE");
    FAKE.reset();
    FAKE.stock = fixture("stock.json");
    FAKE.messages.put("e00a1a0a-162d-459b-a23a-0f04adcbb111", fixture("messages.json"));
  }

  @AfterEach
  void noFakeErrors() {
    assertThat(FAKE.failures).isEmpty();
    dealerships.removeAllButCargem();
  }

  @Test
  @DisplayName(
      "a deal becomes one sandbox lead with its vehicle and message; a repeat fetch adds nothing")
  void dealBecomesSandboxLead() throws Exception {
    FAKE.add(deal());

    var first = gateway.poll(autotrader, true);

    assertThat(first.error()).isNull();
    assertThat(first.added()).isEqualTo(1);
    Map<String, Object> lead =
        jdbc.queryForMap(
            "SELECT l.sandbox, l.vehicle_vrm, s.code AS source, c.first_name, c.email::text AS email"
                + " FROM leads l JOIN lead_sources s ON s.id = l.source_id"
                + " JOIN customers c ON c.id = l.customer_id");
    assertThat(lead.get("sandbox")).isEqualTo(true);
    assertThat(lead.get("vehicle_vrm")).isEqualTo("WT17TZH");
    assertThat(lead.get("source")).isEqualTo("AUTOTRADER");
    assertThat(lead.get("first_name")).isEqualTo("Robin");
    assertThat(lead.get("email")).isEqualTo("robin.fixture@example.com");
    assertThat(
            jdbc.queryForObject(
                "SELECT body FROM lead_messages WHERE channel = 'PORTAL'", String.class))
        .startsWith("Is the car still available?")
        .contains("Price: £12,345");
    assertThat(jdbc.queryForObject("SELECT channel FROM lead_source_touches", String.class))
        .isEqualTo("API");
    assertThat(
            jdbc.queryForMap(
                "SELECT channel, sandbox, state, external_ref FROM integration_ingestion"))
        .containsEntry("channel", "API")
        .containsEntry("sandbox", true)
        .containsEntry("state", "IMPORTED")
        .containsEntry(
            "external_ref",
            "autotrader:deal:fa5c31fe-9aaf-4a98-9a0a-043693b3581b@2026-12-20T10:53:39.886Z");

    var second = gateway.poll(autotrader, true);

    assertThat(second.added()).isZero();
    assertThat(second.alreadyHeld()).isEqualTo(1);
    assertThat(count("leads")).isEqualTo(1);
    assertThat(count("integration_ingestion")).isEqualTo(1);
    assertThat(FAKE.authentications).isLessThanOrEqualTo(1);
  }

  @Test
  @DisplayName("a later version of a deal is noted on its lead and never moves it")
  void updateIsNotedOnly() throws Exception {
    ObjectNode deal = deal();
    FAKE.add(deal);
    gateway.poll(autotrader, true);
    long stage = jdbc.queryForObject("SELECT stage_id FROM leads", Long.class);

    deal.put("lastUpdated", "2026-12-21T09:00:00.000Z");
    deal.put("consumerDealStatus", "Cancelled");
    deal.put("consumerCancellationReason", "Not Interested");
    var result = gateway.poll(autotrader, true);

    assertThat(result.added()).isEqualTo(1);
    assertThat(count("leads")).isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT stage_id FROM leads", Long.class)).isEqualTo(stage);
    assertThat(
            jdbc.queryForObject(
                "SELECT lost_at IS NULL AND won_at IS NULL FROM leads", Boolean.class))
        .isTrue();
    assertThat(
            jdbc.queryForObject(
                "SELECT body FROM lead_messages WHERE channel = 'NOTE'", String.class))
        .isEqualTo(
            "Autotrader deal updated: Deal status In Progress \u2192 Cancelled;"
                + " customer's reason: Not Interested");
    assertThat(
            jdbc.queryForList(
                "SELECT lead_outcome FROM integration_ingestion ORDER BY id", String.class))
        .containsExactly("CREATED", "UPDATED");
  }

  @Test
  @DisplayName("a rate limit is recorded on the connector and backs off; nothing is stored")
  void rateLimitBacksOff() throws Exception {
    FAKE.add(deal());
    FAKE.dealsStatus = 429;

    var result = gateway.poll(autotrader, true);

    assertThat(result.error()).contains("429");
    assertThat(count("integration_ingestion")).isZero();
    Map<String, Object> connector =
        jdbc.queryForMap(
            "SELECT last_error, config::text AS config FROM integration_connectors"
                + " WHERE code = 'AUTOTRADER_DEALS'");
    assertThat((String) connector.get("last_error")).contains("429");
    JsonNode config = mapper.readTree((String) connector.get("config"));
    assertThat(config.get("failures").asInt()).isEqualTo(1);
    assertThat(config.hasNonNull("backoffUntil")).isTrue();
    assertThat(connector.toString())
        .doesNotContain(FakeAutotrader.SECRET)
        .doesNotContain(FakeAutotrader.TOKEN);

    FAKE.dealsStatus = 200;
    assertThat(gateway.poll(autotrader, true).added()).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT config::text FROM integration_connectors WHERE code = 'AUTOTRADER_DEALS'",
                String.class))
        .doesNotContain("backoffUntil");
  }

  @Test
  @DisplayName("a deal with no contact is kept for review, not made a lead")
  void dealWithoutContactIsReviewed() throws Exception {
    ObjectNode deal = deal();
    deal.remove("consumer");
    deal.remove("stock");
    FAKE.add(deal);

    gateway.poll(autotrader, true);

    assertThat(count("leads")).isZero();
    assertThat(jdbc.queryForMap("SELECT state, failure_detail FROM integration_ingestion"))
        .containsEntry("state", "NEEDS_REVIEW")
        .containsEntry("failure_detail", "NO_CONTACT");
  }

  @Test
  @DisplayName("EP-GW: admins of this dealership only; audited; never a key; not in the email list")
  void endpoints() throws Exception {
    int run = RUN.incrementAndGet();
    FAKE.add(deal());
    HttpSession admin = as("gw.admin" + run + "@example.test", "SYSTEM_ADMIN");

    var poll = admin.post(POLL, Map.of());
    assertThat(poll.getStatusCode().value()).isEqualTo(200);
    JsonNode status = mapper.readTree(poll.getBody());
    assertThat(status.get("configured").asBoolean()).isTrue();
    assertThat(status.get("environment").asText()).isEqualTo("sandbox");
    assertThat(status.get("lastCheck").get("added").asInt()).isEqualTo(1);
    assertThat(status.get("received").asLong()).isEqualTo(1);
    assertThat(poll.getBody())
        .doesNotContain(FakeAutotrader.KEY)
        .doesNotContain(FakeAutotrader.SECRET)
        .doesNotContain(FakeAutotrader.TOKEN);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'GATEWAY_CONNECTOR_POLLED'",
                Integer.class))
        .isEqualTo(1);

    var listed = admin.getRaw(CONNECTORS);
    assertThat(listed.getStatusCode().value()).isEqualTo(200);
    assertThat(mapper.readTree(listed.getBody()).get(0).get("code").asText())
        .isEqualTo("AUTOTRADER_DEALS");
    JsonNode items = mapper.readTree(admin.getRaw(ITEMS).getBody());
    assertThat(items.get("total").asLong()).isEqualTo(1);
    JsonNode item = items.get("items").get(0);
    assertThat(item.get("externalRef").asText()).isEqualTo("fa5c31fe-9aaf-4a98-9a0a-043693b3581b");
    assertThat(item.get("sandbox").asBoolean()).isTrue();
    assertThat(items.toString()).doesNotContain("robin.fixture@example.com");
    // A provider record is not an email (D1).
    JsonNode emails = mapper.readTree(admin.getRaw("/api/v1/integrations/email/items").getBody());
    assertThat(emails.get("total").asLong()).isZero();
    long itemId = item.get("id").asLong();
    assertThat(admin.getRaw("/api/v1/integrations/email/items/" + itemId).getStatusCode().value())
        .isEqualTo(404);

    HttpSession sales = as("gw.sales" + run + "@example.test", "SALES_MANAGER");
    assertThat(sales.getRaw(CONNECTORS).getStatusCode().value()).isEqualTo(403);
    assertThat(sales.getRaw(ITEMS).getStatusCode().value()).isEqualTo(403);
    assertThat(sales.post(POLL, Map.of()).getStatusCode().value()).isEqualTo(403);
    assertThat(asAnonymous().getRaw(CONNECTORS).getStatusCode().value()).isIn(401, 403);
    assertThat(asAnonymous().post(POLL, Map.of()).getStatusCode().value()).isIn(401, 403);

    // Another dealership's administrator: not their provider. Nothing about it, and no fetch.
    var other = dealerships.create();
    String otherName = "gw.other" + run;
    users.createActiveIn(other.id(), otherName + "@example.test", "SYSTEM_ADMIN");
    HttpSession otherAdmin = asAnonymous();
    otherAdmin.login(otherName + "@example.test", TestUserFactory.PASSWORD);
    JsonNode theirs = mapper.readTree(otherAdmin.getRaw(CONNECTORS).getBody()).get(0);
    assertThat(theirs.get("configured").asBoolean()).isFalse();
    assertThat(theirs.get("received").asLong()).isZero();
    assertThat(theirs.path("lastCheck").isMissingNode() || theirs.path("lastCheck").isNull())
        .isTrue();
    assertThat(otherAdmin.post(POLL, Map.of()).getStatusCode().value()).isEqualTo(422);
    assertThat(mapper.readTree(otherAdmin.getRaw(ITEMS).getBody()).get("total").asLong()).isZero();
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
  }

  private ObjectNode deal() throws Exception {
    return (ObjectNode) fixture("deal.json");
  }

  private JsonNode fixture(String name) throws Exception {
    try (InputStream in = LeadGatewayTest.class.getResourceAsStream("/autotrader/" + name)) {
      return mapper.readTree(in);
    }
  }
}
