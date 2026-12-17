package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.fasterxml.jackson.databind.JsonNode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Sales performance and analytics (ADR-108, EP-CRPT-001…005, TST-CRM-051). */
@Tag("integration")
class SalesReportTest extends IntegrationTestBase {

  private static final String R = "/api/v1/crm/reports";
  private static final ZoneId LONDON = ZoneId.of("Europe/London");
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private long cargem;
  private String suffix;
  private HttpSession manager;
  private long anna;
  private long ben;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    cargem = jdbc.queryForObject("SELECT id FROM dealerships WHERE code = 'CARGEM'", Long.class);
    suffix = String.valueOf(RUN.incrementAndGet());
    manager = as("rpt.mgr" + suffix + "@example.test", "SALES_MANAGER");
    as("rpt.anna" + suffix + "@example.test", "SALES_EXECUTIVE");
    as("rpt.ben" + suffix + "@example.test", "SALES_EXECUTIVE");
    anna = userId("rpt.anna" + suffix + "@example.test");
    ben = userId("rpt.ben" + suffix + "@example.test");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  // ------------------------------------------------------------------ helpers

  private long userId(String email) {
    return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
  }

  private long lead(long dealership, Long assignee, String stage, Instant created) {
    return jdbc.queryForObject(
        "INSERT INTO leads (source_id, stage_id, assigned_user_id, created_at, entered_stage_at,"
            + " dealership_id, site_id, intake_first_name, customer_match)"
            + " VALUES ((SELECT id FROM lead_sources WHERE dealership_id = ? AND code = 'WEBSITE'),"
            + " (SELECT id FROM pipeline_stages WHERE dealership_id = ? AND board = 'LEAD'"
            + "  AND code = ?), ?, ?, ?, ?,"
            + " (SELECT id FROM sites WHERE dealership_id = ? ORDER BY id LIMIT 1), 'Pat', 'NONE')"
            + " RETURNING id",
        Long.class,
        dealership,
        dealership,
        stage,
        assignee,
        Timestamp.from(created),
        Timestamp.from(created),
        dealership,
        dealership);
  }

  private long lead(Long assignee, String stage) {
    return lead(cargem, assignee, stage, Instant.now().minus(Duration.ofDays(3)));
  }

  private void assign(long lead, long to, Instant at) {
    jdbc.update(
        "INSERT INTO lead_assignments (lead_id, to_user_id, assignment_type, assigned_at,"
            + " dealership_id) VALUES (?, ?, 'MANUAL', ?, ?)",
        lead,
        to,
        Timestamp.from(at),
        cargem);
    jdbc.update("UPDATE leads SET assigned_user_id = ? WHERE id = ?", to, lead);
  }

  private void won(long lead, Instant at) {
    jdbc.update(
        "UPDATE leads SET won_at = ?, stage_id = (SELECT id FROM pipeline_stages"
            + " WHERE dealership_id = ? AND board = 'LEAD' AND code = 'WON') WHERE id = ?",
        Timestamp.from(at),
        cargem,
        lead);
  }

  private void lost(long lead, Instant at) {
    jdbc.update(
        "UPDATE leads SET lost_at = ?, lost_reason_id = (SELECT id FROM lost_reasons"
            + " WHERE dealership_id = ? ORDER BY id LIMIT 1) WHERE id = ?",
        Timestamp.from(at),
        cargem,
        lead);
  }

  private void message(long lead, Long actor, String channel, String direction, Instant at) {
    jdbc.update(
        "INSERT INTO lead_messages (lead_id, channel, direction, body, actor_user_id, occurred_at,"
            + " dealership_id) VALUES (?, ?, ?, 'x', ?, ?, ?)",
        lead,
        channel,
        direction,
        actor,
        Timestamp.from(at),
        cargem);
  }

  private JsonNode get(String path) throws Exception {
    var response = manager.getRaw(path);
    assertThat(response.getStatusCode().value()).as(path).isEqualTo(200);
    return mapper.readTree(response.getBody());
  }

  private long drillTotal(String query) throws Exception {
    return get(R + "/leads?" + query).get("total").asLong();
  }

  private static JsonNode person(JsonNode list, long id) {
    for (JsonNode n : list) {
      if (n.get("userId").asLong() == id) {
        return n;
      }
    }
    throw new AssertionError("No row for user " + id);
  }

  private static long stage(JsonNode breakdown, String code) {
    for (JsonNode s : breakdown.get("stages")) {
      if (s.get("code").asText().equals(code)) {
        return s.get("count").asLong();
      }
    }
    throw new AssertionError("No stage " + code);
  }

  // ------------------------------------------------------------------ tests

  @Test
  @DisplayName("workload, stages and sold vs lost count real leads, and each drill-down agrees")
  void overviewMatchesRows() throws Exception {
    lead(anna, "NEW_LEAD");
    lead(anna, "QUALIFIED");
    lead(ben, "QUALIFIED");
    lead(null, "NEW_LEAD"); // unassigned
    long sandbox = lead(anna, "NEW_LEAD");
    jdbc.update("UPDATE leads SET sandbox = true WHERE id = ?", sandbox);
    long sold = lead(anna, "BOOKING_VIEWING");
    won(sold, Instant.now().minus(Duration.ofMinutes(5)));
    long gone = lead(ben, "NEW_LEAD");
    lost(gone, Instant.now().minus(Duration.ofMinutes(5)));

    JsonNode o = get(R + "/overview");
    JsonNode people = o.get("workload").get("people");
    assertThat(person(people, anna).get("count").asLong()).isEqualTo(2);
    assertThat(person(people, ben).get("count").asLong()).isEqualTo(1);
    assertThat(people.get(0).get("userId").asLong()).isEqualTo(anna); // sorted by count
    assertThat(o.get("workload").get("unassigned").asLong()).isEqualTo(1);
    // The manager holds no leads and is not a salesperson, so is not a bar.
    for (JsonNode p : people) {
      assertThat(p.get("userId").asLong()).isIn(anna, ben);
    }

    assertThat(o.get("stages").get("total").asLong()).isEqualTo(4);
    assertThat(stage(o.get("stages"), "NEW_LEAD")).isEqualTo(2);
    assertThat(stage(o.get("stages"), "QUALIFIED")).isEqualTo(2);
    assertThat(o.get("stages").get("stages").get(0).get("percent").asText()).isEqualTo("50.0");

    JsonNode out = o.get("outcomes");
    assertThat(out.get("sold").asLong()).isEqualTo(1);
    assertThat(out.get("lost").asLong()).isEqualTo(1);
    assertThat(out.get("soldPercent").asText()).isEqualTo("50.0");
    // Why leads were lost, and sold and lost by source, in the same period (client 17 Dec).
    JsonNode reasons = o.get("lostReasons");
    assertThat(reasons).hasSize(1);
    assertThat(reasons.get(0).get("count").asLong()).isEqualTo(1);
    assertThat(reasons.get(0).get("percent").asText()).isEqualTo("100.0");
    long soldBySource = 0;
    long lostBySource = 0;
    for (JsonNode src : o.get("bySource")) {
      soldBySource += src.get("sold").asLong();
      lostBySource += src.get("lost").asLong();
    }
    assertThat(soldBySource).isEqualTo(1);
    assertThat(lostBySource).isEqualTo(1);

    assertThat(drillTotal("metric=OPEN&userId=" + anna)).isEqualTo(2);
    assertThat(drillTotal("metric=UNASSIGNED")).isEqualTo(1);
    assertThat(drillTotal("metric=STAGE&stage=QUALIFIED")).isEqualTo(2);
    assertThat(drillTotal("metric=SOLD")).isEqualTo(1);
    assertThat(drillTotal("metric=LOST")).isEqualTo(1);
    assertThat(drillTotal("metric=OPEN")).isEqualTo(4);

    JsonNode pipeline = get(R + "/pipeline?pipelineUserId=" + anna);
    assertThat(pipeline.get("stages").get("total").asLong()).isEqualTo(2);
    assertThat(stage(pipeline.get("stages"), "QUALIFIED")).isEqualTo(1);
    assertThat(drillTotal("metric=STAGE&stage=QUALIFIED&userId=" + anna)).isEqualTo(1);
  }

  @Test
  @DisplayName(
      "a reassigned lead is assigned once to each but once in the total; wins go to the holder")
  void reassignmentAndAttribution() throws Exception {
    YearMonth now = YearMonth.now(LONDON);
    Instant monthStart = now.atDay(1).atStartOfDay(LONDON).toInstant();
    Instant lastMonth = now.minusMonths(1).atDay(10).atStartOfDay(LONDON).toInstant();

    long moved = lead(cargem, null, "QUALIFIED", lastMonth);
    assign(moved, anna, monthStart.plus(Duration.ofMinutes(1)));
    assign(moved, ben, monthStart.plus(Duration.ofMinutes(2)));
    won(moved, Instant.now().minus(Duration.ofSeconds(30)));

    long carried = lead(cargem, null, "NEW_LEAD", lastMonth);
    assign(carried, anna, lastMonth.plus(Duration.ofHours(1)));
    won(carried, monthStart.plus(Duration.ofMinutes(3)));

    long open = lead(cargem, null, "NEW_LEAD", lastMonth);
    assign(open, anna, lastMonth.plus(Duration.ofHours(2)));

    String query = "year=" + now.getYear() + "&month=" + now.getMonthValue();
    JsonNode m = get(R + "/monthly?" + query);
    JsonNode a = person(m.get("rows"), anna);
    JsonNode b = person(m.get("rows"), ben);
    assertThat(a.get("assigned").asLong()).isEqualTo(1);
    assertThat(b.get("assigned").asLong()).isEqualTo(1);
    assertThat(m.get("totals").get("assigned").asLong()).isEqualTo(1);
    assertThat(b.get("won").asLong()).isEqualTo(1);
    assertThat(a.get("won").asLong()).isEqualTo(1); // assigned last month, won this month
    assertThat(m.get("totals").get("won").asLong()).isEqualTo(2);
    assertThat(a.get("inProgress").asLong()).isEqualTo(1);
    assertThat(b.get("inProgress").asLong()).isZero();

    assertThat(drillTotal("metric=ASSIGNED&" + query)).isEqualTo(1);
    assertThat(drillTotal("metric=ASSIGNED&userId=" + anna + "&" + query)).isEqualTo(1);
    assertThat(drillTotal("metric=WON&userId=" + ben + "&" + query)).isEqualTo(1);
    assertThat(drillTotal("metric=WIP&userId=" + anna + "&" + query)).isEqualTo(1);

    // Last month: the carried lead was assigned to Anna and still open at its end.
    YearMonth prev = now.minusMonths(1);
    String prevQuery = "year=" + prev.getYear() + "&month=" + prev.getMonthValue();
    JsonNode p = get(R + "/monthly?" + prevQuery);
    assertThat(person(p.get("rows"), anna).get("assigned").asLong()).isEqualTo(2);
    assertThat(person(p.get("rows"), anna).get("inProgress").asLong()).isEqualTo(2);
    assertThat(person(p.get("rows"), anna).get("won").asLong()).isZero();
    assertThat(drillTotal("metric=WIP&userId=" + anna + "&" + prevQuery)).isEqualTo(2);
  }

  @Test
  @DisplayName("a month starts and ends at midnight London time")
  void londonMonthBoundary() throws Exception {
    YearMonth now = YearMonth.now(LONDON);
    Instant monthStart = now.atDay(1).atStartOfDay(LONDON).toInstant();
    long before = lead(anna, "NEW_LEAD");
    won(before, monthStart.minusSeconds(1));
    long onTheDot = lead(anna, "NEW_LEAD");
    won(onTheDot, monthStart);

    JsonNode m = get(R + "/monthly?year=" + now.getYear() + "&month=" + now.getMonthValue());
    assertThat(person(m.get("rows"), anna).get("won").asLong()).isEqualTo(1);
    YearMonth prev = now.minusMonths(1);
    JsonNode p = get(R + "/monthly?year=" + prev.getYear() + "&month=" + prev.getMonthValue());
    assertThat(person(p.get("rows"), anna).get("won").asLong()).isEqualTo(1);

    String today = java.time.LocalDate.now(LONDON).toString();
    String lastDay = prev.atEndOfMonth().toString();
    assertThat(get(R + "/overview?from=" + today + "&to=" + today).get("outcomes").get("sold"))
        .isNotNull();
    assertThat(
            get(R + "/overview?from=" + lastDay + "&to=" + lastDay)
                .get("outcomes")
                .get("sold")
                .asLong())
        .isEqualTo(1);
  }

  @Test
  @DisplayName("slowest-moving: no salesperson action in 24 hours; never contacted shows no date")
  void slowLeads() throws Exception {
    Instant now = Instant.now();
    long active = lead(anna, "QUALIFIED");
    message(active, anna, "SMS", "OUTBOUND", now.minus(Duration.ofHours(2)));
    long quiet = lead(cargem, anna, "QUALIFIED", now.minus(Duration.ofDays(2)));
    message(quiet, anna, "NOTE", "OUTBOUND", now.minus(Duration.ofHours(30)));
    message(quiet, null, "EMAIL", "INBOUND", now.minus(Duration.ofHours(1))); // not an action
    long untouched = lead(cargem, ben, "NEW_LEAD", now.minus(Duration.ofDays(5)));
    long closed = lead(cargem, ben, "NEW_LEAD", now.minus(Duration.ofDays(9)));
    lost(closed, now.minus(Duration.ofDays(1)));

    JsonNode page = get(R + "/slow-leads");
    assertThat(page.get("total").asLong()).isEqualTo(2);
    JsonNode first = page.get("data").get(0);
    JsonNode second = page.get("data").get(1);
    assertThat(first.hasNonNull("lastActionAt")).isFalse(); // never contacted, oldest first
    assertThat(first.get("assignedUserId").asLong()).isEqualTo(ben);
    assertThat(second.get("lastActionKind").asText()).isEqualTo("NOTE");
    assertThat(get(R + "/slow-leads?userId=" + anna).get("total").asLong()).isEqualTo(1);
    assertThat(untouched).isPositive();
  }

  @Test
  @DisplayName("filters narrow every figure; invalid filters and pages are refused")
  void filtersAndValidation() throws Exception {
    for (int i = 0; i < 3; i++) {
      lead(anna, "NEW_LEAD");
    }
    long team =
        jdbc.queryForObject(
            "INSERT INTO teams (code, name, is_active, dealership_id) VALUES ('T1', 'Team one',"
                + " true, ?) RETURNING id",
            Long.class,
            cargem);
    jdbc.update(
        "INSERT INTO team_members (team_id, user_id, dealership_id) VALUES (?, ?, ?)",
        team,
        ben,
        cargem);

    JsonNode o = get(R + "/overview?teamId=" + team);
    assertThat(o.get("workload").get("people")).hasSize(1);
    assertThat(o.get("stages").get("total").asLong()).isZero();
    assertThat(o.get("options").get("teams")).hasSize(1);
    assertThat(get(R + "/overview?source=AUTOTRADER").get("stages").get("total").asLong()).isZero();

    JsonNode p0 = get(R + "/leads?metric=OPEN&size=2&page=0");
    JsonNode p1 = get(R + "/leads?metric=OPEN&size=2&page=1");
    assertThat(p0.get("data")).hasSize(2);
    assertThat(p1.get("data")).hasSize(1);
    assertThat(p0.get("totalPages").asInt()).isEqualTo(2);

    long managerId = userId("rpt.mgr" + suffix + "@example.test");
    YearMonth next = YearMonth.now(LONDON).plusMonths(1);
    for (String bad :
        new String[] {
          "/overview?from=2026-05-02&to=2026-05-01",
          "/overview?from=2024-01-01&to=2026-01-01",
          "/overview?userId=" + managerId,
          "/overview?teamId=999999",
          "/overview?source=NOPE",
          "/pipeline?pipelineUserId=" + managerId,
          "/leads?metric=EVERYTHING",
          "/leads?metric=STAGE",
          "/leads?metric=WON",
          "/leads?metric=OPEN&size=500",
          "/monthly?year=" + next.getYear() + "&month=" + next.getMonthValue(),
          "/monthly?year=2026&month=13"
        }) {
      assertThat(manager.getRaw(R + bad).getStatusCode().value()).as(bad).isEqualTo(422);
    }
  }

  @Test
  @DisplayName("only those who assign leads and see reports may run them")
  void permissions() throws Exception {
    for (String role : new String[] {"SALES_EXECUTIVE", "RECEPTIONIST", "DIRECTOR"}) {
      HttpSession s = as("rpt." + role.toLowerCase() + suffix + "@example.test", role);
      for (String path : new String[] {"/overview", "/slow-leads", "/leads?metric=OPEN"}) {
        assertThat(s.getRaw(R + path).getStatusCode().value()).as(role + path).isEqualTo(403);
      }
    }
    for (String role : new String[] {"SALES_CONTROLLER", "SYSTEM_ADMIN"}) {
      HttpSession s = as("rpt." + role.toLowerCase() + suffix + "@example.test", role);
      assertThat(s.getRaw(R + "/overview").getStatusCode().value()).as(role).isEqualTo(200);
    }
    assertThat(asAnonymous().getRaw(R + "/overview").getStatusCode().value()).isEqualTo(401);
  }

  @Test
  @DisplayName("another dealership's leads and people never appear")
  void dealershipIsolation() throws Exception {
    var other = dealerships.create();
    users.createActiveIn(other.id(), "rpt.far" + suffix + "@example.test", "SALES_EXECUTIVE");
    long far = userId("rpt.far" + suffix + "@example.test");
    lead(other.id(), far, "NEW_LEAD", Instant.now().minus(Duration.ofDays(2)));
    lead(anna, "NEW_LEAD");

    JsonNode o = get(R + "/overview");
    assertThat(o.get("stages").get("total").asLong()).isEqualTo(1);
    for (JsonNode p : o.get("workload").get("people")) {
      assertThat(p.get("userId").asLong()).isNotEqualTo(far);
    }
    assertThat(get(R + "/slow-leads").get("total").asLong()).isEqualTo(1);
    assertThat(manager.getRaw(R + "/overview?userId=" + far).getStatusCode().value())
        .isEqualTo(422);
  }
}
