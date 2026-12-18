package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** EP-LBC-024: the "assigned to you" notice (client 18 Dec). */
@Tag("integration")
class AssignedToMeTest extends IntegrationTestBase {

  private static final String CRM = "/api/v1/crm";
  private static final String LEADS = CRM + "/leads";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private String execEmail;
  private HttpSession exec;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    execEmail = "atm.exec" + run + "@example.test";
    exec = as(execEmail, "SALES_EXECUTIVE");
    manager = as("atm.mgr" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private long userId(String email) {
    return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
  }

  private String lead(HttpSession who, String phone) throws Exception {
    return mapper
        .readTree(
            who.post(LEADS, Map.of("phone", phone, "sourceCode", "WEBSITE", "firstName", "Nia"))
                .getBody())
        .get("publicId")
        .asText();
  }

  private JsonNode mine(HttpSession who, String since) throws Exception {
    String q = since == null ? "" : "?since=" + since;
    return mapper.readTree(who.getRaw(CRM + "/assigned-to-me" + q).getBody());
  }

  @Test
  @DisplayName("a manager's hand-off reaches the salesperson; their own enquiries do not")
  void handOffIsNews() throws Exception {
    Instant before = Instant.now().minusSeconds(1);
    lead(exec, "07700 900801"); // the exec's own enquiry: assigned to them by themselves
    String handed = lead(manager, "07700 900802");
    var assigned =
        manager.post(
            LEADS + "/" + handed + "/assign", Map.of("userId", userId(execEmail), "reason", "x"));
    assertThat(assigned.getStatusCode().value()).isEqualTo(200);

    JsonNode news = mine(exec, before.toString());
    assertThat(news).hasSize(1);
    assertThat(news.get(0).get("leadPublicId").asText()).isEqualTo(handed);
    // The manager took the enquiry (CREATED), so handing it on is a REASSIGN.
    assertThat(news.get(0).get("assignmentType").asText()).isEqualTo("REASSIGN");
    assertThat(news.get(0).get("actorName").asText()).isNotBlank();

    // Nothing after the moment of the hand-off.
    String after = news.get(0).get("assignedAt").asText();
    assertThat(mine(exec, after)).isEmpty();
    // The manager handed it on, so it is not news to them.
    assertThat(mine(manager, before.toString())).isEmpty();
  }

  @Test
  @DisplayName("a lead taken back is no longer reported; another dealership sees nothing")
  void reassignedAwayAndIsolation() throws Exception {
    Instant before = Instant.now().minusSeconds(1);
    String handed = lead(manager, "07700 900803");
    manager.post(
        LEADS + "/" + handed + "/assign", Map.of("userId", userId(execEmail), "reason", "x"));
    manager.post(LEADS + "/" + handed + "/assign", Map.of("reason", "taken back"));
    assertThat(mine(exec, before.toString())).isEmpty();

    var other = dealerships.create();
    users.createActiveIn(other.id(), "atm.far" + run + "@example.test", "SALES_EXECUTIVE");
    HttpSession far = new HttpSession(rest, mapper);
    far.login("atm.far" + run + "@example.test", TestUserFactory.PASSWORD);
    assertThat(mine(far, null)).isEmpty();

    HttpSession finance = as("atm.fin" + run + "@example.test", "FINANCE_OFFICER");
    assertThat(finance.getRaw(CRM + "/assigned-to-me").getStatusCode().value()).isEqualTo(403);
  }
}
