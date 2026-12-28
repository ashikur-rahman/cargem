package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

/** ADR-143: stage titles and targets in clock hours (EP-LBC-031, EP-LBC-032). */
@Tag("security")
class StageSettingsTest extends IntegrationTestBase {

  private static final String STAGES = "/api/v1/crm/stages";
  private static final AtomicInteger RUN = new AtomicInteger();
  private static final ObjectMapper JSON = new ObjectMapper();

  @Autowired private SecondDealership dealerships;

  private List<Map<String, Object>> saved;

  @BeforeEach
  void keepStages() {
    saved =
        jdbc.queryForList(
            "SELECT id, label, target_hours, warning_hours, position FROM pipeline_stages"
                + " WHERE board = 'LEAD'");
  }

  @AfterEach
  void restoreStages() {
    for (Map<String, Object> s : saved) {
      jdbc.update(
          "UPDATE pipeline_stages SET label = ?, target_hours = ?, warning_hours = ?, position = ?"
              + " WHERE id = ?",
          s.get("label"),
          s.get("target_hours"),
          s.get("warning_hours"),
          s.get("position"),
          s.get("id"));
    }
    dealerships.removeAllButCargem();
  }

  private JsonNode json(ResponseEntity<String> r) throws Exception {
    return JSON.readTree(r.getBody());
  }

  private JsonNode stage(JsonNode list, String code) {
    for (JsonNode s : list) {
      if (code.equals(s.get("code").asText())) {
        return s;
      }
    }
    throw new AssertionError("no stage " + code);
  }

  @Test
  @DisplayName("The client's starting targets are in clock hours and Won has none")
  void startingTargets() throws Exception {
    HttpSession admin = as("stage.adm" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    JsonNode list = json(admin.getRaw(STAGES));
    assertThat(stage(list, "NEW_LEAD").get("targetHours").asInt()).isEqualTo(48);
    assertThat(stage(list, "QUALIFIED").get("targetHours").asInt()).isEqualTo(48);
    assertThat(stage(list, "QUALIFIED").get("label").asText()).isEqualTo("Commu. Started");
    assertThat(stage(list, "BOOKING_VIEWING").get("targetHours").asInt()).isEqualTo(48);
    assertThat(stage(list, "RESERVED_DEPOSIT").get("targetHours").asInt()).isEqualTo(24);
    assertThat(stage(list, "HANDOVER").get("targetHours").asInt()).isEqualTo(24);
    assertThat(
            stage(list, "WON").path("targetHours").isMissingNode()
                || stage(list, "WON").path("targetHours").isNull())
        .isTrue();
  }

  @Test
  @DisplayName(
      "A Sales Manager changes a title and a target; the board shows them and it is audited")
  void managerChangesATarget() throws Exception {
    HttpSession manager =
        as("stage.mgr" + RUN.incrementAndGet() + "@example.test", "SALES_MANAGER");
    JsonNode handover = stage(json(manager.getRaw(STAGES)), "HANDOVER");
    ResponseEntity<String> r =
        manager.put(
            STAGES,
            Map.of(
                "stages",
                List.of(
                    Map.of(
                        "code",
                        "HANDOVER",
                        "label",
                        "Handover today",
                        "targetHours",
                        12,
                        "warningHours",
                        3,
                        "version",
                        handover.get("version").asInt()))));
    assertThat(r.getStatusCode().value()).isEqualTo(200);
    JsonNode after = stage(json(r), "HANDOVER");
    assertThat(after.get("targetHours").asInt()).isEqualTo(12);
    assertThat(after.get("warningHours").asInt()).isEqualTo(3);
    assertThat(after.get("version").asInt()).isEqualTo(handover.get("version").asInt() + 1);

    JsonNode board = json(manager.getRaw("/api/v1/crm/board"));
    for (JsonNode column : board.get("columns")) {
      if ("HANDOVER".equals(column.get("code").asText())) {
        assertThat(column.get("label").asText()).isEqualTo("Handover today");
        assertThat(column.get("targetHours").asInt()).isEqualTo(12);
      }
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'SETTING_CHANGED'"
                    + " AND entity_type = 'CRM_STAGE' AND changes->>'stage' = 'HANDOVER'"
                    + " AND changes->>'targetHours' = '24 -> 12'",
                Integer.class))
        .isGreaterThanOrEqualTo(1);
  }

  @Test
  @DisplayName("A stale version, a final stage's target or an out-of-range value changes nothing")
  void refusals() throws Exception {
    HttpSession admin = as("stage.ref" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    JsonNode list = json(admin.getRaw(STAGES));
    int newVersion = stage(list, "NEW_LEAD").get("version").asInt();
    int wonVersion = stage(list, "WON").get("version").asInt();

    assertThat(put(admin, "NEW_LEAD", "New Lead", 10, newVersion + 7)).isEqualTo(412);
    assertThat(put(admin, "WON", "Won / Sold", 10, wonVersion)).isEqualTo(422);
    assertThat(put(admin, "NEW_LEAD", "New Lead", 0, newVersion)).isEqualTo(422);
    assertThat(put(admin, "NEW_LEAD", " ", 48, newVersion)).isEqualTo(422);
    assertThat(put(admin, "NO_SUCH", "X", 48, 0)).isEqualTo(404);
    assertThat(stage(json(admin.getRaw(STAGES)), "NEW_LEAD").get("targetHours").asInt())
        .isEqualTo(48);
  }

  @Test
  @DisplayName("The working stages are reordered; Won stays last; a partial order is refused")
  void reorder() throws Exception {
    HttpSession admin = as("stage.ord" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    JsonNode list = json(admin.getRaw(STAGES));
    List<Map<String, Object>> all = new java.util.ArrayList<>();
    List<String> working = new java.util.ArrayList<>();
    for (JsonNode st : list) {
      Map<String, Object> change = new java.util.HashMap<>();
      change.put("code", st.get("code").asText());
      change.put("label", st.get("label").asText());
      change.put(
          "targetHours", st.path("targetHours").isNumber() ? st.get("targetHours").asInt() : null);
      change.put("version", st.get("version").asInt());
      all.add(change);
      if (!st.get("terminal").asBoolean()) {
        working.add(st.get("code").asText());
      }
    }
    List<String> reversed = new java.util.ArrayList<>(working);
    java.util.Collections.reverse(reversed);

    assertThat(
            admin
                .put(STAGES, Map.of("stages", all, "order", working.subList(1, working.size())))
                .getStatusCode()
                .value())
        .isEqualTo(422);
    ResponseEntity<String> r = admin.put(STAGES, Map.of("stages", all, "order", reversed));
    assertThat(r.getStatusCode().value()).isEqualTo(200);
    List<String> codes = new java.util.ArrayList<>();
    json(r).forEach(st -> codes.add(st.get("code").asText()));
    List<String> expected = new java.util.ArrayList<>(reversed);
    expected.add("WON");
    assertThat(codes).isEqualTo(expected);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'SETTING_CHANGED'"
                    + " AND entity_type = 'CRM_STAGE' AND changes ? 'order'",
                Integer.class))
        .isGreaterThanOrEqualTo(1);
  }

  @Test
  @DisplayName("Only crm.configure reads or changes the stage settings")
  void onlyConfigure() {
    int run = RUN.incrementAndGet();
    HttpSession exec = as("stage.exec" + run + "@example.test", "SALES_EXECUTIVE");
    HttpSession controller = as("stage.ctl" + run + "@example.test", "SALES_CONTROLLER");
    assertThat(exec.getRaw(STAGES).getStatusCode().value()).isEqualTo(403);
    assertThat(controller.getRaw(STAGES).getStatusCode().value()).isEqualTo(403);
    assertThat(put(exec, "NEW_LEAD", "Mine", 1, 0)).isEqualTo(403);
  }

  @Test
  @DisplayName("Another dealership's stages are neither shown nor changed")
  void dealershipIsolation() throws Exception {
    SecondDealership.Ids other = dealerships.create();
    String name = "stage.other" + RUN.incrementAndGet();
    users.createActiveIn(other.id(), name + "@example.test", "SYSTEM_ADMIN");
    HttpSession otherAdmin = asAnonymous();
    otherAdmin.login(name + "@example.test", TestUserFactory.PASSWORD);

    JsonNode theirs = json(otherAdmin.getRaw(STAGES));
    int version = stage(theirs, "NEW_LEAD").get("version").asInt();
    assertThat(put(otherAdmin, "NEW_LEAD", "Theirs", 5, version)).isEqualTo(200);

    HttpSession mine = as("stage.mine" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    JsonNode ours = stage(json(mine.getRaw(STAGES)), "NEW_LEAD");
    assertThat(ours.get("label").asText()).isEqualTo("New Lead");
    assertThat(ours.get("targetHours").asInt()).isEqualTo(48);
  }

  private int put(HttpSession who, String code, String label, int hours, int version) {
    return who.put(
            STAGES,
            Map.of(
                "stages",
                List.of(
                    Map.of(
                        "code", code,
                        "label", label,
                        "targetHours", hours,
                        "version", version))))
        .getStatusCode()
        .value();
  }
}
