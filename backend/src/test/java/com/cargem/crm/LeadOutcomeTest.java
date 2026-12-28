package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.StageMoves;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * ADR-142 (client 28 Dec): the board has no limit and leads come off it by hand, one or several at
 * a time; follow-ups go with a reassigned lead and close with a lost one; a lead won or lost by
 * mistake is reopened.
 */
@Tag("integration")
class LeadOutcomeTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String ACTIVITIES = "/api/v1/crm/activities";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession manager;
  private HttpSession controller;
  private HttpSession exec;
  private long execId;
  private long otherId;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    manager = as("out.mgr" + run + "@example.test", "SALES_MANAGER");
    controller = as("out.ctl" + run + "@example.test", "SALES_CONTROLLER");
    exec = as("out.exec" + run + "@example.test", "SALES_EXECUTIVE");
    as("out.other" + run + "@example.test", "SALES_EXECUTIVE");
    execId = userId("out.exec");
    otherId = userId("out.other");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private long userId(String prefix) {
    return jdbc.queryForObject(
        "SELECT id FROM users WHERE email = ?", Long.class, prefix + run + "@example.test");
  }

  private JsonNode json(org.springframework.http.ResponseEntity<String> r) throws Exception {
    return mapper.readTree(r.getBody());
  }

  private String lead(String phone) throws Exception {
    return json(exec.post(
            LEADS, Map.of("phone", phone, "firstName", "Sam", "sourceCode", "WEBSITE")))
        .get("publicId")
        .asText();
  }

  private long call(HttpSession who, String lead, Long responsible) throws Exception {
    Map<String, Object> body =
        new java.util.HashMap<>(
            Map.of(
                "leadPublicId",
                lead,
                "typeCode",
                "CALL",
                "dueAt",
                Instant.now().plus(Duration.ofHours(3)).toString()));
    if (responsible != null) {
      body.put("responsibleUserId", responsible);
    }
    return json(who.post(ACTIVITIES, body)).get("id").asLong();
  }

  private int status(HttpSession who, String path, Object body) {
    return who.post(path, body).getStatusCode().value();
  }

  private Map<String, Object> activity(long id) {
    return jdbc.queryForMap(
        "SELECT status, responsible_user_id, cancel_reason FROM crm_activities WHERE id = ?", id);
  }

  private String stageOf(String lead) throws Exception {
    return json(manager.getRaw(LEADS + "/" + lead)).get("stageCode").asText();
  }

  @Test
  @DisplayName("more than 500 open leads all show, and the later stages are not cut")
  void boardHasNoLimit() throws Exception {
    String reserved = lead("07700 900801");
    manager.post(LEADS + "/" + reserved + "/stage", StageMoves.into("RESERVED_DEPOSIT"));
    jdbc.update(
        "INSERT INTO leads (dealership_id, site_id, source_id, stage_id, vehicle_vrm,"
            + " customer_match, intake_first_name)"
            + " SELECT l.dealership_id, l.site_id, l.source_id, s.id, 'BULK' || n, 'NONE', 'Bulk'"
            + " FROM leads l JOIN pipeline_stages s ON s.dealership_id = l.dealership_id"
            + "   AND s.board = 'LEAD' AND s.code = 'NEW_LEAD', generate_series(1, 520) n"
            + " WHERE l.public_id = ?::uuid",
        reserved);
    JsonNode board = json(manager.getRaw("/api/v1/crm/board"));
    assertThat(board.get("totalOpen").asLong()).isEqualTo(521);
    long shown = 0;
    for (JsonNode column : board.get("columns")) {
      shown += column.get("leads").size();
    }
    assertThat(shown).isEqualTo(521);
    assertThat(board.toString()).contains(reserved);
  }

  @Test
  @DisplayName("a controller hides several leads at once; a salesperson cannot; all or none")
  void hideSeveral() throws Exception {
    String a = lead("07700 900802");
    String b = lead("07700 900803");
    String c = lead("07700 900804");
    String path = LEADS + "/board-visibility";
    Map<String, Object> two = Map.of("leads", List.of(a, b), "hidden", true);
    assertThat(status(exec, path, two)).isEqualTo(403);

    var done = controller.post(path, two);
    assertThat(done.getStatusCode().value()).isEqualTo(200);
    assertThat(json(done).get("changed").asInt()).isEqualTo(2);
    assertThat(manager.getRaw("/api/v1/crm/board").getBody()).doesNotContain(a, b).contains(c);
    assertThat(controller.getRaw("/api/v1/crm/board?includeHidden=true").getBody())
        .contains(a, b, c);

    // One unknown lead and nothing changes.
    assertThat(
            status(
                controller,
                path,
                Map.of(
                    "leads", List.of(c, java.util.UUID.randomUUID().toString()), "hidden", true)))
        .isEqualTo(404);
    assertThat(manager.getRaw("/api/v1/crm/board").getBody()).contains(c);
    assertThat(status(controller, path, Map.of("leads", List.of(), "hidden", true))).isEqualTo(422);
    // One at a time too, back on the board.
    assertThat(status(controller, LEADS + "/" + a + "/board-visibility", Map.of("hidden", false)))
        .isEqualTo(200);
    assertThat(manager.getRaw("/api/v1/crm/board").getBody()).contains(a);
  }

  @Test
  @DisplayName("open follow-ups move with the lead; a colleague's own booking and done ones stay")
  void followUpsMove() throws Exception {
    String lead = lead("07700 900805");
    long open = call(exec, lead, null);
    long done = call(exec, lead, null);
    exec.post(ACTIVITIES + "/" + done + "/complete", Map.of());
    long managers = call(manager, lead, userId("out.mgr"));

    assertThat(status(manager, LEADS + "/" + lead + "/assign", Map.of("userId", otherId)))
        .isEqualTo(200);
    assertThat(activity(open).get("responsible_user_id")).isEqualTo(otherId);
    assertThat(activity(done).get("responsible_user_id")).isEqualTo(execId);
    assertThat(activity(managers).get("responsible_user_id")).isEqualTo(userId("out.mgr"));
    assertThat(json(exec.getRaw("/api/v1/crm/my-day")).toString()).doesNotContain(lead);
  }

  @Test
  @DisplayName("a lead unassigned first still hands its follow-ups to the next salesperson")
  void followUpsMoveAfterUnassigned() throws Exception {
    String lead = lead("07700 900806");
    long open = call(exec, lead, null);
    manager.post(LEADS + "/" + lead + "/assign", new java.util.HashMap<>());
    assertThat(activity(open).get("responsible_user_id")).isEqualTo(execId);
    manager.post(LEADS + "/" + lead + "/assign", Map.of("userId", otherId));
    assertThat(activity(open).get("responsible_user_id")).isEqualTo(otherId);
  }

  @Test
  @DisplayName("follow-ups close with a lost lead; reopening brings back only those")
  void lostAndReopened() throws Exception {
    String lead = lead("07700 900807");
    long open = call(exec, lead, null);
    long cancelled = call(exec, lead, null);
    exec.post(ACTIVITIES + "/" + cancelled + "/cancel", Map.of("reason", "Not needed"));

    assertThat(status(exec, LEADS + "/" + lead + "/lost", Map.of("reasonCode", "PRICE")))
        .isEqualTo(200);
    assertThat(activity(open).get("status")).isEqualTo("CANCELLED");
    assertThat(activity(open).get("cancel_reason")).isEqualTo("Lead marked lost");
    // A second time is a plain refusal, not a server error.
    assertThat(status(exec, LEADS + "/" + lead + "/lost", Map.of("reasonCode", "PRICE")))
        .isEqualTo(422);

    // Sales Manager and System Admin only.
    String reopen = LEADS + "/" + lead + "/reopen";
    assertThat(status(exec, reopen, Map.of())).isEqualTo(403);
    assertThat(status(controller, reopen, Map.of())).isEqualTo(403);
    var back = manager.post(reopen, Map.of());
    assertThat(back.getStatusCode().value()).isEqualTo(200);
    assertThat(json(back).hasNonNull("lostAt")).isFalse();
    assertThat(json(back).get("stageCode").asText()).isEqualTo("NEW_LEAD");
    assertThat(activity(open).get("status")).isEqualTo("OPEN");
    assertThat(activity(cancelled).get("status")).isEqualTo("CANCELLED");
    assertThat(status(manager, reopen, Map.of())).isEqualTo(422);
  }

  @Test
  @DisplayName("a won lead goes back to the stage it was won from, and back on the board")
  void wonAndReopened() throws Exception {
    String lead = lead("07700 900808");
    manager.post(LEADS + "/" + lead + "/stage", StageMoves.into("RESERVED_DEPOSIT"));
    manager.post(LEADS + "/" + lead + "/stage", Map.of("stageCode", "WON"));
    manager.post(LEADS + "/" + lead + "/board-visibility", Map.of("hidden", true));

    HttpSession admin = as("out.adm" + run + "@example.test", "SYSTEM_ADMIN");
    var back = admin.post(LEADS + "/" + lead + "/reopen", Map.of());
    assertThat(back.getStatusCode().value()).isEqualTo(200);
    assertThat(json(back).hasNonNull("wonAt")).isFalse();
    assertThat(stageOf(lead)).isEqualTo("RESERVED_DEPOSIT");
    assertThat(manager.getRaw("/api/v1/crm/board").getBody()).contains(lead);
    // It is an ordinary open lead again.
    assertThat(status(exec, LEADS + "/" + lead + "/stage", StageMoves.into("HANDOVER")))
        .isEqualTo(200);
  }

  @Test
  @DisplayName("a lead is not reopened beside the customer's newer open lead")
  void notBesideANewerLead() throws Exception {
    String first = lead("07700 900809");
    exec.post(LEADS + "/" + first + "/lost", Map.of("reasonCode", "PRICE"));
    String second = lead("07700 900809");
    assertThat(second).isNotEqualTo(first);
    var refused = manager.post(LEADS + "/" + first + "/reopen", Map.of());
    assertThat(refused.getStatusCode().value()).isEqualTo(422);
    assertThat(refused.getBody()).contains("newer open lead");
  }

  @Test
  @DisplayName("another dealership can neither hide nor reopen this one's leads")
  void otherDealership() throws Exception {
    String lead = lead("07700 900810");
    exec.post(LEADS + "/" + lead + "/lost", Map.of("reasonCode", "PRICE"));
    long far = dealerships.create().id();
    String email = "out.far" + run + "@example.test";
    users.createActiveIn(far, email, "SYSTEM_ADMIN");
    HttpSession stranger = asAnonymous();
    stranger.login(email, com.cargem.support.TestUserFactory.PASSWORD);
    assertThat(status(stranger, LEADS + "/" + lead + "/reopen", Map.of())).isEqualTo(404);
    assertThat(
            status(
                stranger,
                LEADS + "/board-visibility",
                Map.of("leads", List.of(lead), "hidden", true)))
        .isEqualTo(404);
  }
}
