package com.cargem.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** EP-MAIL permissions and dealership isolation (AGENTS §6.1, §6.1a). */
@Tag("security")
class EmailIntakeSecurityTest extends IntegrationTestBase {

  private static final String MOCK = "/api/v1/integrations/email/mock";
  private static final String ITEMS = "/api/v1/integrations/email/items";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private SecondDealership.Ids other;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE integration_ingestion, integration_connectors CASCADE");
    other = dealerships.create();
  }

  @AfterEach
  void tearDown() {
    jdbc.execute("TRUNCATE TABLE integration_ingestion, integration_connectors CASCADE");
    dealerships.removeAllButCargem();
  }

  @Test
  @DisplayName(
      "without integrations.* or crm.assign_lead the list, review actions and upload are refused")
  void salesStaffAreRefused() throws Exception {
    HttpSession sales =
        as("mail.sales" + RUN.incrementAndGet() + "@example.test", "SALES_EXECUTIVE");
    assertThat(sales.getRaw(ITEMS).getStatusCode().value()).isEqualTo(403);
    assertThat(sales.post(MOCK, body("cargurus-web.eml")).getStatusCode().value()).isEqualTo(403);
    assertThat(sales.getRaw(ITEMS + "/1").getStatusCode().value()).isEqualTo(403);
    assertThat(sales.post(ITEMS + "/1/retry", Map.of()).getStatusCode().value()).isEqualTo(403);
    assertThat(sales.post(ITEMS + "/1/dismiss", Map.of()).getStatusCode().value()).isEqualTo(403);
    assertThat(
            sales
                .post(ITEMS + "/1/lead", Map.of("firstName", "A", "sourceCode", "WEBSITE"))
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM integration_ingestion", Integer.class))
        .isZero();
  }

  @Test
  @DisplayName("anonymous requests are refused")
  void anonymousIsRefused() throws Exception {
    assertThat(asAnonymous().getRaw(ITEMS).getStatusCode().value()).isIn(401, 403);
    assertThat(asAnonymous().post(MOCK, body("cargurus-web.eml")).getStatusCode().value())
        .isIn(401, 403);
  }

  @Test
  @DisplayName("each dealership sees only its own received emails, even for the same message")
  void itemsArePerDealership() throws Exception {
    int run = RUN.incrementAndGet();
    HttpSession cargemAdmin = as("mail.cargem" + run + "@example.test", "SYSTEM_ADMIN");
    String otherName = "mail.other" + run;
    users.createActiveIn(other.id(), otherName + "@example.test", "SYSTEM_ADMIN");
    HttpSession otherAdmin = asAnonymous();
    otherAdmin.login(otherName + "@example.test", TestUserFactory.PASSWORD);

    assertThat(cargemAdmin.post(MOCK, body("cargurus-web.eml")).getStatusCode().value())
        .isEqualTo(200);
    assertThat(otherAdmin.post(MOCK, body("cargurus-web.eml")).getStatusCode().value())
        .isEqualTo(200);

    assertThat(mapper.readTree(cargemAdmin.getRaw(ITEMS).getBody()).get("items")).hasSize(1);
    assertThat(mapper.readTree(otherAdmin.getRaw(ITEMS).getBody()).get("items")).hasSize(1);
    long cargemItem =
        mapper.readTree(cargemAdmin.getRaw(ITEMS).getBody()).get("items").get(0).get("id").asLong();
    assertThat(otherAdmin.getRaw(ITEMS + "/" + cargemItem).getStatusCode().value()).isEqualTo(404);
    assertThat(
            otherAdmin.post(ITEMS + "/" + cargemItem + "/retry", Map.of()).getStatusCode().value())
        .isEqualTo(404);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(DISTINCT i.dealership_id) FROM integration_ingestion i"
                    + " JOIN leads l ON l.id = i.lead_id AND l.dealership_id = i.dealership_id",
                Integer.class))
        .isEqualTo(2);
  }

  @Test
  @DisplayName("managers and controllers review (ADR-109) but cannot upload or read the mailbox")
  void reviewersReviewButDoNotManageTheMailbox() throws Exception {
    int run = RUN.incrementAndGet();
    HttpSession cargemAdmin = as("mail.adm" + run + "@example.test", "SYSTEM_ADMIN");
    cargemAdmin.post(MOCK, body("unknown-sender.eml"));
    cargemAdmin.post(MOCK, body("forwarded-unknown.eml"));
    long first =
        mapper.readTree(cargemAdmin.getRaw(ITEMS).getBody()).get("items").get(0).get("id").asLong();
    long second =
        mapper.readTree(cargemAdmin.getRaw(ITEMS).getBody()).get("items").get(1).get("id").asLong();

    for (String role : new String[] {"SALES_MANAGER", "SALES_CONTROLLER"}) {
      HttpSession reviewer = as("mail." + role.toLowerCase() + run + "@example.test", role);
      assertThat(reviewer.getRaw(ITEMS).getStatusCode().value()).as(role).isEqualTo(200);
      assertThat(reviewer.getRaw(ITEMS + "/" + first).getStatusCode().value()).isEqualTo(200);
      assertThat(reviewer.post(MOCK, body("cargurus-web.eml")).getStatusCode().value())
          .isEqualTo(403);
      assertThat(reviewer.getRaw("/api/v1/integrations/email/mailbox").getStatusCode().value())
          .isEqualTo(403);
    }
    HttpSession manager = as("mail.mgr" + run + "@example.test", "SALES_MANAGER");
    assertThat(manager.post(ITEMS + "/" + first + "/dismiss", Map.of()).getStatusCode().value())
        .isEqualTo(200);
    HttpSession controller = as("mail.ctl" + run + "@example.test", "SALES_CONTROLLER");
    assertThat(
            controller
                .post(
                    ITEMS + "/" + second + "/lead",
                    Map.of("firstName", "Quinn", "sourceCode", "WEBSITE"))
                .getStatusCode()
                .value())
        .isEqualTo(200);

    // Another dealership cannot act on these items.
    String otherName = "mail.far" + run;
    users.createActiveIn(other.id(), otherName + "@example.test", "SALES_MANAGER");
    HttpSession far = asAnonymous();
    far.login(otherName + "@example.test", TestUserFactory.PASSWORD);
    assertThat(far.post(ITEMS + "/" + first + "/dismiss", Map.of()).getStatusCode().value())
        .isEqualTo(404);
    assertThat(
            far.post(
                    ITEMS + "/" + second + "/lead",
                    Map.of("firstName", "X", "sourceCode", "WEBSITE"))
                .getStatusCode()
                .value())
        .isEqualTo(404);
  }

  private Map<String, String> body(String fixture) throws Exception {
    return Map.of(
        "fileName",
        fixture,
        "contentBase64",
        Base64.getEncoder()
            .encodeToString(
                EmailIngestionTest.fixture(fixture).getBytes(StandardCharsets.ISO_8859_1)));
  }
}
