package com.cargem.chat;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

/**
 * Chat permissions, monitoring and dealership isolation (ADR-125, ADR-127, TST-CHAT-001, -003,
 * -006; AGENTS §6.1, §6.1a).
 */
@Tag("security")
class ChatSecurityTest extends IntegrationTestBase {

  private static final String CHAT = "/api/v1/chat";
  private static final String MONITOR = CHAT + "/monitor";
  private static final AtomicInteger RUN = new AtomicInteger();
  private static final String[] ALL_ROLES = {
    "SYSTEM_ADMIN",
    "DIRECTOR",
    "INVENTORY_MANAGER",
    "STOCK_CONTROLLER",
    "SALES_MANAGER",
    "SALES_EXECUTIVE",
    "FINANCE_OFFICER",
    "HR_MANAGER",
    "EMPLOYEE",
    "SALES_CONTROLLER",
    "RECEPTIONIST",
    "LOGISTICS",
    "WORKSHOP"
  };

  @Autowired private SecondDealership dealerships;

  private SecondDealership.Ids other;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    other = dealerships.create();
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private record Who(long id, HttpSession session) {}

  private Who person(String role) {
    return personIn(users.cargemId(), role);
  }

  private Who personIn(long dealership, String role) {
    String email = "cs." + role.toLowerCase() + RUN.incrementAndGet() + "@example.test";
    long id = users.createActiveIn(dealership, email, role).getId();
    HttpSession s = asAnonymous();
    s.login(email, TestUserFactory.PASSWORD);
    return new Who(id, s);
  }

  private JsonNode json(ResponseEntity<String> r) throws Exception {
    assertThat(r.getStatusCode().value()).as(r.getBody()).isBetween(200, 299);
    return mapper.readTree(r.getBody());
  }

  private static int status(ResponseEntity<String> r) {
    return r.getStatusCode().value();
  }

  private long privateChat(Who from, Who to) throws Exception {
    return json(from.session().post(CHAT + "/conversations/private", Map.of("userId", to.id())))
        .get("id")
        .asLong();
  }

  private long send(Who from, long conversation, String text) throws Exception {
    return json(from.session()
            .post(
                CHAT + "/conversations/" + conversation + "/messages",
                Map.of("body", text, "clientId", UUID.randomUUID().toString())))
        .get("id")
        .asLong();
  }

  private Map<String, Object> group(String name, long... members) {
    List<Long> ids = new ArrayList<>();
    for (long m : members) {
      ids.add(m);
    }
    return Map.of("name", name, "memberIds", ids);
  }

  @Test
  @DisplayName("every role opens Chat and messages a colleague privately")
  void everyRoleChats() throws Exception {
    Who colleague = person("SALES_EXECUTIVE");
    for (String role : ALL_ROLES) {
      Who w = person(role);
      assertThat(status(w.session().getRaw(CHAT + "/conversations"))).as(role).isEqualTo(200);
      assertThat(status(w.session().getRaw(CHAT + "/unread"))).as(role).isEqualTo(200);
      long c = privateChat(w, colleague);
      send(w, c, "Hello from " + role);
    }
  }

  @Test
  @DisplayName("System Admin, Sales Manager and Controller create groups; nobody else can")
  void groupCreation() throws Exception {
    Who member = person("SALES_EXECUTIVE");
    for (String role : new String[] {"SYSTEM_ADMIN", "SALES_MANAGER", "SALES_CONTROLLER"}) {
      Who w = person(role);
      assertThat(status(w.session().post(CHAT + "/groups", group(role, member.id()))))
          .as(role)
          .isEqualTo(200);
    }
    for (String role :
        new String[] {
          "SALES_EXECUTIVE", "RECEPTIONIST", "FINANCE_OFFICER", "DIRECTOR", "EMPLOYEE"
        }) {
      Who w = person(role);
      assertThat(status(w.session().post(CHAT + "/groups", group(role, member.id()))))
          .as(role)
          .isEqualTo(403);
    }
    // An invited sales executive takes part.
    long g =
        jdbc.queryForObject(
            "SELECT id FROM chat_conversations WHERE kind = 'GROUP' ORDER BY id LIMIT 1",
            Long.class);
    send(member, g, "Thanks for adding me");
    assertThat(
            json(member.session().getRaw(CHAT + "/conversations?filter=GROUP"))
                .get("conversations"))
        .hasSize(3);
  }

  @Test
  @DisplayName(
      "the grants are exactly as approved: chat for all, groups for three, monitoring for one")
  void grants() {
    String sql =
        "SELECT r.code FROM roles r JOIN role_permissions rp ON rp.role_id = r.id"
            + " JOIN permissions p ON p.id = rp.permission_id WHERE p.code = ?";
    assertThat(jdbc.queryForList(sql, String.class, "chat.use"))
        .containsExactlyInAnyOrder(ALL_ROLES);
    assertThat(jdbc.queryForList(sql, String.class, "chat.create_group"))
        .containsExactlyInAnyOrder("SYSTEM_ADMIN", "SALES_MANAGER", "SALES_CONTROLLER");
    assertThat(jdbc.queryForList(sql, String.class, "chat.monitor"))
        .containsExactly("SYSTEM_ADMIN");
  }

  @Test
  @DisplayName("System Admin monitors a private conversation read-only, and every look is audited")
  void adminMonitorsAndIsAudited() throws Exception {
    Who a = person("SALES_EXECUTIVE");
    Who b = person("SALES_CONTROLLER");
    long ab = privateChat(a, b);
    send(a, ab, "The finance deal on the Golf");
    Who admin = person("SYSTEM_ADMIN");

    JsonNode list = json(admin.session().getRaw(MONITOR + "/conversations?type=PRIVATE"));
    assertThat(list.get("total").asLong()).isEqualTo(1);
    assertThat(list.get("conversations").get(0).get("participants")).hasSize(2);
    assertThat(
            json(admin.session().getRaw(MONITOR + "/conversations?person=" + a.id()))
                .get("total")
                .asLong())
        .isEqualTo(1);
    assertThat(json(admin.session().getRaw(MONITOR + "/people")).get("people")).hasSize(2);
    assertThat(json(admin.session().getRaw(MONITOR + "/conversations/" + ab)).get("participants"))
        .hasSize(2);
    JsonNode messages =
        json(admin.session().getRaw(MONITOR + "/conversations/" + ab + "/messages"));
    assertThat(messages.get("messages").get(0).get("body").asText())
        .isEqualTo("The finance deal on the Golf");
    JsonNode hits = json(admin.session().getRaw(MONITOR + "/search?q=golf"));
    assertThat(hits.get("total").asLong()).isEqualTo(1);
    assertThat(status(admin.session().getRaw(MONITOR + "/archives"))).isEqualTo(200);

    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'CHAT_CONVERSATION_MONITORED'"
                    + " AND entity_id = ?",
                Integer.class,
                ab))
        .isEqualTo(2);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'CHAT_MESSAGES_SEARCHED'",
                Integer.class))
        .isEqualTo(1);
    // The audit trail never holds what was said or searched for.
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE changes::text ILIKE '%golf%'"
                    + " OR coalesce(reason, '') ILIKE '%golf%'",
                Integer.class))
        .isZero();
    // Monitoring is separate: the admin's own chat does not open someone else's conversation, and
    // the panel has no way to write.
    assertThat(status(admin.session().getRaw(CHAT + "/conversations/" + ab))).isEqualTo(404);
    assertThat(
            status(
                admin
                    .session()
                    .post(MONITOR + "/conversations/" + ab + "/messages", Map.of("body", "x"))))
        .isIn(403, 404, 405);
    assertThat(status(admin.session().delete(MONITOR + "/conversations/" + ab)))
        .isIn(403, 404, 405);
  }

  @Test
  @DisplayName("a Sales Manager or Controller cannot monitor or open others' private conversations")
  void managersCannotMonitor() throws Exception {
    Who a = person("SALES_EXECUTIVE");
    Who b = person("SALES_EXECUTIVE");
    long ab = privateChat(a, b);
    send(a, ab, "Between us");
    for (String role : new String[] {"SALES_MANAGER", "SALES_CONTROLLER", "DIRECTOR"}) {
      Who w = person(role);
      for (String path :
          new String[] {
            MONITOR + "/conversations",
            MONITOR + "/conversations/" + ab,
            MONITOR + "/conversations/" + ab + "/messages",
            MONITOR + "/search?q=between",
            MONITOR + "/archives",
            MONITOR + "/people"
          }) {
        assertThat(status(w.session().getRaw(path))).as(role + " " + path).isEqualTo(403);
      }
      assertThat(status(w.session().getRaw(CHAT + "/conversations/" + ab))).as(role).isEqualTo(404);
      assertThat(status(w.session().getRaw(CHAT + "/conversations/" + ab + "/messages")))
          .as(role)
          .isEqualTo(404);
    }
  }

  @Test
  @DisplayName("anonymous requests are refused")
  void anonymous() {
    for (String path :
        new String[] {CHAT + "/conversations", CHAT + "/unread", MONITOR + "/conversations"}) {
      assertThat(status(asAnonymous().getRaw(path))).as(path).isIn(401, 403);
    }
  }

  @Test
  @DisplayName("another dealership can neither find, open, message nor monitor this one's chat")
  void dealershipsAreIsolated() throws Exception {
    Who a = person("SALES_EXECUTIVE");
    Who b = person("SALES_MANAGER");
    long ab = privateChat(a, b);
    send(a, ab, "Cargem only");
    long g =
        json(b.session().post(CHAT + "/groups", group("Cargem group", a.id()))).get("id").asLong();

    Who them = personIn(other.id(), "SALES_MANAGER");
    Who theirAdmin = personIn(other.id(), "SYSTEM_ADMIN");
    List<Long> found = new ArrayList<>();
    json(them.session().getRaw(CHAT + "/people"))
        .get("people")
        .forEach(p -> found.add(p.get("id").asLong()));
    assertThat(found).doesNotContain(a.id(), b.id()).contains(theirAdmin.id());
    assertThat(
            status(them.session().post(CHAT + "/conversations/private", Map.of("userId", a.id()))))
        .isEqualTo(422);
    assertThat(status(them.session().post(CHAT + "/groups", group("Poach", a.id()))))
        .isEqualTo(422);
    for (long c : new long[] {ab, g}) {
      assertThat(status(them.session().getRaw(CHAT + "/conversations/" + c))).isEqualTo(404);
      assertThat(status(them.session().getRaw(CHAT + "/conversations/" + c + "/messages")))
          .isEqualTo(404);
      assertThat(
              status(
                  them.session()
                      .post(
                          CHAT + "/conversations/" + c + "/messages",
                          Map.of("body", "Hi", "clientId", UUID.randomUUID().toString()))))
          .isEqualTo(404);
      assertThat(status(theirAdmin.session().getRaw(MONITOR + "/conversations/" + c)))
          .isEqualTo(404);
      assertThat(status(theirAdmin.session().getRaw(MONITOR + "/conversations/" + c + "/messages")))
          .isEqualTo(404);
    }
    assertThat(
            status(them.session().put(CHAT + "/groups/" + g + "/members/" + them.id(), Map.of())))
        .isEqualTo(404);
    assertThat(json(them.session().getRaw(CHAT + "/conversations")).get("conversations")).isEmpty();
    assertThat(json(theirAdmin.session().getRaw(MONITOR + "/conversations")).get("total").asLong())
        .isZero();
    assertThat(
            json(theirAdmin.session().getRaw(MONITOR + "/search?q=cargem")).get("total").asLong())
        .isZero();
  }
}
