package com.cargem.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cargem.chat.internal.service.ChatArchiveJob;
import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

/** Private messages, groups, reading, history by day and permanence (M-CHAT, TST-CHAT-001…005). */
@Tag("integration")
class ChatTest extends IntegrationTestBase {

  private static final String CHAT = "/api/v1/chat";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private ChatArchiveJob archive;

  private record Who(long id, HttpSession session) {}

  private Who person(String name, String role) {
    String email = name + RUN.incrementAndGet() + "@example.test";
    long id = users.createActive(email, role).getId();
    HttpSession s = asAnonymous();
    s.login(email, TestUserFactory.PASSWORD);
    return new Who(id, s);
  }

  private JsonNode json(ResponseEntity<String> r) throws Exception {
    assertThat(r.getStatusCode().value()).as(r.getBody()).isBetween(200, 299);
    return mapper.readTree(r.getBody());
  }

  private long privateChat(Who from, Who to) throws Exception {
    return json(from.session().post(CHAT + "/conversations/private", Map.of("userId", to.id())))
        .get("id")
        .asLong();
  }

  private JsonNode send(Who from, long conversation, String text) throws Exception {
    return json(
        from.session()
            .post(
                CHAT + "/conversations/" + conversation + "/messages",
                Map.of("body", text, "clientId", UUID.randomUUID().toString())));
  }

  private long unread(Who who) throws Exception {
    return json(who.session().getRaw(CHAT + "/unread")).get("total").asLong();
  }

  @Test
  @DisplayName("a sales executive finds a controller, and a pair has one private conversation")
  void privateConversationOncePerPair() throws Exception {
    Who exec = person("chat.exec", "SALES_EXECUTIVE");
    Who controller = person("chat.ctrl", "SALES_CONTROLLER");

    JsonNode people = json(exec.session().getRaw(CHAT + "/people")).get("people");
    List<Long> ids = new ArrayList<>();
    people.forEach(p -> ids.add(p.get("id").asLong()));
    assertThat(ids).contains(controller.id()).doesNotContain(exec.id());
    assertThat(json(exec.session().getRaw(CHAT + "/people?q=zzz")).get("people")).isEmpty();

    long first = privateChat(exec, controller);
    long again = privateChat(controller, exec);
    assertThat(again).isEqualTo(first);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM chat_conversations WHERE kind = 'PRIVATE'", Integer.class))
        .isEqualTo(1);
    // Starting a conversation with oneself is refused.
    assertThat(
            exec.session()
                .post(CHAT + "/conversations/private", Map.of("userId", exec.id()))
                .getStatusCode()
                .value())
        .isEqualTo(422);
  }

  @Test
  @DisplayName("unread counts, read position, Read status and ordering by latest activity")
  void unreadAndRead() throws Exception {
    Who a = person("chat.a", "SALES_EXECUTIVE");
    Who b = person("chat.b", "SALES_MANAGER");
    Who c = person("chat.c", "RECEPTIONIST");
    long ab = privateChat(a, b);
    long cb = privateChat(c, b);

    send(a, ab, "Hello from A");
    send(a, ab, "Are you in today?");
    JsonNode later = send(c, cb, "Customer at the desk");
    assertThat(unread(b)).isEqualTo(3);

    JsonNode list = json(b.session().getRaw(CHAT + "/conversations")).get("conversations");
    assertThat(list.get(0).get("id").asLong()).isEqualTo(cb);
    assertThat(list.get(0).get("unread").asLong()).isEqualTo(1);
    assertThat(list.get(0).get("lastMessage").asText()).isEqualTo("Customer at the desk");
    assertThat(list.get(1).get("unread").asLong()).isEqualTo(2);
    assertThat(json(b.session().getRaw(CHAT + "/conversations?filter=UNREAD")).get("conversations"))
        .hasSize(2);

    json(
        b.session()
            .post(
                CHAT + "/conversations/" + cb + "/read",
                Map.of("lastMessageId", later.get("id").asLong())));
    assertThat(unread(b)).isEqualTo(2);
    // Reading never moves backwards.
    json(b.session().post(CHAT + "/conversations/" + cb + "/read", Map.of("lastMessageId", 0)));
    assertThat(unread(b)).isEqualTo(2);

    JsonNode mine = json(c.session().getRaw(CHAT + "/conversations/" + cb + "/messages"));
    assertThat(mine.get("messages").get(0).get("readBy").asInt()).isEqualTo(1);
    assertThat(mine.get("messages").get(0).get("mine").asBoolean()).isTrue();
    JsonNode unreadByB = json(a.session().getRaw(CHAT + "/conversations/" + ab + "/messages"));
    assertThat(unreadByB.get("messages").get(1).get("readBy").asInt()).isZero();
  }

  @Test
  @DisplayName("a retried send is stored once, and concurrent senders lose nothing")
  void idempotentAndConcurrent() throws Exception {
    Who a = person("chat.ia", "SALES_EXECUTIVE");
    Who b = person("chat.ib", "SALES_EXECUTIVE");
    long ab = privateChat(a, b);
    String clientId = UUID.randomUUID().toString();
    Map<String, Object> body = Map.of("body", "Once", "clientId", clientId);
    long first =
        json(a.session().post(CHAT + "/conversations/" + ab + "/messages", body))
            .get("id")
            .asLong();
    long second =
        json(a.session().post(CHAT + "/conversations/" + ab + "/messages", body))
            .get("id")
            .asLong();
    assertThat(second).isEqualTo(first);

    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      List<Future<List<Long>>> futures = new ArrayList<>();
      for (Who w : List.of(a, b)) {
        futures.add(
            pool.submit(
                () -> {
                  List<Long> sent = new ArrayList<>();
                  for (int i = 0; i < 10; i++) {
                    sent.add(send(w, ab, "msg " + i).get("id").asLong());
                  }
                  return sent;
                }));
      }
      Set<Long> all = new HashSet<>();
      for (Future<List<Long>> f : futures) {
        all.addAll(f.get());
      }
      assertThat(all).hasSize(20);
    } finally {
      pool.shutdownNow();
    }
    JsonNode messages =
        json(a.session().getRaw(CHAT + "/conversations/" + ab + "/messages?limit=100"))
            .get("messages");
    assertThat(messages).hasSize(21);
    long previous = 0;
    for (JsonNode m : messages) {
      assertThat(m.get("id").asLong()).isGreaterThan(previous);
      previous = m.get("id").asLong();
    }
  }

  @Test
  @DisplayName("history loads in pages: newest 50, then earlier, then nothing newer")
  void paging() throws Exception {
    Who a = person("chat.pa", "SALES_EXECUTIVE");
    Who b = person("chat.pb", "SALES_EXECUTIVE");
    long ab = privateChat(a, b);
    for (int i = 1; i <= 60; i++) {
      send(a, ab, "m" + i);
    }
    JsonNode page = json(b.session().getRaw(CHAT + "/conversations/" + ab + "/messages"));
    assertThat(page.get("hasEarlier").asBoolean()).isTrue();
    assertThat(page.get("messages")).hasSize(50);
    assertThat(page.get("messages").get(0).get("body").asText()).isEqualTo("m11");
    assertThat(page.get("messages").get(49).get("body").asText()).isEqualTo("m60");
    long oldest = page.get("messages").get(0).get("id").asLong();
    long newest = page.get("messages").get(49).get("id").asLong();
    JsonNode earlier =
        json(b.session().getRaw(CHAT + "/conversations/" + ab + "/messages?before=" + oldest));
    assertThat(earlier.get("messages")).hasSize(10);
    assertThat(earlier.get("hasEarlier").asBoolean()).isFalse();
    assertThat(
            json(b.session().getRaw(CHAT + "/conversations/" + ab + "/messages?after=" + newest))
                .get("messages"))
        .isEmpty();
  }

  @Test
  @DisplayName(
      "a manager runs the group; members cannot; a removed member gets nothing new and keeps the"
          + " past")
  void groups() throws Exception {
    Who manager = person("chat.gm", "SALES_MANAGER");
    Who exec = person("chat.ge", "SALES_EXECUTIVE");
    Who exec2 = person("chat.ge2", "SALES_EXECUTIVE");
    Who outsider = person("chat.go", "SALES_EXECUTIVE");

    JsonNode group =
        json(
            manager
                .session()
                .post(
                    CHAT + "/groups",
                    Map.of(
                        "name",
                        "Rainham sales",
                        "description",
                        "Daily team chat",
                        "memberIds",
                        List.of(exec.id(), exec2.id()))));
    long g = group.get("id").asLong();
    assertThat(group.get("participants")).hasSize(3);
    assertThat(group.get("canManage").asBoolean()).isTrue();

    send(exec, g, "Morning all");
    send(exec2, g, "Morning");
    assertThat(unread(manager)).isEqualTo(2);

    // A member, even one later named, cannot change the group.
    String path = CHAT + "/groups/" + g;
    assertThat(
            exec.session()
                .put(path + "/members/" + outsider.id(), Map.of())
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(
            exec.session()
                .patch(path, Map.of("name", "Mine", "version", 0))
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(exec.session().delete(path + "/members/" + exec2.id()).getStatusCode().value())
        .isEqualTo(403);
    // An uninvited colleague cannot see, read or post.
    String conv = CHAT + "/conversations/" + g;
    assertThat(outsider.session().getRaw(conv).getStatusCode().value()).isEqualTo(404);
    assertThat(outsider.session().getRaw(conv + "/messages").getStatusCode().value())
        .isEqualTo(404);
    assertThat(
            outsider
                .session()
                .post(
                    conv + "/messages",
                    Map.of("body", "Let me in", "clientId", UUID.randomUUID().toString()))
                .getStatusCode()
                .value())
        .isEqualTo(404);

    // The manager renames it and removes exec2.
    json(manager.session().patch(path, Map.of("name", "Rainham team", "version", 0)));
    json(manager.session().delete(path + "/members/" + exec2.id()));
    send(manager, g, "Said after exec2 left");

    var removed =
        exec2
            .session()
            .post(
                conv + "/messages",
                Map.of("body", "Still here?", "clientId", UUID.randomUUID().toString()));
    assertThat(removed.getStatusCode().value()).isEqualTo(403);
    assertThat(exec2.session().problem(removed).code()).isEqualTo("CHAT_NOT_A_MEMBER");
    JsonNode seen = json(exec2.session().getRaw(conv + "/messages")).get("messages");
    List<String> bodies = new ArrayList<>();
    seen.forEach(m -> bodies.add(m.get("body").asText()));
    assertThat(bodies).containsExactly("Morning all", "Morning");
    assertThat(unread(exec2)).isZero();
    assertThat(
            json(exec2.session().getRaw(CHAT + "/conversations"))
                .get("conversations")
                .get(0)
                .get("left")
                .asBoolean())
        .isTrue();

    // exec leaves on their own.
    json(exec.session().delete(path + "/members/" + exec.id()));
    JsonNode detail = json(manager.session().getRaw(conv));
    List<String> events = new ArrayList<>();
    detail.get("history").forEach(h -> events.add(h.get("event").asText()));
    assertThat(events).containsExactly("CREATED", "ADDED", "ADDED", "REMOVED", "LEFT");
    assertThat(detail.get("name").asText()).isEqualTo("Rainham team");
    // Every message and every participation is still there.
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM chat_messages WHERE conversation_id = ?", Integer.class, g))
        .isEqualTo(3);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM chat_participants WHERE conversation_id = ?",
                Integer.class,
                g))
        .isEqualTo(3);
    assertThat(
            jdbc.queryForList(
                "SELECT action FROM audit_logs WHERE entity_type = 'CHAT_CONVERSATION' AND entity_id = ?",
                String.class,
                g))
        .contains(
            "CHAT_GROUP_CREATED", "CHAT_GROUP_CHANGED", "CHAT_MEMBER_REMOVED", "CHAT_MEMBER_LEFT");
    // The last manager cannot be removed while others remain; a non-creator manager can be added.
    json(manager.session().put(path + "/members/" + exec.id(), Map.of()));
    assertThat(manager.session().delete(path + "/members/" + manager.id()).getStatusCode().value())
        .isEqualTo(422);
    assertThat(
            manager
                .session()
                .put(path + "/managers/" + exec.id(), Map.of())
                .getStatusCode()
                .value())
        .isEqualTo(422);
  }

  @Test
  @DisplayName("no one can edit or delete a message, through the API or the database")
  void messagesArePermanent() throws Exception {
    Who a = person("chat.da", "SYSTEM_ADMIN");
    Who b = person("chat.db", "SALES_MANAGER");
    long ab = privateChat(a, b);
    long id = send(a, ab, "Original words").get("id").asLong();
    String path = CHAT + "/conversations/" + ab + "/messages/" + id;
    for (Who w : List.of(a, b)) {
      assertThat(w.session().delete(path).getStatusCode().value()).isIn(404, 405);
      assertThat(w.session().put(path, Map.of("body", "Changed")).getStatusCode().value())
          .isIn(404, 405);
      assertThat(w.session().patch(path, Map.of("body", "Changed")).getStatusCode().value())
          .isIn(404, 405);
      assertThat(w.session().delete(CHAT + "/messages/" + id).getStatusCode().value())
          .isIn(404, 405);
    }
    assertThat(a.session().delete(CHAT + "/monitor/conversations/" + ab).getStatusCode().value())
        .isIn(404, 405);
    assertThatThrownBy(() -> jdbc.update("UPDATE chat_messages SET body = 'x' WHERE id = ?", id))
        .hasMessageContaining("permanent");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM chat_messages WHERE id = ?", id))
        .hasMessageContaining("permanent");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM chat_conversations WHERE id = ?", ab))
        .hasMessageContaining("permanent");
    assertThat(jdbc.queryForObject("SELECT body FROM chat_messages WHERE id = ?", String.class, id))
        .isEqualTo("Original words");
  }

  @Test
  @DisplayName("history by day, and the nightly archive keeps every message readable")
  void daysAndArchive() throws Exception {
    Who a = person("chat.ya", "SALES_EXECUTIVE");
    Who b = person("chat.yb", "SALES_EXECUTIVE");
    long ab = privateChat(a, b);
    LocalDate today = LocalDate.now(ZoneId.of("Europe/London"));
    LocalDate earlier = today.minusDays(2);
    long d = users.cargemId();
    for (String text : new String[] {"Two days ago", "Also then"}) {
      jdbc.update(
          "INSERT INTO chat_messages (dealership_id, conversation_id, sender_id, body, client_id,"
              + " sent_at, sent_day) VALUES (?, ?, ?, ?, ?, now() - interval '2 days', ?)",
          d,
          ab,
          a.id(),
          text,
          UUID.randomUUID(),
          earlier);
    }
    send(b, ab, "Today");

    JsonNode days = json(a.session().getRaw(CHAT + "/conversations/" + ab + "/days")).get("days");
    assertThat(days).hasSize(2);
    assertThat(days.get(0).get("day").asText()).isEqualTo(today.toString());
    assertThat(days.get(1).get("messages").asLong()).isEqualTo(2);
    JsonNode thatDay =
        json(a.session().getRaw(CHAT + "/conversations/" + ab + "/messages?day=" + earlier))
            .get("messages");
    assertThat(thatDay).hasSize(2);
    assertThat(thatDay.get(0).get("body").asText()).isEqualTo("Two days ago");

    assertThat(archive.run(today)).isEqualTo(1);
    assertThat(archive.run(today)).isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT message_count FROM chat_daily_archives WHERE conversation_id = ? AND day = ?",
                Integer.class,
                ab,
                earlier))
        .isEqualTo(2);
    assertThat(
            json(a.session().getRaw(CHAT + "/conversations/" + ab + "/messages")).get("messages"))
        .hasSize(3);
  }

  @Test
  @DisplayName(
      "a deactivated colleague cannot be messaged or found; their messages keep their name")
  void deactivatedColleague() throws Exception {
    Who a = person("chat.xa", "SALES_EXECUTIVE");
    Who b = person("chat.xb", "SALES_EXECUTIVE");
    long ab = privateChat(a, b);
    send(b, ab, "Leaving on Friday");
    // Disabled the way an administrator does it, which also ends their sessions.
    Who admin = person("chat.xadmin", "SYSTEM_ADMIN");
    long version =
        jdbc.queryForObject("SELECT version FROM users WHERE id = ?", Long.class, b.id());
    assertThat(
            admin
                .session()
                .post(
                    "/api/v1/users/" + b.id() + "/status",
                    "{\"status\":\"DISABLED\",\"reason\":\"left\",\"version\":%d}"
                        .formatted(version))
                .getStatusCode()
                .value())
        .isEqualTo(200);

    var refused =
        a.session()
            .post(
                CHAT + "/conversations/" + ab + "/messages",
                Map.of("body", "Bye", "clientId", UUID.randomUUID().toString()));
    assertThat(refused.getStatusCode().value()).isEqualTo(422);
    List<Long> ids = new ArrayList<>();
    json(a.session().getRaw(CHAT + "/people"))
        .get("people")
        .forEach(p -> ids.add(p.get("id").asLong()));
    assertThat(ids).doesNotContain(b.id());
    JsonNode history = json(a.session().getRaw(CHAT + "/conversations/" + ab + "/messages"));
    assertThat(history.get("messages").get(0).get("senderName").asText()).isEqualTo("Test User");
    assertThat(b.session().getRaw(CHAT + "/unread").getStatusCode().value()).isIn(401, 403);
  }
}
