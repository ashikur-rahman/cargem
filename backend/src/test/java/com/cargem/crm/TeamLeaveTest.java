package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Sales teams and staff leave (ADR-110, EP-TEAM, EP-LEAVE), and leave in automatic assignment. */
@Tag("integration")
class TeamLeaveTest extends IntegrationTestBase {

  private static final String TEAMS = "/api/v1/crm/teams";
  private static final String LEAVE = "/api/v1/crm/leave";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    jdbc.execute("TRUNCATE TABLE crm_assignment_settings, lead_routing_turns, staff_leave");
    jdbc.execute("TRUNCATE TABLE teams CASCADE");
    jdbc.update("UPDATE users SET status = 'SUSPENDED' WHERE status = 'ACTIVE'");
    run = RUN.incrementAndGet();
    manager = as("team.manager" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private long executive(String name) {
    return users.createActive("team." + name + run + "@example.test", "SALES_EXECUTIVE").getId();
  }

  private static String today() {
    return LocalDate.now(ZoneId.of("Europe/London")).toString();
  }

  private JsonNode json(org.springframework.http.ResponseEntity<String> r) throws Exception {
    assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(200);
    return mapper.readTree(r.getBody());
  }

  @Test
  @DisplayName("a manager creates teams, and adding someone moves them out of their old team")
  void teamsHoldEachExecutiveOnce() throws Exception {
    long a = executive("a");
    JsonNode north = json(manager.post(TEAMS, Map.of("name", "North")));
    long northId = north.get("teams").get(0).get("id").asLong();
    long southId =
        json(manager.post(TEAMS, Map.of("name", "South"))).get("teams").get(1).get("id").asLong();
    assertThat(manager.post(TEAMS, Map.of("name", "north")).getStatusCode().value()).isEqualTo(422);

    json(manager.put(TEAMS + "/" + northId + "/members/" + a, Map.of()));
    JsonNode after = json(manager.put(TEAMS + "/" + southId + "/members/" + a, Map.of()));

    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM team_members WHERE user_id = ?", Integer.class, a))
        .isEqualTo(1);
    JsonNode person = after.get("executives").get(0);
    assertThat(person.get("teamId").asLong()).isEqualTo(southId);
    // The manager distributes leads and is not a sales executive: refused as a member.
    long managerId =
        jdbc.queryForObject(
            "SELECT id FROM users WHERE email = ?",
            Long.class,
            "team.manager" + run + "@example.test");
    assertThat(
            manager
                .put(TEAMS + "/" + northId + "/members/" + managerId, Map.of())
                .getStatusCode()
                .value())
        .isEqualTo(422);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'TEAM_MEMBER_ADDED'",
                Integer.class))
        .isGreaterThanOrEqualTo(2);
  }

  @Test
  @DisplayName("renaming uses the version; a stale version is refused")
  void renameIsVersioned() throws Exception {
    JsonNode team = json(manager.post(TEAMS, Map.of("name", "East"))).get("teams").get(0);
    long id = team.get("id").asLong();
    long version = team.get("version").asLong();
    json(manager.patch(TEAMS + "/" + id, Map.of("name", "East London", "version", version)));
    assertThat(
            manager
                .patch(TEAMS + "/" + id, Map.of("active", false, "version", version))
                .getStatusCode()
                .value())
        .isEqualTo(412);
    assertThat(jdbc.queryForObject("SELECT name FROM teams WHERE id = ?", String.class, id))
        .isEqualTo("East London");
  }

  @Test
  @DisplayName("leave is a day or a range; overlaps are refused; cancelling keeps the row")
  void leaveRules() throws Exception {
    long a = executive("leave");
    String day = today();
    String later = LocalDate.parse(day).plusDays(7).toString();
    json(manager.post(LEAVE, Map.of("userId", a, "startDate", day, "endDate", day)));
    assertThat(
            manager
                .post(LEAVE, Map.of("userId", a, "startDate", day, "endDate", later))
                .getStatusCode()
                .value())
        .isEqualTo(422);
    assertThat(
            manager
                .post(LEAVE, Map.of("userId", a, "startDate", later, "endDate", day))
                .getStatusCode()
                .value())
        .isEqualTo(422);
    JsonNode list = json(manager.getRaw(LEAVE));
    assertThat(list.get("leave")).hasSize(1);
    assertThat(list.get("leave").get(0).get("current").asBoolean()).isTrue();
    long id = list.get("leave").get(0).get("id").asLong();

    json(manager.delete(LEAVE + "/" + id));

    assertThat(json(manager.getRaw(LEAVE)).get("leave")).isEmpty();
    assertThat(
            jdbc.queryForObject(
                "SELECT cancelled_at IS NOT NULL FROM staff_leave WHERE id = ?", Boolean.class, id))
        .isTrue();
  }

  @Test
  @DisplayName("anyone books and cancels their own leave, never someone else's")
  void ownLeave() throws Exception {
    HttpSession sales = as("team.self" + run + "@example.test", "SALES_EXECUTIVE");
    HttpSession other = as("team.other" + run + "@example.test", "SALES_EXECUTIVE");
    String day = today();
    String end = LocalDate.parse(day).plusDays(2).toString();
    JsonNode mine = json(sales.post(LEAVE + "/mine", Map.of("startDate", day, "endDate", end)));
    assertThat(mine).hasSize(1);
    long id = mine.get(0).get("id").asLong();

    assertThat(json(other.getRaw(LEAVE + "/mine"))).isEmpty();
    assertThat(other.delete(LEAVE + "/mine/" + id).getStatusCode().value()).isEqualTo(404);
    assertThat(json(sales.delete(LEAVE + "/mine/" + id))).isEmpty();
  }

  @Test
  @DisplayName("automatic assignment skips a sales executive on leave today")
  void leaveStopsAutomaticAssignment() throws Exception {
    long away = executive("away");
    long here = executive("here");
    json(manager.post(LEAVE, Map.of("userId", away, "startDate", today(), "endDate", today())));

    for (int i = 0; i < 3; i++) {
      JsonNode lead =
          mapper.readTree(
              manager
                  .post(
                      "/api/v1/crm/leads",
                      Map.of(
                          "firstName",
                          "Leave",
                          "lastName",
                          "L" + i + System.nanoTime(),
                          "sourceCode",
                          "WEBSITE"))
                  .getBody());
      Map<String, Object> none = new HashMap<>();
      none.put("userId", null);
      manager.post("/api/v1/crm/leads/" + lead.get("publicId").asText() + "/assign", none);
    }
    long version = json(manager.getRaw("/api/v1/crm/assignment")).get("version").asLong();
    JsonNode status =
        json(
            manager.put(
                "/api/v1/crm/assignment",
                Map.of("mode", "AUTO", "maxOpenLeads", 15, "version", version)));

    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM leads WHERE assigned_user_id = ?", Integer.class, here))
        .isEqualTo(3);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM leads WHERE assigned_user_id = ?", Integer.class, away))
        .isZero();
    boolean flagged = false;
    for (JsonNode s : status.get("staff")) {
      if (s.get("userId").asLong() == away) {
        flagged = s.get("onLeave").asBoolean();
      }
    }
    assertThat(flagged).isTrue();
  }
}
