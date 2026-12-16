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

/** Each person's default Leads view (ADR-105, EP-LBC-014/015). */
@Tag("integration")
class CrmPreferenceTest extends IntegrationTestBase {

  private static final String PREFS = "/api/v1/crm/preferences";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    run = RUN.incrementAndGet();
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private JsonNode read(HttpSession who) throws Exception {
    var response = who.getRaw(PREFS);
    assertThat(response.getStatusCode().value()).isEqualTo(200);
    return mapper.readTree(response.getBody());
  }

  @Test
  @DisplayName("with no choice, a Sales Executive opens the board and a Sales Manager the list")
  void defaultsByCapability() throws Exception {
    JsonNode exec = read(as("pref.exec" + run + "@example.test", "SALES_EXECUTIVE"));
    assertThat(exec.get("leadView").asText()).isEqualTo("BOARD");
    assertThat(exec.get("chosen").asBoolean()).isFalse();
    assertThat(
            read(as("pref.mgr" + run + "@example.test", "SALES_MANAGER")).get("leadView").asText())
        .isEqualTo("LIST");
    assertThat(
            read(as("pref.ctrl" + run + "@example.test", "SALES_CONTROLLER"))
                .get("leadView")
                .asText())
        .isEqualTo("LIST");
  }

  @Test
  @DisplayName("a person's choice is kept and wins over the default")
  void choiceIsKept() throws Exception {
    HttpSession exec = as("pref.exec2" + run + "@example.test", "SALES_EXECUTIVE");
    var put = exec.put(PREFS, Map.of("leadView", "LIST"));
    assertThat(put.getStatusCode().value()).isEqualTo(200);
    JsonNode after = read(exec);
    assertThat(after.get("leadView").asText()).isEqualTo("LIST");
    assertThat(after.get("chosen").asBoolean()).isTrue();

    HttpSession manager = as("pref.mgr2" + run + "@example.test", "SALES_MANAGER");
    manager.put(PREFS, Map.of("leadView", "BOARD"));
    assertThat(read(manager).get("leadView").asText()).isEqualTo("BOARD");
  }

  @Test
  @DisplayName("nonsense is refused, and someone without lead access cannot use it")
  void refusals() throws Exception {
    HttpSession exec = as("pref.exec3" + run + "@example.test", "SALES_EXECUTIVE");
    assertThat(exec.put(PREFS, Map.of("leadView", "GRID")).getStatusCode().value()).isEqualTo(422);
    HttpSession reception = as("pref.rec" + run + "@example.test", "RECEPTIONIST");
    assertThat(reception.getRaw(PREFS).getStatusCode().value()).isEqualTo(403);
    assertThat(reception.put(PREFS, Map.of("leadView", "LIST")).getStatusCode().value())
        .isEqualTo(403);
    assertThat(asAnonymous().getRaw(PREFS).getStatusCode().value()).isIn(401, 403);
  }

  @Test
  @DisplayName("a choice in one dealership is not seen in another")
  void dealershipIsolation() throws Exception {
    HttpSession ours = as("pref.ours" + run + "@example.test", "SALES_MANAGER");
    ours.put(PREFS, Map.of("leadView", "BOARD"));

    var other = dealerships.create();
    users.createActiveIn(other.id(), "pref.theirs" + run + "@example.test", "SALES_MANAGER");
    HttpSession theirs = new HttpSession(rest, mapper);
    theirs.login("pref.theirs" + run + "@example.test", TestUserFactory.PASSWORD);

    JsonNode their = read(theirs);
    assertThat(their.get("leadView").asText()).isEqualTo("LIST");
    assertThat(their.get("chosen").asBoolean()).isFalse();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM crm_user_preferences WHERE dealership_id = ?",
                Integer.class,
                other.id()))
        .isZero();
  }
}
