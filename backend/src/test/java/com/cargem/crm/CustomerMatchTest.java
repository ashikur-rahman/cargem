package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * ADR-142 (client 28 Dec): one customer per email and phone however it is typed, the form filled
 * from the record, a diary search that finds a number as typed, and no customer named "Email:".
 */
@Tag("integration")
class CustomerMatchTest extends IntegrationTestBase {

  private static final String CUSTOMERS = "/api/v1/crm/customers";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession reception;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    reception = as("match.rec" + run + "@example.test", "RECEPTIONIST");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private JsonNode json(org.springframework.http.ResponseEntity<String> r) throws Exception {
    return mapper.readTree(r.getBody());
  }

  private String customer(String first, String mobile, String email) throws Exception {
    Map<String, Object> body = new HashMap<>(Map.of("firstName", first, "lastName", "Fixture"));
    if (mobile != null) body.put("mobile", mobile);
    if (email != null) body.put("email", email);
    body.put("postcode", "RM13 8AA");
    var made = reception.post(CUSTOMERS, body);
    assertThat(made.getStatusCode().value()).isEqualTo(201);
    return json(made).get("publicId").asText();
  }

  private int create(Map<String, Object> body) {
    return reception.post(CUSTOMERS, body).getStatusCode().value();
  }

  private JsonNode search(String q) throws Exception {
    return json(reception.getRaw("/api/v1/crm/diary/customers?q=" + q));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "07700900821",
        "07700 900 821",
        "+447700900821",
        "+44 (0)7700 900821",
        "00447700900821"
      })
  @DisplayName("the same number typed another way finds the customer and never makes a second")
  void sameNumber(String typed) throws Exception {
    String id = customer("Alex", "07700 900821", "alex" + run + "@example.com");
    JsonNode found = json(reception.post(CUSTOMERS + "/match", Map.of("mobile", typed)));
    assertThat(found).hasSize(1);
    assertThat(found.get(0).get("publicId").asText()).isEqualTo(id);
    assertThat(found.get(0).get("firstName").asText()).isEqualTo("Alex");
    assertThat(found.get(0).get("email").asText()).isEqualTo("alex" + run + "@example.com");
    assertThat(found.get(0).get("postcode").asText()).isEqualTo("RM13 8AA");
    assertThat(create(Map.of("firstName", "Again", "mobile", typed))).isEqualTo(409);
    assertThat(create(Map.of("firstName", "Again", "telephone", typed))).isEqualTo(409);
  }

  @Test
  @DisplayName("an extra phone or email counts too")
  void extraContact() throws Exception {
    String id = customer("Bo", "07700 900822", null);
    HttpSession manager = as("match.mgr" + run + "@example.test", "SALES_MANAGER");
    manager.post(
        CUSTOMERS + "/" + id + "/contacts",
        Map.of("kind", "PHONE", "value", "07700 900823", "label", "WORK"));
    manager.post(
        CUSTOMERS + "/" + id + "/contacts",
        Map.of("kind", "EMAIL", "value", "bo.work@example.com", "label", "WORK"));
    assertThat(create(Map.of("firstName", "X", "mobile", "+447700900823"))).isEqualTo(409);
    assertThat(create(Map.of("firstName", "X", "email", "Bo.Work@example.com"))).isEqualTo(409);
    assertThat(search("07700 900823").get(0).get("publicId").asText()).isEqualTo(id);
  }

  @Test
  @DisplayName("a part of a number or address matches nobody, and the lookup needs its permission")
  void wholeValuesOnly() throws Exception {
    customer("Cam", "07700 900824", "cam@example.com");
    for (Map<String, Object> part :
        java.util.List.<Map<String, Object>>of(
            Map.of("mobile", "0770090"),
            Map.of("mobile", "900824"),
            Map.of("email", "cam@"),
            Map.of("email", "cam"),
            Map.of())) {
      assertThat(json(reception.post(CUSTOMERS + "/match", part))).isEmpty();
    }
    assertThat(
            asAnonymous()
                .post(CUSTOMERS + "/match", Map.of("email", "cam@example.com"))
                .getStatusCode()
                .value())
        .isIn(401, 403);
  }

  @Test
  @DisplayName("another dealership's customer is not matched")
  void otherDealership() throws Exception {
    customer("Dee", "07700 900825", null);
    long far = dealerships.create().id();
    String email = "match.far" + run + "@example.test";
    users.createActiveIn(far, email, "RECEPTIONIST");
    HttpSession stranger = asAnonymous();
    stranger.login(email, com.cargem.support.TestUserFactory.PASSWORD);
    assertThat(json(stranger.post(CUSTOMERS + "/match", Map.of("mobile", "07700900825"))))
        .isEmpty();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "07700900826",
        "07700 900826",
        "+447700900826",
        "0770090",
        "900826",
        "ellis",
        "Ellis Fix",
        "ellis@exa",
        "MT21 ABC",
        "mt21"
      })
  @DisplayName("the diary search finds a customer by phone as typed, name, email or registration")
  void diarySearch(String q) throws Exception {
    HttpSession manager = as("match.lead" + run + "@example.test", "SALES_MANAGER");
    manager.post(
        "/api/v1/crm/leads",
        Map.of(
            "firstName", "Ellis",
            "lastName", "Fixture",
            "phone", "07700 900826",
            "email", "ellis@example.com",
            "vehicleRegistration", "MT21ABC",
            "sourceCode", "WEBSITE"));
    assertThat(search(q)).hasSize(1);
    assertThat(search(q).get(0).get("name").asText()).isEqualTo("Ellis Fixture");
  }

  @Test
  @DisplayName("a registration's digits do not bring up every phone that contains them")
  void registrationIsNotAPhone() throws Exception {
    customer("Finn", "07700 900827", null);
    assertThat(search("ZZ90 QQQ")).isEmpty();
  }

  @Test
  @DisplayName("nobody is named after a label, by hand or from an enquiry")
  void neverALabel() throws Exception {
    assertThat(create(Map.of("firstName", "Email:", "mobile", "07700 900828"))).isEqualTo(422);
    assertThat(create(Map.of("lastName", "a@example.com", "mobile", "07700 900828")))
        .isEqualTo(422);
    HttpSession manager = as("match.nam" + run + "@example.test", "SALES_MANAGER");
    JsonNode lead =
        json(
            manager.post(
                "/api/v1/crm/leads",
                Map.of("firstName", "Email:", "phone", "07700 900829", "sourceCode", "WEBSITE")));
    assertThat(lead.get("customerName").asText()).doesNotContain("Email:");
  }
}
