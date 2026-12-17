package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** EP-LBC-020 (ADR-115): a lead that arrived without a phone or email gets its customer. */
@Tag("integration")
class LeadCustomerTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    manager = as("lc.manager" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private JsonNode nameOnlyLead(String reg) throws Exception {
    return mapper.readTree(
        manager
            .post(
                LEADS,
                Map.of(
                    "firstName", "Conor", "sourceCode", "AUTOTRADER", "vehicleRegistration", reg))
            .getBody());
  }

  @Test
  @DisplayName("the details make a customer and link it; a second time is refused")
  void addsTheCustomer() throws Exception {
    JsonNode lead = nameOnlyLead("YC71EVM");
    String id = lead.get("publicId").asText();
    assertThat(
            lead.path("customerPublicId").isNull() || lead.path("customerPublicId").isMissingNode())
        .isTrue();

    Map<String, Object> body =
        Map.of("firstName", "Conor", "lastName", "Example", "mobile", "07700 900301");
    var added = manager.post(LEADS + "/" + id + "/customer", body);
    assertThat(added.getStatusCode().value()).isEqualTo(200);
    String customer = mapper.readTree(added.getBody()).get("customerPublicId").asText();
    assertThat(customer).isNotBlank();
    // What capture found is kept as recorded (LEAD-R-30); the customer is now linked.
    assertThat(mapper.readTree(added.getBody()).get("customerMatch").asText()).isEqualTo("NONE");

    assertThat(manager.post(LEADS + "/" + id + "/customer", body).getStatusCode().value())
        .isEqualTo(422);

    // The same phone on another such lead links the same customer, not a second one.
    String second = nameOnlyLead("YC71EVN").get("publicId").asText();
    JsonNode linked =
        mapper.readTree(manager.post(LEADS + "/" + second + "/customer", body).getBody());
    assertThat(linked.get("customerPublicId").asText()).isEqualTo(customer);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM customers", Long.class)).isEqualTo(1L);
  }

  @Test
  @DisplayName("only customers.manage may add one, and another dealership cannot reach the lead")
  void permissionAndIsolation() throws Exception {
    String id = nameOnlyLead("YC71EVP").get("publicId").asText();
    Map<String, Object> body = Map.of("firstName", "Conor", "mobile", "07700 900302");

    HttpSession stock = as("lc.stock" + run + "@example.test", "STOCK_CONTROLLER");
    assertThat(stock.post(LEADS + "/" + id + "/customer", body).getStatusCode().value())
        .isEqualTo(403);

    var other = dealerships.create();
    users.createActiveIn(other.id(), "lc.far" + run + "@example.test", "SALES_MANAGER");
    HttpSession far = new HttpSession(rest, mapper);
    far.login("lc.far" + run + "@example.test", TestUserFactory.PASSWORD);
    assertThat(far.post(LEADS + "/" + id + "/customer", body).getStatusCode().value())
        .isEqualTo(404);
  }
}
