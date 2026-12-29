package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Nudges about leads gone quiet (ADR-150). */
@Tag("integration")
class QuietLeadTest extends IntegrationTestBase {

  private static final String CRM = "/api/v1/crm";
  private static final String QUIET = CRM + "/quiet-leads";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession exec;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    exec = as("qt.exec" + run + "@example.test", "SALES_EXECUTIVE");
    manager = as("qt.mgr" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private String lead(String phone) throws Exception {
    return mapper
        .readTree(
            exec.post(
                    CRM + "/leads",
                    Map.of("phone", phone, "sourceCode", "WEBSITE", "firstName", "Sam"))
                .getBody())
        .get("publicId")
        .asText();
  }

  /** Everything recorded on the lead so far happened this long ago. */
  private void quietFor(String lead, int hours) {
    String id = " (SELECT id FROM leads WHERE public_id::text = '" + lead + "')";
    String then = " now() - interval '" + hours + " hours'";
    jdbc.update("UPDATE leads SET created_at =" + then + " WHERE id =" + id);
    // Append-only: the lead's own age stands in for its enquiry.
    jdbc.execute("TRUNCATE TABLE lead_source_touches");
    jdbc.update("UPDATE lead_stage_history SET entered_at =" + then + " WHERE lead_id =" + id);
    jdbc.update("UPDATE lead_assignments SET assigned_at =" + then + " WHERE lead_id =" + id);
    jdbc.update("UPDATE lead_messages SET occurred_at =" + then + " WHERE lead_id =" + id);
  }

  private JsonNode mine(HttpSession who) throws Exception {
    return mapper.readTree(who.getRaw(QUIET).getBody());
  }

  private JsonNode missed(HttpSession who) throws Exception {
    return mapper.readTree(who.getRaw(QUIET + "/missed").getBody());
  }

  @Test
  @DisplayName(
      "a lead nudges its owner after 48 clock hours, again every 48, and the managers after two"
          + " missed nudges")
  void nudges() throws Exception {
    String lead = lead("07700 905001");
    quietFor(lead, 47);
    assertThat(mine(exec)).isEmpty();
    quietFor(lead, 49);
    JsonNode one = mine(exec);
    assertThat(one).hasSize(1);
    assertThat(one.get(0).get("publicId").asText()).isEqualTo(lead);
    assertThat(one.get(0).get("nudges").asInt()).isEqualTo(1);
    assertThat(one.get(0).get("hoursQuiet").asInt()).isBetween(48, 49);
    // Only the owner's own, and not yet the managers'.
    assertThat(mine(manager)).isEmpty();
    assertThat(missed(manager)).isEmpty();

    quietFor(lead, 143);
    assertThat(mine(exec).get(0).get("nudges").asInt()).isEqualTo(2);
    assertThat(missed(manager)).as("the second nudge is not missed yet").isEmpty();
    quietFor(lead, 145);
    assertThat(missed(manager)).hasSize(1);
    // Nothing is reassigned.
    assertThat(jdbc.queryForObject("SELECT count(*) FROM lead_assignments", Integer.class))
        .isEqualTo(1);
  }

  @Test
  @DisplayName("something recorded or booked ends the nudge; a closed lead never nudges")
  void whatEndsIt() throws Exception {
    String booked = lead("07700 905002");
    String moved = lead("07700 905003");
    String closed = lead("07700 905004");
    for (String l : new String[] {booked, moved, closed}) {
      quietFor(l, 60);
    }
    assertThat(mine(exec)).hasSize(3);

    long call =
        mapper
            .readTree(
                exec.post(
                        CRM + "/activities",
                        Map.of(
                            "leadPublicId",
                            booked,
                            "typeCode",
                            "CALL",
                            "dueAt",
                            Instant.now().plus(1, ChronoUnit.DAYS).toString()))
                    .getBody())
            .get("id")
            .asLong();
    // Made long ago, still ahead: not quiet. Once its time has passed, the 48 hours run from there.
    jdbc.update(
        "UPDATE crm_activities SET created_at = now() - interval '9 days' WHERE id = ?", call);
    assertThat(mine(exec)).hasSize(2);
    jdbc.update(
        "UPDATE crm_activities SET due_at = now() - interval '50 hours', ends_at = NULL"
            + " WHERE id = ?",
        call);
    assertThat(mine(exec)).hasSize(3);

    exec.post(CRM + "/leads/" + moved + "/stage", com.cargem.support.StageMoves.into("QUALIFIED"));
    assertThat(mine(exec)).hasSize(2);
    jdbc.update("UPDATE leads SET won_at = now() WHERE public_id::text = ?", closed);
    assertThat(mine(exec)).hasSize(1);
  }

  @Test
  @DisplayName("a salesperson cannot read the managers' list, and dealerships stay apart")
  void accessAndIsolation() throws Exception {
    quietFor(lead("07700 905005"), 200);
    assertThat(exec.getRaw(QUIET + "/missed").getStatusCode().value()).isEqualTo(403);
    HttpSession reception = as("qt.rec" + run + "@example.test", "RECEPTIONIST");
    assertThat(reception.getRaw(QUIET).getStatusCode().value()).isEqualTo(403);
    assertThat(asAnonymous().getRaw(QUIET).getStatusCode().value()).isIn(401, 403);

    var other = dealerships.create();
    String email = "qt.theirs" + run + "@example.test";
    users.createActiveIn(other.id(), email, "SALES_MANAGER");
    HttpSession theirs = new HttpSession(rest, mapper);
    theirs.login(email, TestUserFactory.PASSWORD);
    assertThat(missed(theirs)).isEmpty();
    assertThat(mine(theirs)).isEmpty();
    assertThat(missed(manager)).hasSize(1);
  }
}
