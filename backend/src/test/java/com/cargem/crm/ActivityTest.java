package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Follow-ups and My day (ADR-106, EP-ACT-001…005, EP-LBC-016). */
@Tag("integration")
class ActivityTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String ACTIVITIES = "/api/v1/crm/activities";
  private static final String MY_DAY = "/api/v1/crm/my-day";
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
    execEmail = "act.exec" + run + "@example.test";
    exec = as(execEmail, "SALES_EXECUTIVE");
    manager = as("act.mgr" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private String lead(HttpSession who, String phone) throws Exception {
    JsonNode lead =
        mapper.readTree(
            who.post(LEADS, Map.of("phone", phone, "sourceCode", "WEBSITE", "firstName", "Sam"))
                .getBody());
    return lead.get("publicId").asText();
  }

  private long userId(String email) {
    return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
  }

  private Map<String, Object> call(String leadId, Instant due) {
    Map<String, Object> body = new HashMap<>();
    body.put("leadPublicId", leadId);
    body.put("typeCode", "CALL");
    body.put("subject", "Call back about finance");
    body.put("dueAt", due.toString());
    return body;
  }

  @Test
  @DisplayName("a salesperson schedules a call on their lead; the reminder defaults from the type")
  void scheduleOwn() throws Exception {
    String leadId = lead(exec, "07700 900501");
    Instant due =
        Instant.now().plus(Duration.ofHours(2)).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);

    var created = exec.post(ACTIVITIES, call(leadId, due));
    assertThat(created.getStatusCode().value()).isEqualTo(201);
    JsonNode a = mapper.readTree(created.getBody());
    assertThat(a.get("typeCode").asText()).isEqualTo("CALL");
    assertThat(a.get("reminderMinutes").asInt()).isEqualTo(10);
    assertThat(Instant.parse(a.get("remindAt").asText()))
        .isEqualTo(due.minus(Duration.ofMinutes(10)));
    assertThat(a.get("overdue").asBoolean()).isFalse();
    assertThat(a.get("responsibleUserId").asLong()).isEqualTo(userId(execEmail));
    assertThat(a.get("leadName").asText()).isEqualTo("Sam");

    JsonNode onLead =
        mapper.readTree(exec.getRaw(ACTIVITIES + "?leadPublicId=" + leadId).getBody());
    assertThat(onLead).hasSize(1);
    // The audit row has the type and ids, never the subject.
    String changes =
        jdbc.queryForObject(
            "SELECT changes::text FROM audit_logs WHERE action = 'ACTIVITY_SCHEDULED'"
                + " ORDER BY id DESC LIMIT 1",
            String.class);
    assertThat(changes).contains("CALL").doesNotContain("finance");
  }

  @Test
  @DisplayName("a salesperson cannot use another's lead, give follow-ups to others, or see theirs")
  void salespersonScope() throws Exception {
    HttpSession other = as("act.other" + run + "@example.test", "SALES_EXECUTIVE");
    String theirLead = lead(other, "07700 900601");
    String myLead = lead(exec, "07700 900602");
    Instant due = Instant.now().plus(Duration.ofHours(1));

    assertThat(exec.post(ACTIVITIES, call(theirLead, due)).getStatusCode().value()).isEqualTo(404);
    Map<String, Object> forOther = call(myLead, due);
    forOther.put("responsibleUserId", userId("act.other" + run + "@example.test"));
    assertThat(exec.post(ACTIVITIES, forOther).getStatusCode().value()).isEqualTo(422);

    long theirs =
        mapper.readTree(other.post(ACTIVITIES, call(theirLead, due)).getBody()).get("id").asLong();
    assertThat(mapper.readTree(exec.getRaw(ACTIVITIES).getBody())).isEmpty();
    assertThat(exec.post(ACTIVITIES + "/" + theirs + "/complete", Map.of()).getStatusCode().value())
        .isEqualTo(404);
    assertThat(
            exec.getRaw(MY_DAY + "?userId=" + userId("act.other" + run + "@example.test"))
                .getStatusCode()
                .value())
        .isEqualTo(404);
  }

  @Test
  @DisplayName("a manager sees everything and may make a salesperson responsible")
  void managerScope() throws Exception {
    String execLead = lead(exec, "07700 900701");
    Map<String, Object> body = call(execLead, Instant.now().plus(Duration.ofHours(3)));
    body.put("responsibleUserId", userId(execEmail));
    body.put("reminderMinutes", 30);
    var created = manager.post(ACTIVITIES, body);
    assertThat(created.getStatusCode().value()).isEqualTo(201);
    assertThat(mapper.readTree(created.getBody()).get("reminderMinutes").asInt()).isEqualTo(30);

    assertThat(mapper.readTree(manager.getRaw(ACTIVITIES).getBody())).hasSize(1);
    assertThat(mapper.readTree(exec.getRaw(ACTIVITIES).getBody())).hasSize(1);
    JsonNode options = mapper.readTree(manager.getRaw(ACTIVITIES + "/options").getBody());
    assertThat(options.get("types")).hasSizeGreaterThanOrEqualTo(4);
    assertThat(options.get("responsible").toString()).contains(String.valueOf(userId(execEmail)));
    assertThat(mapper.readTree(exec.getRaw(ACTIVITIES + "/options").getBody()).get("responsible"))
        .isEmpty();
  }

  @Test
  @DisplayName("a follow-up is edited, completed or cancelled with a reason, never twice")
  void lifecycle() throws Exception {
    String leadId = lead(exec, "07700 900801");
    JsonNode a =
        mapper.readTree(
            exec.post(ACTIVITIES, call(leadId, Instant.now().plus(Duration.ofHours(1)))).getBody());
    long id = a.get("id").asLong();

    Map<String, Object> edit = new HashMap<>();
    edit.put("subject", "Call about part-exchange");
    edit.put("dueAt", Instant.now().plus(Duration.ofHours(5)).toString());
    edit.put("reminderMinutes", 15);
    edit.put("version", a.get("version").asLong());
    assertThat(exec.patch(ACTIVITIES + "/" + id, edit).getStatusCode().value()).isEqualTo(200);
    assertThat(exec.patch(ACTIVITIES + "/" + id, edit).getStatusCode().value()).isEqualTo(412);

    assertThat(
            exec.post(ACTIVITIES + "/" + id + "/cancel", Map.of("reason", " "))
                .getStatusCode()
                .value())
        .isEqualTo(422);
    var done =
        exec.post(ACTIVITIES + "/" + id + "/complete", Map.of("outcome", "Booked a viewing"));
    assertThat(done.getStatusCode().value()).isEqualTo(200);
    assertThat(mapper.readTree(done.getBody()).get("status").asText()).isEqualTo("COMPLETED");
    assertThat(
            exec.post(ACTIVITIES + "/" + id + "/cancel", Map.of("reason", "x"))
                .getStatusCode()
                .value())
        .isEqualTo(422);

    long second =
        mapper
            .readTree(
                exec.post(ACTIVITIES, call(leadId, Instant.now().plus(Duration.ofHours(1))))
                    .getBody())
            .get("id")
            .asLong();
    var cancelled =
        exec.post(
            ACTIVITIES + "/" + second + "/cancel", Map.of("reason", "Customer bought elsewhere"));
    assertThat(mapper.readTree(cancelled.getBody()).get("cancelReason").asText())
        .isEqualTo("Customer bought elsewhere");
    // Nothing is deleted (ACT-R-7).
    assertThat(jdbc.queryForObject("SELECT count(*) FROM crm_activities", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @DisplayName("My day counts open leads, today's assignments, overdue and due-today follow-ups")
  void myDay() throws Exception {
    String first = lead(exec, "07700 900901");
    lead(exec, "07700 900902");
    exec.post(ACTIVITIES, call(first, Instant.now().minus(Duration.ofMinutes(30))));
    exec.post(ACTIVITIES, call(first, Instant.now().plus(Duration.ofDays(3))));
    // Due today only if there is time left today in London; otherwise it counts as upcoming.
    Instant soon = Instant.now().plus(Duration.ofMinutes(1));
    exec.post(ACTIVITIES, call(first, soon));

    JsonNode day = mapper.readTree(exec.getRaw(MY_DAY).getBody());
    assertThat(day.get("openLeads").asLong()).isEqualTo(2);
    assertThat(day.get("overdue").asLong()).isEqualTo(1);
    long newToday =
        jdbc.queryForObject(
            "SELECT count(*) FROM lead_assignments WHERE to_user_id = ?",
            Long.class,
            userId(execEmail));
    assertThat(day.get("newToday").asLong()).isEqualTo(newToday);
    long stageTotal = 0;
    for (JsonNode s : day.get("byStage")) {
      stageTotal += s.get("count").asLong();
    }
    assertThat(stageTotal).isEqualTo(2);
    assertThat(day.get("overdueAndToday").size() + day.get("upcoming").size()).isEqualTo(3);
    assertThat(day.get("overdueAndToday").get(0).get("overdue").asBoolean()).isTrue();

    // The manager sees the salesperson's day with the same numbers.
    JsonNode same =
        mapper.readTree(manager.getRaw(MY_DAY + "?userId=" + userId(execEmail)).getBody());
    assertThat(same.get("openLeads").asLong()).isEqualTo(2);
    assertThat(same.get("overdue").asLong()).isEqualTo(1);
  }

  @Test
  @DisplayName("without lead access there are no follow-ups and no My day")
  void permissions() {
    // Reception now works the diary (ADR-137); a role with neither capability is refused.
    HttpSession reception = as("act.rec" + run + "@example.test", "EMPLOYEE");
    assertThat(reception.getRaw(ACTIVITIES).getStatusCode().value()).isEqualTo(403);
    assertThat(
            reception
                .post(ACTIVITIES, call(java.util.UUID.randomUUID().toString(), Instant.now()))
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(reception.getRaw(MY_DAY).getStatusCode().value()).isEqualTo(403);
    assertThat(asAnonymous().getRaw(MY_DAY).getStatusCode().value()).isIn(401, 403);
  }

  @Test
  @DisplayName("another dealership cannot see or change a follow-up")
  void dealershipIsolation() throws Exception {
    String leadId = lead(manager, "07700 901001");
    long id =
        mapper
            .readTree(
                manager
                    .post(ACTIVITIES, call(leadId, Instant.now().plus(Duration.ofHours(1))))
                    .getBody())
            .get("id")
            .asLong();
    var other = dealerships.create();
    users.createActiveIn(other.id(), "act.theirs" + run + "@example.test", "SALES_MANAGER");
    HttpSession theirs = new HttpSession(rest, mapper);
    theirs.login("act.theirs" + run + "@example.test", TestUserFactory.PASSWORD);

    assertThat(mapper.readTree(theirs.getRaw(ACTIVITIES).getBody())).isEmpty();
    assertThat(theirs.post(ACTIVITIES + "/" + id + "/complete", Map.of()).getStatusCode().value())
        .isEqualTo(404);
    assertThat(theirs.post(ACTIVITIES, call(leadId, Instant.now())).getStatusCode().value())
        .isEqualTo(404);
    assertThat(
            theirs
                .getRaw(MY_DAY + "?userId=" + userId("act.mgr" + run + "@example.test"))
                .getStatusCode()
                .value())
        .isEqualTo(404);
  }
}
