package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** EP-LBC-023: the inbox, one row per lead with its latest message (client 17 Dec). */
@Tag("integration")
class InboxTest extends IntegrationTestBase {

  private static final String CRM = "/api/v1/crm";
  private static final String LEADS = CRM + "/leads";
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
    exec = as("ib.exec" + run + "@example.test", "SALES_EXECUTIVE");
    manager = as("ib.mgr" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private String lead(HttpSession who, String phone, String name) throws Exception {
    return mapper
        .readTree(
            who.post(LEADS, Map.of("phone", phone, "sourceCode", "WEBSITE", "firstName", name))
                .getBody())
        .get("publicId")
        .asText();
  }

  private void say(HttpSession who, String lead, String channel, String body) {
    var r = who.post(LEADS + "/" + lead + "/messages", Map.of("channel", channel, "body", body));
    assertThat(r.getStatusCode().value()).isEqualTo(201);
  }

  private List<String> leadIds(JsonNode inbox) {
    List<String> ids = new ArrayList<>();
    inbox.forEach(i -> ids.add(i.get("leadPublicId").asText()));
    return ids;
  }

  @Test
  @DisplayName("one row per lead, latest message first, with its count and a recorded WhatsApp")
  void latestMessagePerLead() throws Exception {
    String a = lead(manager, "07700 900701", "Alex");
    String b = lead(manager, "07700 900702", "Blair");
    say(manager, a, "NOTE", "First note");
    say(manager, b, "NOTE", "Note on Blair");
    say(manager, a, "WHATSAPP", "Your car is ready to view");

    JsonNode inbox = mapper.readTree(manager.getRaw(CRM + "/inbox").getBody());
    assertThat(leadIds(inbox)).containsExactly(a, b);
    JsonNode top = inbox.get(0);
    assertThat(top.get("channel").asText()).isEqualTo("WHATSAPP");
    // Recorded, never "sent": no provider is connected (OD-INT-7).
    assertThat(top.get("sendStatus").asText()).isEqualTo("LOGGED");
    assertThat(top.get("snippet").asText()).isEqualTo("Your car is ready to view");
    assertThat(top.get("messageCount").asLong()).isEqualTo(2);
    assertThat(top.get("leadName").asText()).startsWith("Alex");

    JsonNode notes = mapper.readTree(manager.getRaw(CRM + "/inbox?channel=note").getBody());
    assertThat(leadIds(notes)).containsExactly(b, a);
    assertThat(manager.getRaw(CRM + "/inbox?channel=FAX").getStatusCode().value()).isEqualTo(422);
  }

  private List<String> found(HttpSession who, String words) throws Exception {
    return leadIds(mapper.readTree(rest(who, "/inbox?q=" + words)));
  }

  private String rest(HttpSession who, String path) {
    var answer = who.getRaw(CRM + path);
    assertThat(answer.getStatusCode().value()).as(path).isEqualTo(200);
    return answer.getBody();
  }

  @Test
  @DisplayName("a search looks in every message, and at the name, numbers, email and registration")
  void search() throws Exception {
    String a = lead(exec, "07700 900711", "Alex");
    String b = lead(manager, "07700 900712", "Blair");
    say(exec, a, "NOTE", "Asked about the tow bar, 100% cash");
    say(exec, a, "NOTE", "Second note");
    say(manager, b, "NOTE", "Note on Blair");
    say(manager, b, "SMS", "A long text. ".repeat(20) + "Has a tow bar too");
    jdbc.update("UPDATE customers SET email = 'blair@example.test' WHERE first_name = 'Blair'");
    jdbc.update("UPDATE leads SET vehicle_vrm = 'AB12CDE' WHERE public_id = ?::uuid", a);

    // Not in the latest message of the first lead, which the list without a search would show.
    JsonNode both = mapper.readTree(rest(manager, "/inbox?q=TOW bar"));
    assertThat(leadIds(both)).containsExactly(b, a);
    assertThat(both.get(1).get("snippet").asText()).startsWith("Asked about the tow bar");
    assertThat(both.get(0).get("snippet").asText()).startsWith("…").endsWith("Has a tow bar too");
    assertThat(both.get(1).get("messageCount").asLong()).isEqualTo(2);

    assertThat(found(manager, "alex")).containsExactly(a);
    assertThat(found(manager, "+44 7700 900 712")).containsExactly(b);
    assertThat(found(manager, "blair@ex")).containsExactly(b);
    assertThat(found(manager, "ab12 c")).containsExactly(a);
    assertThat(found(manager, "100%")).containsExactly(a);
    assertThat(found(manager, "0% cash or more words than a registration has")).isEmpty();
    assertThat(leadIds(mapper.readTree(rest(manager, "/inbox?channel=SMS&q=tow bar"))))
        .containsExactly(b);
    // Only the caller's own leads, whatever is typed.
    assertThat(found(exec, "tow bar")).containsExactly(a);
    assertThat(found(exec, "Blair")).isEmpty();
    // One letter is not a search yet.
    assertThat(found(manager, "z")).hasSize(2);
    assertThat(manager.getRaw(CRM + "/inbox?q=" + "x".repeat(101)).getStatusCode().value())
        .isEqualTo(422);
  }

  @Test
  @DisplayName("a salesperson sees only their own leads; another dealership sees nothing")
  void scopeAndIsolation() throws Exception {
    String mine = lead(exec, "07700 900703", "Mine");
    String theirs = lead(manager, "07700 900704", "Theirs");
    say(exec, mine, "NOTE", "Mine");
    say(manager, theirs, "NOTE", "Theirs");

    assertThat(leadIds(mapper.readTree(exec.getRaw(CRM + "/inbox").getBody())))
        .containsExactly(mine);
    assertThat(leadIds(mapper.readTree(manager.getRaw(CRM + "/inbox").getBody())))
        .contains(mine, theirs);

    var other = dealerships.create();
    users.createActiveIn(other.id(), "ib.far" + run + "@example.test", "SALES_MANAGER");
    HttpSession far = new HttpSession(rest, mapper);
    far.login("ib.far" + run + "@example.test", TestUserFactory.PASSWORD);
    assertThat(mapper.readTree(far.getRaw(CRM + "/inbox").getBody())).isEmpty();

    HttpSession finance = as("ib.fin" + run + "@example.test", "FINANCE_OFFICER");
    assertThat(finance.getRaw(CRM + "/inbox").getStatusCode().value()).isEqualTo(403);
  }
}
