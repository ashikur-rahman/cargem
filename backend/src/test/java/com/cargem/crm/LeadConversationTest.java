package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.StageMoves;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * After the phase 5 test (2026-12-15): the lead conversation (EP-LBC-009/010), won leads on the
 * board and hiding them (EP-LBC-008), and setting one's own email (EP-AUTH-015).
 */
@Tag("integration")
class LeadConversationTest extends IntegrationTestBase {

  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession manager;
  private HttpSession exec;
  private String execLogin;
  private long execId;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    run = RUN.incrementAndGet();
    manager = as("conv.manager" + run + "@example.test", "SALES_MANAGER");
    execLogin = "conv.exec" + run + "@example.test";
    execId = users.createActive(execLogin, "SALES_EXECUTIVE").getId();
    exec = asAnonymous();
    exec.login(execLogin, TestUserFactory.PASSWORD);
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private String leadFor(long userId, String email, String phone) throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("firstName", "Casey");
    body.put("lastName", "Conv" + run);
    body.put("sourceCode", "WEBSITE");
    if (email != null) body.put("email", email);
    if (phone != null) body.put("phone", phone);
    String lead =
        mapper.readTree(manager.post("/api/v1/crm/leads", body).getBody()).get("publicId").asText();
    manager.post("/api/v1/crm/leads/" + lead + "/assign", Map.of("userId", userId));
    return lead;
  }

  private JsonNode messages(HttpSession session, String lead) throws Exception {
    return mapper.readTree(session.getRaw("/api/v1/crm/leads/" + lead + "/messages").getBody());
  }

  @Test
  @DisplayName("a salesperson's comment is kept on the lead with their name")
  void commentIsKept() throws Exception {
    String lead = leadFor(execId, null, "07700 900401");
    var added =
        exec.post(
            "/api/v1/crm/leads/" + lead + "/messages",
            Map.of("channel", "NOTE", "body", "Called, will visit Saturday"));
    assertThat(added.getStatusCode().value()).isEqualTo(201);

    JsonNode list = messages(exec, lead);
    JsonNode last = list.get(list.size() - 1);
    assertThat(last.get("channel").asText()).isEqualTo("NOTE");
    assertThat(last.get("body").asText()).isEqualTo("Called, will visit Saturday");
    assertThat(last.get("sendStatus").asText()).isEqualTo("LOGGED");
    assertThat(last.get("actorName").asText()).isEqualTo("Test User");
  }

  @Test
  @DisplayName("email needs the sender's own address, then is queued and its outcome recorded")
  void emailNeedsSenderAddress() throws Exception {
    String lead = leadFor(execId, "casey" + run + "@example.com", null);
    Map<String, Object> mail =
        Map.of("channel", "EMAIL", "subject", "Your enquiry", "body", "Hello Casey");
    jdbc.update("UPDATE users SET email = NULL WHERE id = ?", execId);

    var refused = exec.post("/api/v1/crm/leads/" + lead + "/messages", mail);
    assertThat(refused.getStatusCode().value()).isEqualTo(422);
    assertThat(refused.getBody()).contains("My profile");

    var changed =
        exec.post(
            "/api/v1/auth/me/email",
            Map.of(
                "email",
                "conv.sender" + run + "@example.test",
                "currentPassword",
                TestUserFactory.PASSWORD));
    assertThat(changed.getStatusCode().value()).isEqualTo(200);
    assertThat(mapper.readTree(changed.getBody()).get("user").get("email").asText())
        .isEqualTo("conv.sender" + run + "@example.test");

    var sent = exec.post("/api/v1/crm/leads/" + lead + "/messages", mail);
    assertThat(sent.getStatusCode().value()).isEqualTo(201);
    assertThat(mapper.readTree(sent.getBody()).get("sendStatus").asText()).isEqualTo("QUEUED");

    // The test context has no mail transport, so the after-commit sender records the failure.
    JsonNode last = messages(exec, lead).get(0);
    assertThat(last.get("channel").asText()).isEqualTo("EMAIL");
    assertThat(last.get("sendStatus").asText()).isEqualTo("FAILED");
    assertThat(last.get("failureReason").asText()).isEqualTo("Email is not set up on this server");
  }

  @Test
  @DisplayName(
      "email and SMS are refused without the customer's address or phone, or when do-not-contact")
  void sendRules() throws Exception {
    String noContact = leadFor(execId, null, null);
    jdbc.update(
        "UPDATE users SET email = ? WHERE id = ?", "conv.s" + run + "@example.test", execId);
    assertThat(
            exec.post(
                    "/api/v1/crm/leads/" + noContact + "/messages",
                    Map.of("channel", "EMAIL", "subject", "s", "body", "b"))
                .getStatusCode()
                .value())
        .isEqualTo(422);
    assertThat(
            exec.post(
                    "/api/v1/crm/leads/" + noContact + "/messages",
                    Map.of("channel", "SMS", "body", "b"))
                .getStatusCode()
                .value())
        .isEqualTo(422);

    String withPhone = leadFor(execId, null, "07700 900402");
    var sms =
        exec.post(
            "/api/v1/crm/leads/" + withPhone + "/messages",
            Map.of("channel", "WHATSAPP", "body", "Hi"));
    assertThat(sms.getStatusCode().value()).isEqualTo(201);
    assertThat(mapper.readTree(sms.getBody()).get("sendStatus").asText()).isEqualTo("LOGGED");

    jdbc.update("UPDATE leads SET do_not_contact = true WHERE public_id = ?::uuid", withPhone);
    assertThat(
            exec.post(
                    "/api/v1/crm/leads/" + withPhone + "/messages",
                    Map.of("channel", "SMS", "body", "b"))
                .getStatusCode()
                .value())
        .isEqualTo(422);
  }

  @Test
  @DisplayName("another salesperson's lead conversation is not found, and finance is refused")
  void conversationIsScoped() throws Exception {
    String lead = leadFor(execId, null, "07700 900403");
    HttpSession other = as("conv.other" + run + "@example.test", "SALES_EXECUTIVE");
    assertThat(other.getRaw("/api/v1/crm/leads/" + lead + "/messages").getStatusCode().value())
        .isEqualTo(404);
    assertThat(
            other
                .post(
                    "/api/v1/crm/leads/" + lead + "/messages",
                    Map.of("channel", "NOTE", "body", "x"))
                .getStatusCode()
                .value())
        .isEqualTo(404);
    HttpSession finance = as("conv.fin" + run + "@example.test", "FINANCE_OFFICER");
    assertThat(finance.getRaw("/api/v1/crm/leads/" + lead + "/messages").getStatusCode().value())
        .isEqualTo(403);
  }

  @Test
  @DisplayName("a won lead stays on the board until a manager hides it; a salesperson cannot hide")
  void wonLeadStaysUntilHidden() throws Exception {
    String lead = leadFor(execId, null, "07700 900404");
    manager.post("/api/v1/crm/leads/" + lead + "/stage", StageMoves.into("WON"));

    JsonNode won = column(manager, "/api/v1/crm/board", "WON");
    assertThat(won.get("leads").get(0).get("publicId").asText()).isEqualTo(lead);
    assertThat(won.get("leads").get(0).get("open").asBoolean()).isFalse();

    assertThat(
            exec.post("/api/v1/crm/leads/" + lead + "/board-visibility", Map.of("hidden", true))
                .getStatusCode()
                .value())
        .isEqualTo(403);
    var hidden =
        manager.post("/api/v1/crm/leads/" + lead + "/board-visibility", Map.of("hidden", true));
    assertThat(hidden.getStatusCode().value()).isEqualTo(200);
    assertThat(mapper.readTree(hidden.getBody()).get("boardHidden").asBoolean()).isTrue();

    assertThat(column(manager, "/api/v1/crm/board", "WON").get("leads")).isEmpty();
    assertThat(column(manager, "/api/v1/crm/board?includeHidden=true", "WON").get("leads"))
        .hasSize(1);
    // A salesperson asking for hidden leads gets none: the flag needs crm.configure.
    assertThat(column(exec, "/api/v1/crm/board?includeHidden=true", "WON").get("leads")).isEmpty();
  }

  @Test
  @DisplayName("within a stage the newest lead comes first")
  void newestFirst() throws Exception {
    String older = leadFor(execId, null, "07700 900405");
    jdbc.update(
        "UPDATE leads SET created_at = now() - interval '2 days' WHERE public_id = ?::uuid", older);
    String newer = leadFor(execId, null, "07700 900406");
    JsonNode cards = column(manager, "/api/v1/crm/board", "NEW_LEAD").get("leads");
    assertThat(cards.get(0).get("publicId").asText()).isEqualTo(newer);
    assertThat(cards.get(1).get("publicId").asText()).isEqualTo(older);
  }

  @Test
  @DisplayName("changing one's own email needs the current password and a free address")
  void ownEmailRules() throws Exception {
    var wrong =
        exec.post(
            "/api/v1/auth/me/email",
            Map.of("email", "x" + run + "@example.test", "currentPassword", "not-it"));
    assertThat(wrong.getStatusCode().value()).isEqualTo(403);
    var taken =
        exec.post(
            "/api/v1/auth/me/email",
            Map.of(
                "email",
                "conv.manager" + run + "@example.test",
                "currentPassword",
                TestUserFactory.PASSWORD));
    assertThat(taken.getStatusCode().value()).isEqualTo(409);
    var removed =
        exec.post(
            "/api/v1/auth/me/email",
            Map.of("email", "", "currentPassword", TestUserFactory.PASSWORD));
    assertThat(removed.getStatusCode().value()).isEqualTo(200);
    assertThat(mapper.readTree(removed.getBody()).get("user").has("email")).isFalse();
    assertThat(asAnonymous().post("/api/v1/auth/me/email", Map.of()).getStatusCode().value())
        .isIn(401, 403);
  }

  @Test
  @DisplayName("another dealership cannot read, write to or hide this dealership's lead")
  void otherDealershipIsRefused() throws Exception {
    String lead = leadFor(execId, null, "07700 900407");
    long other = dealerships.create().id();
    users.createActiveIn(other, "conv.far" + run + "@example.test", "SYSTEM_ADMIN");
    HttpSession far = asAnonymous();
    far.login("conv.far" + run + "@example.test", TestUserFactory.PASSWORD);
    String base = "/api/v1/crm/leads/" + lead;
    assertThat(far.getRaw(base + "/messages").getStatusCode().value()).isEqualTo(404);
    assertThat(
            far.post(base + "/messages", Map.of("channel", "NOTE", "body", "x"))
                .getStatusCode()
                .value())
        .isEqualTo(404);
    assertThat(far.post(base + "/board-visibility", Map.of("hidden", true)).getStatusCode().value())
        .isEqualTo(404);
  }

  @Test
  @DisplayName("a session that must change its password cannot change its email")
  void restrictedSessionCannotChangeEmail() {
    String login = "conv.restricted" + run + "@example.test";
    long id = users.createActive(login, "SALES_EXECUTIVE").getId();
    jdbc.update("UPDATE users SET must_change_password = true WHERE id = ?", id);
    HttpSession restricted = asAnonymous();
    restricted.login(login, TestUserFactory.PASSWORD);
    assertThat(
            restricted
                .post(
                    "/api/v1/auth/me/email",
                    Map.of(
                        "email",
                        "r" + run + "@example.test",
                        "currentPassword",
                        TestUserFactory.PASSWORD))
                .getStatusCode()
                .value())
        .isEqualTo(403);
  }

  private JsonNode column(HttpSession session, String path, String code) throws Exception {
    for (JsonNode c : mapper.readTree(session.getRaw(path).getBody()).get("columns")) {
      if (c.get("code").asText().equals(code)) return c;
    }
    throw new AssertionError("no column " + code);
  }
}
