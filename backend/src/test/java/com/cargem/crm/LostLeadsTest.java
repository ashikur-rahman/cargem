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

/** EP-LBC-025: lost leads for the list view (client 21 Dec). */
@Tag("integration")
class LostLeadsTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private String lead(HttpSession who, String phone) throws Exception {
    return mapper
        .readTree(
            who.post(LEADS, Map.of("phone", phone, "sourceCode", "WEBSITE", "firstName", "Lou"))
                .getBody())
        .get("publicId")
        .asText();
  }

  private String lostReason() {
    return jdbc.queryForObject(
        "SELECT code FROM lost_reasons WHERE is_active ORDER BY id LIMIT 1", String.class);
  }

  private void markLost(HttpSession who, String publicId) throws Exception {
    var r = who.post(LEADS + "/" + publicId + "/lost", Map.of("reasonCode", lostReason()));
    assertThat(r.getStatusCode().value()).isEqualTo(200);
  }

  private JsonNode lost(HttpSession who) throws Exception {
    return mapper.readTree(who.getRaw(LEADS + "/lost").getBody());
  }

  @Test
  @DisplayName("lost leads are listed newest first, a salesperson sees only their own")
  void listedAndScoped() throws Exception {
    HttpSession manager = as("ll.mgr" + run + "@example.test", "SALES_MANAGER");
    HttpSession exec = as("ll.exec" + run + "@example.test", "SALES_EXECUTIVE");
    String mine = lead(exec, "07700 900901");
    String theirs = lead(manager, "07700 900902");
    lead(manager, "07700 900903"); // still open: not listed
    markLost(exec, mine);
    markLost(manager, theirs);

    JsonNode all = lost(manager);
    assertThat(all.get("total").asLong()).isEqualTo(2);
    assertThat(all.get("leads")).hasSize(2);
    assertThat(all.get("leads").get(0).get("publicId").asText()).isEqualTo(theirs);
    assertThat(all.get("leads").get(0).get("open").asBoolean()).isFalse();

    JsonNode own = lost(exec);
    assertThat(own.get("total").asLong()).isEqualTo(1);
    assertThat(own.get("leads").get(0).get("publicId").asText()).isEqualTo(mine);
  }

  @Test
  @DisplayName("another dealership sees none; without crm.view_lead it is refused")
  void isolationAndPermission() throws Exception {
    HttpSession manager = as("ll.mgr2" + run + "@example.test", "SALES_MANAGER");
    markLost(manager, lead(manager, "07700 900904"));

    var other = dealerships.create();
    users.createActiveIn(other.id(), "ll.far" + run + "@example.test", "SALES_MANAGER");
    HttpSession far = new HttpSession(rest, mapper);
    far.login("ll.far" + run + "@example.test", TestUserFactory.PASSWORD);
    assertThat(lost(far).get("total").asLong()).isZero();

    HttpSession finance = as("ll.fin" + run + "@example.test", "FINANCE_OFFICER");
    assertThat(finance.getRaw(LEADS + "/lost").getStatusCode().value()).isEqualTo(403);
  }
}
