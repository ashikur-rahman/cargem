package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The Customers list (EP-CUST-008/009, ADR-128). */
@Tag("integration")
class CustomerDirectoryTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String CUSTOMERS = "/api/v1/crm/customers";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    manager = as("dir.manager" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private void lead(String first, String email, String phone, String source, String reg) {
    Map<String, Object> body = new java.util.HashMap<>();
    body.put("firstName", first);
    body.put("lastName", "Test");
    if (email != null) body.put("email", email);
    if (phone != null) body.put("phone", phone);
    body.put("sourceCode", source);
    body.put("vehicleRegistration", reg);
    assertThat(manager.post(LEADS, body).getStatusCode().value()).isIn(200, 201);
  }

  private JsonNode list(HttpSession who, String query) throws Exception {
    var response = who.getRaw(CUSTOMERS + query);
    assertThat(response.getStatusCode().value()).isEqualTo(200);
    return mapper.readTree(response.getBody());
  }

  private static List<String> names(JsonNode page) {
    List<String> out = new ArrayList<>();
    page.get("data").forEach(n -> out.add(n.get("name").asText()));
    return out;
  }

  @Test
  @DisplayName("each customer once, with registrations, sources and lead counts")
  void listsCustomers() throws Exception {
    lead("Ava", "ava" + run + "@example.test", null, "AUTOTRADER", "TY14MAZ");
    // ADR-135: Ava's second enquiry joins her open lead, with its source and registration.
    lead("Ava", "ava" + run + "@example.test", null, "CARGURUS", "BN20UFC");
    lead("Ben", null, "07700 900401", "WEBSITE", "YC71EVM");

    JsonNode page = list(manager, "?sort=name");
    assertThat(page.get("total").asLong()).isEqualTo(2);
    JsonNode ava = page.get("data").get(0);
    assertThat(ava.get("name").asText()).isEqualTo("Ava Test");
    assertThat(ava.get("email").asText()).isEqualTo("ava" + run + "@example.test");
    assertThat(ava.get("leads").asLong()).isEqualTo(1);
    assertThat(ava.get("openLeads").asLong()).isEqualTo(1);
    assertThat(ava.get("sources").toString()).contains("AUTOTRADER").contains("CARGURUS");
    assertThat(ava.get("vrms").toString()).contains("TY14MAZ").contains("BN20UFC");
    assertThat(page.get("data").get(1).get("mobile").asText()).endsWith("7700900401");

    // Once that lead is lost, her next enquiry is a second lead on the same profile.
    jdbc.update(
        "UPDATE leads SET lost_at = now(), lost_reason_id = (SELECT min(id) FROM lost_reasons"
            + " WHERE is_active) WHERE vehicle_vrm = 'TY14MAZ'");
    lead("Ava", "ava" + run + "@example.test", null, "WEBSITE", "LM68KXR");
    JsonNode again = list(manager, "?sort=name");
    assertThat(again.get("total").asLong()).isEqualTo(2);
    assertThat(again.get("data").get(0).get("leads").asLong()).isEqualTo(2);
    assertThat(again.get("data").get(0).get("openLeads").asLong()).isEqualTo(1);
  }

  @Test
  @DisplayName("filters by lead source and searches by name, phone and registration")
  void filtersAndSearches() throws Exception {
    lead("Ava", "ava" + run + "@example.test", null, "AUTOTRADER", "TY14MAZ");
    lead("Ben", null, "07700 900402", "WEBSITE", "YC71EVM");

    assertThat(names(list(manager, "?source=AUTOTRADER"))).containsExactly("Ava Test");
    assertThat(names(list(manager, "?source=website"))).containsExactly("Ben Test");
    assertThat(names(list(manager, "?q=ben"))).containsExactly("Ben Test");
    assertThat(names(list(manager, "?q=07700900402"))).containsExactly("Ben Test");
    assertThat(names(list(manager, "?q=ty14maz"))).containsExactly("Ava Test");
    assertThat(list(manager, "/sources").toString()).contains("AUTOTRADER");
  }

  @Test
  @DisplayName("an unknown sort and an oversized page are refused")
  void refusesBadParameters() {
    assertThat(manager.getRaw(CUSTOMERS + "?sort=email").getStatusCode().value()).isEqualTo(422);
    assertThat(manager.getRaw(CUSTOMERS + "?size=1000").getStatusCode().value()).isEqualTo(422);
  }

  @Test
  @DisplayName("only customers.directory may list; another dealership sees none of ours")
  void permissionAndIsolation() throws Exception {
    lead("Ava", "ava" + run + "@example.test", null, "AUTOTRADER", "TY14MAZ");

    HttpSession admin = as("dir.admin" + run + "@example.test", "SYSTEM_ADMIN");
    assertThat(list(admin, "").get("total").asLong()).isEqualTo(1);
    for (String role : List.of("SALES_EXECUTIVE", "SALES_CONTROLLER", "RECEPTIONIST")) {
      HttpSession other = as("dir." + role.toLowerCase() + run + "@example.test", role);
      assertThat(other.getRaw(CUSTOMERS).getStatusCode().value()).isEqualTo(403);
      assertThat(other.getRaw(CUSTOMERS + "/sources").getStatusCode().value()).isEqualTo(403);
    }
    assertThat(asAnonymous().getRaw(CUSTOMERS).getStatusCode().value()).isIn(401, 403);

    var far = dealerships.create();
    users.createActiveIn(far.id(), "dir.far" + run + "@example.test", "SALES_MANAGER");
    HttpSession farManager = new HttpSession(rest, mapper);
    farManager.login("dir.far" + run + "@example.test", TestUserFactory.PASSWORD);
    assertThat(list(farManager, "").get("total").asLong()).isZero();
  }
}
