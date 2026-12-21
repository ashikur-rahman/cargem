package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Editing customer details and extra phones and emails (ADR-104, EP-CUST-003…005). */
@Tag("integration")
class CustomerEditTest extends IntegrationTestBase {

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
    manager = as("edit.manager" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  /** A lead that arrived with a phone only, as in the client's screenshot; returns its customer. */
  private String phoneOnlyCustomer(String phone) throws Exception {
    JsonNode lead =
        mapper.readTree(
            manager
                .post(
                    LEADS,
                    Map.of(
                        "phone", phone, "sourceCode", "CARGURUS", "vehicleRegistration", "TY14MAZ"))
                .getBody());
    return lead.get("customerPublicId").asText();
  }

  private JsonNode customer(HttpSession who, String id) throws Exception {
    return mapper.readTree(who.getRaw(CUSTOMERS + "/" + id).getBody());
  }

  private Map<String, Object> details(JsonNode current, String first, String last, String email) {
    Map<String, Object> body = new HashMap<>();
    body.put("firstName", first);
    body.put("lastName", last);
    body.put("email", email);
    body.put("mobile", current.path("mobile").asText(null));
    body.put("addressLine1", "1 High Street");
    body.put("city", "Rainham");
    body.put("postcode", "RM13 8AA");
    body.put("version", current.get("version").asLong());
    return body;
  }

  @Test
  @DisplayName("a manager fills in a missing name, email and address; the lead shows the name")
  void managerFillsInDetails() throws Exception {
    String id = phoneOnlyCustomer("07795 991587");
    JsonNode before = customer(manager, id);

    var response =
        manager.patch(
            CUSTOMERS + "/" + id, details(before, "Sam", "Lane", "Sam.Lane@Example.test"));

    assertThat(response.getStatusCode().value()).isEqualTo(200);
    JsonNode after = mapper.readTree(response.getBody());
    assertThat(after.get("firstName").asText()).isEqualTo("Sam");
    assertThat(after.get("email").asText()).isEqualTo("sam.lane@example.test");
    assertThat(after.get("postcode").asText()).isEqualTo("RM13 8AA");
    assertThat(after.get("version").asLong()).isGreaterThan(before.get("version").asLong());
    String lead = jdbc.queryForObject("SELECT public_id::text FROM leads LIMIT 1", String.class);
    assertThat(
            mapper
                .readTree(manager.getRaw(LEADS + "/" + lead).getBody())
                .get("customerName")
                .asText())
        .isEqualTo("Sam Lane");
    // The audit row names the fields, never the values.
    String changes =
        jdbc.queryForObject(
            "SELECT changes::text FROM audit_logs WHERE action = 'CUSTOMER_UPDATED'"
                + " ORDER BY id DESC LIMIT 1",
            String.class);
    assertThat(changes)
        .contains("firstName")
        .contains("email")
        .doesNotContain("Sam")
        .doesNotContain("example.test");
  }

  @Test
  @DisplayName(
      "Sales Controller and Receptionist may edit; a Sales Executive may fill in blanks; Stock may not (ADR-115)")
  void whoMayEdit() throws Exception {
    String id = phoneOnlyCustomer("07700 900101");
    HttpSession exec = as("edit.exec" + run + "@example.test", "SALES_EXECUTIVE");
    HttpSession stock = as("edit.stock" + run + "@example.test", "STOCK_CONTROLLER");
    HttpSession controller = as("edit.ctrl" + run + "@example.test", "SALES_CONTROLLER");
    HttpSession reception = as("edit.rec" + run + "@example.test", "RECEPTIONIST");
    Map<String, Object> contact = Map.of("kind", "EMAIL", "value", "x" + run + "@example.test");

    assertThat(exec.getRaw(CUSTOMERS + "/" + id).getStatusCode().value()).isEqualTo(200);
    assertThat(
            exec.patch(CUSTOMERS + "/" + id, details(customer(exec, id), "A", "B", null))
                .getStatusCode()
                .value())
        .isEqualTo(200);
    assertThat(exec.post(CUSTOMERS + "/" + id + "/contacts", contact).getStatusCode().value())
        .isEqualTo(200);
    assertThat(stock.patch(CUSTOMERS + "/" + id, Map.of()).getStatusCode().value()).isEqualTo(403);
    assertThat(stock.post(CUSTOMERS + "/" + id + "/contacts", contact).getStatusCode().value())
        .isEqualTo(403);
    assertThat(asAnonymous().patch(CUSTOMERS + "/" + id, Map.of()).getStatusCode().value())
        .isIn(401, 403);

    assertThat(
            controller
                .patch(CUSTOMERS + "/" + id, details(customer(controller, id), "C", "D", null))
                .getStatusCode()
                .value())
        .isEqualTo(200);
    assertThat(
            reception
                .patch(CUSTOMERS + "/" + id, details(customer(reception, id), "E", "F", null))
                .getStatusCode()
                .value())
        .isEqualTo(200);
  }

  @Test
  @DisplayName(
      "a Sales Executive fills in what is blank but may not change or clear a recorded detail (ADR-115)")
  void salesExecutiveFillsBlanksOnly() throws Exception {
    String id = phoneOnlyCustomer("07700 900102");
    HttpSession exec = as("fill.exec" + run + "@example.test", "SALES_EXECUTIVE");

    // Name, email and address were blank: filling them in is allowed.
    var filled = exec.patch(CUSTOMERS + "/" + id, details(customer(exec, id), "Sam", "Lane", null));
    assertThat(filled.getStatusCode().value()).isEqualTo(200);

    // The email is still blank, so it may be added on its own later.
    Map<String, Object> addEmail =
        details(customer(exec, id), "Sam", "Lane", "sam" + run + "@example.test");
    assertThat(exec.patch(CUSTOMERS + "/" + id, addEmail).getStatusCode().value()).isEqualTo(200);

    // Changing a recorded name is refused, and so is clearing the recorded mobile.
    Map<String, Object> rename =
        details(customer(exec, id), "Samuel", "Lane", "sam" + run + "@example.test");
    assertThat(exec.patch(CUSTOMERS + "/" + id, rename).getStatusCode().value()).isEqualTo(403);
    Map<String, Object> clearMobile =
        details(customer(exec, id), "Sam", "Lane", "sam" + run + "@example.test");
    clearMobile.put("mobile", null);
    assertThat(exec.patch(CUSTOMERS + "/" + id, clearMobile).getStatusCode().value())
        .isEqualTo(403);
    assertThat(customer(exec, id).get("firstName").asText()).isEqualTo("Sam");

    // Removing an extra contact stays with customers.edit_details.
    JsonNode withContact =
        mapper.readTree(
            exec.post(
                    CUSTOMERS + "/" + id + "/contacts",
                    Map.of("kind", "PHONE", "value", "07700 900103"))
                .getBody());
    long contactId = withContact.get("contacts").get(0).get("id").asLong();
    assertThat(exec.delete(CUSTOMERS + "/" + id + "/contacts/" + contactId).getStatusCode().value())
        .isEqualTo(403);

    // A manager may still correct what is recorded.
    Map<String, Object> correct = details(customer(manager, id), "Samuel", "Lane", null);
    assertThat(manager.patch(CUSTOMERS + "/" + id, correct).getStatusCode().value()).isEqualTo(200);
  }

  @Test
  @DisplayName("a stale version and another customer's email are refused")
  void conflicts() throws Exception {
    String first = phoneOnlyCustomer("07700 900201");
    String second = phoneOnlyCustomer("07700 900202");
    JsonNode current = customer(manager, first);
    manager.patch(
        CUSTOMERS + "/" + first,
        details(current, "One", "Person", "taken" + run + "@example.test"));

    // The same version again is stale.
    assertThat(
            manager
                .patch(CUSTOMERS + "/" + first, details(current, "One", "Again", null))
                .getStatusCode()
                .value())
        .isEqualTo(412);
    // The second customer may not take the first one's email, main or extra.
    assertThat(
            manager
                .patch(
                    CUSTOMERS + "/" + second,
                    details(
                        customer(manager, second),
                        "Two",
                        "Person",
                        "taken" + run + "@example.test"))
                .getStatusCode()
                .value())
        .isEqualTo(409);
    assertThat(
            manager
                .post(
                    CUSTOMERS + "/" + second + "/contacts",
                    Map.of("kind", "PHONE", "value", "07700900201"))
                .getStatusCode()
                .value())
        .isEqualTo(409);
  }

  @Test
  @DisplayName("extra phones and emails are listed, matched for new leads, and removable")
  void extraContacts() throws Exception {
    String id = phoneOnlyCustomer("07700 900301");
    var added =
        manager.post(
            CUSTOMERS + "/" + id + "/contacts",
            Map.of("kind", "EMAIL", "value", "Work" + run + "@Example.test", "label", "WORK"));
    assertThat(added.getStatusCode().value()).isEqualTo(200);
    manager.post(
        CUSTOMERS + "/" + id + "/contacts",
        Map.of("kind", "PHONE", "value", "020 7946 0000", "label", "HOME"));
    JsonNode contacts = customer(manager, id).get("contacts");
    assertThat(contacts).hasSize(2);
    assertThat(contacts.get(0).get("value").asText()).isEqualTo("work" + run + "@example.test");
    assertThat(contacts.get(0).get("label").asText()).isEqualTo("WORK");
    assertThat(contacts.get(1).get("value").asText()).isEqualTo("+442079460000");
    // The same contact twice is refused.
    assertThat(
            manager
                .post(
                    CUSTOMERS + "/" + id + "/contacts",
                    Map.of("kind", "EMAIL", "value", "work" + run + "@example.test"))
                .getStatusCode()
                .value())
        .isEqualTo(409);

    // A new enquiry from the second email, or the home number, is recognised as this customer and,
    // as the customer's lead is open, joins it (ADR-135).
    JsonNode byEmail =
        mapper.readTree(
            manager
                .post(
                    LEADS, Map.of("email", "work" + run + "@example.test", "sourceCode", "WEBSITE"))
                .getBody());
    assertThat(byEmail.get("customerPublicId").asText()).isEqualTo(id);
    assertThat(byEmail.get("outcome").asText()).isEqualTo("ATTACHED");
    JsonNode byPhone =
        mapper.readTree(
            manager.post(LEADS, Map.of("phone", "02079460000", "sourceCode", "PHONE")).getBody());
    assertThat(byPhone.get("customerPublicId").asText()).isEqualTo(id);

    long contactId = contacts.get(0).get("id").asLong();
    assertThat(
            manager.delete(CUSTOMERS + "/" + id + "/contacts/" + contactId).getStatusCode().value())
        .isEqualTo(200);
    assertThat(customer(manager, id).get("contacts")).hasSize(1);
  }

  @Test
  @DisplayName("another dealership can neither read nor edit the customer")
  void dealershipIsolation() throws Exception {
    String id = phoneOnlyCustomer("07700 900401");
    var other = dealerships.create();
    users.createActiveIn(other.id(), "edit.other" + run + "@example.test", "SALES_MANAGER");
    HttpSession theirs = new HttpSession(rest, mapper);
    theirs.login("edit.other" + run + "@example.test", TestUserFactory.PASSWORD);

    assertThat(theirs.getRaw(CUSTOMERS + "/" + id).getStatusCode().value()).isEqualTo(404);
    assertThat(
            theirs
                .patch(CUSTOMERS + "/" + id, Map.of("firstName", "X", "version", 0))
                .getStatusCode()
                .value())
        .isEqualTo(404);
    assertThat(
            theirs
                .post(
                    CUSTOMERS + "/" + id + "/contacts",
                    Map.of("kind", "EMAIL", "value", "x@example.test"))
                .getStatusCode()
                .value())
        .isEqualTo(404);
  }

  @Test
  @DisplayName(
      "every change to the profile is listed with who, when and which fields, never the values")
  void changeHistory() throws Exception {
    String id = phoneOnlyCustomer("07795 991588");
    JsonNode before = customer(manager, id);
    manager.patch(CUSTOMERS + "/" + id, details(before, "Sam", "Lane", "sam.lane@example.test"));
    manager.post(
        CUSTOMERS + "/" + id + "/contacts", Map.of("kind", "PHONE", "value", "07700 900123"));

    var response = manager.getRaw(CUSTOMERS + "/" + id + "/changes");
    assertThat(response.getStatusCode().value()).isEqualTo(200);
    JsonNode changes = mapper.readTree(response.getBody());
    assertThat(changes).hasSize(2);
    assertThat(changes.get(0).get("what").asText()).isEqualTo("Added a phone number");
    assertThat(changes.get(1).get("what").asText())
        .startsWith("Changed first name, last name, email")
        .contains("address");
    assertThat(changes.get(1).get("by").asText()).isNotBlank().isNotEqualTo("System");
    assertThat(response.getBody())
        .doesNotContain("Sam")
        .doesNotContain("07700")
        .doesNotContain("Lane");

    // A salesperson may read it; a role without customers.view may not.
    assertThat(
            as("edit.exec" + run + "@example.test", "SALES_EXECUTIVE")
                .getRaw(CUSTOMERS + "/" + id + "/changes")
                .getStatusCode()
                .value())
        .isEqualTo(200);
    assertThat(
            as("edit.stock" + run + "@example.test", "STOCK_CONTROLLER")
                .getRaw(CUSTOMERS + "/" + id + "/changes")
                .getStatusCode()
                .value())
        .isEqualTo(403);

    // Another dealership cannot see that the customer exists.
    var other = dealerships.create();
    users.createActiveIn(other.id(), "edit.far" + run + "@example.test", "SALES_MANAGER");
    HttpSession far = new HttpSession(rest, mapper);
    far.login("edit.far" + run + "@example.test", TestUserFactory.PASSWORD);
    assertThat(far.getRaw(CUSTOMERS + "/" + id + "/changes").getStatusCode().value())
        .isEqualTo(404);
  }
}
