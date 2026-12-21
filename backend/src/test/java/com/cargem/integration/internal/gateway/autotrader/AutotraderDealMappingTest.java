package com.cargem.integration.internal.gateway.autotrader;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.integration.internal.gateway.NormalisedEnquiry;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.InputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ADR-132: an Autotrader deal (the documented example, anonymised) as an enquiry and a change. */
class AutotraderDealMappingTest {

  private final ObjectMapper json = new ObjectMapper();

  @Test
  @DisplayName("a deal with its vehicle and messages gives the customer, registration and summary")
  void mapsDeal() throws Exception {
    NormalisedEnquiry e = AutotraderDealsProvider.map(raw(), "RAINHAM");

    assertThat(e.firstName()).isEqualTo("Robin");
    assertThat(e.lastName()).isEqualTo("Fixture");
    assertThat(e.email()).isEqualTo("robin.fixture@example.com");
    assertThat(e.phone()).isEqualTo("07700900123");
    assertThat(e.vehicleRegistration()).isEqualTo("WT17TZH");
    assertThat(e.postcode()).isNull();
    assertThat(e.sourceCode()).isEqualTo("AUTOTRADER");
    assertThat(e.siteCode()).isEqualTo("RAINHAM");
    assertThat(e.subject())
        .isEqualTo(
            "Autotrader deal: MINI Convertible 1.5 Cooper Convertible 2dr Petrol Manual (s/s) (136 ps)");
    assertThat(e.message())
        .startsWith("Is the car still available? Could I view it on Wednesday?")
        .doesNotContain("See you then")
        .contains("Price: £12,345")
        .contains("Reservation: Reserved, fee £99 held")
        .contains("Appointment: In Person, 23 Dec 2026 14:00")
        .contains("Part exchange: Yes")
        .contains("Buying intent: High (score 50)")
        .contains("Autotrader deal: fa5c31fe-9aaf-4a98-9a0a-043693b3581b")
        .doesNotContain("Finance application");
    assertThat(e.identifiable()).isTrue();
  }

  @Test
  @DisplayName("a deal without a vehicle or messages still identifies the customer")
  void mapsBareDeal() throws Exception {
    ObjectNode raw = json.createObjectNode();
    raw.set("deal", fixture("deal.json"));
    NormalisedEnquiry e = AutotraderDealsProvider.map(raw, null);

    assertThat(e.vehicleRegistration()).isNull();
    assertThat(e.subject()).isEqualTo("Autotrader deal");
    assertThat(e.message()).startsWith("Price: £12,345");
  }

  @Test
  @DisplayName("a later version names what changed; an unchanged one gives nothing")
  void describesChange() throws Exception {
    ObjectNode before = raw();
    ObjectNode after = raw();
    ObjectNode deal = (ObjectNode) after.get("deal");
    deal.put("consumerDealStatus", "Cancelled");
    deal.put("consumerCancellationReason", "Not Interested");
    ((ObjectNode) deal.get("reservation")).put("status", "Requested");
    deal.putObject("financeApplication").put("id", "3b0269b7");
    ObjectNode extra =
        ((com.fasterxml.jackson.databind.node.ArrayNode) after.get("messages")).addObject();
    extra.put("from", "Consumer");
    extra.put("message", "Sorry, I bought elsewhere.");

    String note = AutotraderDealsProvider.change(before, after);

    assertThat(note)
        .startsWith("Autotrader deal updated: ")
        .contains("Deal status In Progress \u2192 Cancelled")
        .contains("customer's reason: Not Interested")
        .contains("Reservation Reserved, fee £99 held \u2192 Requested, fee £99 held")
        .contains("finance application started")
        .contains("new message: Sorry, I bought elsewhere.");
    assertThat(AutotraderDealsProvider.change(before, raw())).isNull();
  }

  @Test
  @DisplayName("advertiser ids: digits only, each optionally mapped to a site; secrets never shown")
  void settings() {
    AutotraderSettings s =
        new AutotraderSettings(
            "sandbox",
            "k",
            "s",
            "526502=RAINHAM, 123456 ,abc,1;DROP",
            false,
            java.time.Duration.ofMinutes(5),
            java.time.Period.ofDays(30),
            "cargem",
            "",
            50,
            10);
    assertThat(s.advertisers()).containsOnlyKeys("526502", "123456");
    assertThat(s.advertisers().get("526502")).isEqualTo("RAINHAM");
    assertThat(s.baseUrl()).isEqualTo(AutotraderSettings.SANDBOX_URL);
    assertThat(s.missingSettings()).isEmpty();

    AutotraderSettings blank =
        new AutotraderSettings(
            "live",
            "",
            "",
            "",
            false,
            java.time.Duration.ofMinutes(5),
            java.time.Period.ofDays(30),
            "CARGEM",
            "",
            50,
            10);
    assertThat(blank.missingSettings())
        .containsExactly(
            "AUTOTRADER_ENV",
            "AUTOTRADER_API_KEY",
            "AUTOTRADER_API_SECRET",
            "AUTOTRADER_ADVERTISER_IDS");
  }

  private ObjectNode raw() throws Exception {
    ObjectNode raw = json.createObjectNode();
    raw.set("deal", fixture("deal.json"));
    raw.set("vehicle", fixture("stock.json").path("results").path(0).path("vehicle"));
    raw.set("messages", fixture("messages.json").path("messages"));
    return raw;
  }

  private JsonNode fixture(String name) throws Exception {
    try (InputStream in = getClass().getResourceAsStream("/autotrader/" + name)) {
      return json.readTree(in);
    }
  }
}
