package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** A staff enquiry with the customer's address and other details (EP-LBC-003, client 17 Dec). */
@Tag("integration")
class EnquiryDetailsTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String CUSTOMERS = "/api/v1/crm/customers";
  private static final AtomicInteger RUN = new AtomicInteger();

  private HttpSession manager;

  @BeforeEach
  void setUp() {
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    manager = as("enq.manager" + RUN.incrementAndGet() + "@example.test", "SALES_MANAGER");
  }

  private JsonNode customerOf(JsonNode lead) throws Exception {
    return mapper.readTree(
        manager.getRaw(CUSTOMERS + "/" + lead.get("customerPublicId").asText()).getBody());
  }

  @Test
  @DisplayName("a new customer gets the address; a known one keeps what is recorded")
  void fillsOnlyBlanks() throws Exception {
    Map<String, Object> first = new HashMap<>();
    first.put("firstName", "Avery");
    first.put("phone", "07700 900401");
    first.put("vehicleRegistration", "FX21ABC");
    first.put("title", "Ms");
    first.put("addressLine1", "1 Stanley Road South");
    first.put("city", "Rainham");
    first.put("county", "Greater London");
    first.put("postcode", "RM13 8AA");
    JsonNode made = customerOf(mapper.readTree(manager.post(LEADS, first).getBody()));
    assertThat(made.get("addressLine1").asText()).isEqualTo("1 Stanley Road South");
    assertThat(made.get("postcode").asText()).isEqualTo("RM13 8AA");
    assertThat(made.get("title").asText()).isEqualTo("Ms");

    // The same phone again, another car, another address: the recorded address stays, a blank
    // field is filled.
    Map<String, Object> again = new HashMap<>(first);
    again.put("vehicleRegistration", "FX21ABD");
    again.put("addressLine1", "9 Other Street");
    again.put("companyName", "Example Ltd");
    JsonNode known = customerOf(mapper.readTree(manager.post(LEADS, again).getBody()));
    assertThat(known.get("publicId").asText()).isEqualTo(made.get("publicId").asText());
    assertThat(known.get("addressLine1").asText()).isEqualTo("1 Stanley Road South");
    assertThat(known.get("companyName").asText()).isEqualTo("Example Ltd");
  }
}
