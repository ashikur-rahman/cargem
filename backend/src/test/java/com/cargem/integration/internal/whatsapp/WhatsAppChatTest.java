package com.cargem.integration.internal.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * ADR-161: whose chat a message is, answering, the ticks, unread counts and who may do what, from
 * Meta's signed call to what staff read. A small server stands in for Meta.
 */
@Tag("security")
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(
    properties = {
      "cargem.integration.whatsapp.enabled=true",
      "cargem.integration.whatsapp.app-secret=" + WhatsAppChatTest.SECRET,
      "cargem.integration.whatsapp.verify-token=verify-me",
      "cargem.integration.whatsapp.phone-number-id=" + WhatsAppChatTest.NUMBER,
      "cargem.integration.whatsapp.send-enabled=true",
      "cargem.integration.whatsapp.access-token=" + WhatsAppChatTest.ACCESS,
      "cargem.integration.whatsapp.business-account-id=5566778899"
    })
class WhatsAppChatTest extends IntegrationTestBase {

  static final String SECRET = "chat-test-app-secret";
  static final String ACCESS = "chat-test-access-token";
  static final String NUMBER = "100200300400500";
  private static final String CRM = "/api/v1/crm";
  private static final String ROBIN = "447700900123";
  private static final AtomicInteger RUN = new AtomicInteger();
  private static final AtomicInteger SENT = new AtomicInteger();

  /** What Cargem asked Meta to do, and what Meta answers next. */
  private static final List<JsonNode> ASKED = new CopyOnWriteArrayList<>();

  private static final List<String> TOKENS = new CopyOnWriteArrayList<>();

  /** Customers' files at Meta, by id. */
  private static final Map<String, byte[]> FILES = new java.util.concurrent.ConcurrentHashMap<>();

  private static volatile int errorCode;
  private static volatile int errorsLeft;
  private static volatile boolean breakOff;
  private static volatile boolean registered;
  private static volatile boolean subscribed;
  private static volatile String nameChange;

  /** The number is in WhatsApp Business on a phone too, and what Meta says runs it. */
  private static volatile boolean onPhone;

  private static volatile String platform;
  private static volatile String phoneMessages;
  private static final HttpServer META = meta();

  @Autowired private SecondDealership dealerships;
  @Autowired private WhatsAppEventProcessor processor;
  @Autowired private WhatsAppCloudApi api;

  private int run;
  private HttpSession exec;
  private HttpSession other;
  private HttpSession manager;

  @DynamicPropertySource
  static void metaAddress(DynamicPropertyRegistry registry) {
    registry.add(
        "cargem.integration.whatsapp.graph-url",
        () -> "http://localhost:" + META.getAddress().getPort());
  }

  private static HttpServer meta() {
    try {
      HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
      var json = new com.fasterxml.jackson.databind.ObjectMapper();
      server.createContext(
          "/",
          exchange -> {
            TOKENS.add(String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
            byte[] in = exchange.getRequestBody().readAllBytes();
            int status = 200;
            String out;
            String path = exchange.getRequestURI().getPath();
            if (path.endsWith("/message_templates")) {
              out = TEMPLATES;
            } else if (path.startsWith("/file/")) {
              byte[] file = FILES.get(path.substring(6));
              exchange.sendResponseHeaders(file == null ? 404 : 200, file == null ? -1 : 0);
              if (file != null) {
                exchange.getResponseBody().write(file);
              }
              exchange.close();
              return;
            } else if (path.endsWith("/subscribed_apps")) {
              subscribed |= "POST".equals(exchange.getRequestMethod());
              String other = "{\"whatsapp_business_api_data\":{\"id\":\"1\"}}";
              out =
                  "{\"success\":true,\"data\":[%s]}"
                      .formatted(subscribed ? other + "," + other.replace("1", "77") : other);
            } else if (path.endsWith("/77/subscriptions")) {
              status = ("Bearer 77|" + SECRET).equals(TOKENS.get(TOKENS.size() - 1)) ? 200 : 400;
              out =
                  "{\"data\":[{\"object\":\"whatsapp_business_account\",\"fields\":[%s]}]}"
                      .formatted("{\"name\":\"messages\"}" + phoneMessages);
            } else if (path.endsWith("/" + NUMBER)) {
              if ("POST".equals(exchange.getRequestMethod())) {
                ASKED.add(json.readTree(in));
                out = "{\"success\":true}";
              } else if (exchange.getRequestURI().getQuery().contains("new_display_name")) {
                status = nameChange == null ? 400 : 200;
                out = nameChange == null ? "{\"error\":{\"code\":100}}" : nameChange;
              } else if (exchange.getRequestURI().getQuery().equals("fields=is_on_biz_app")) {
                out = "{\"is_on_biz_app\":" + onPhone + "}";
              } else if (exchange.getRequestURI().getQuery().equals("fields=platform_type")) {
                out = "{\"platform_type\":\"" + platform + "\"}";
              } else {
                out = NUMBER_AT_META.formatted(registered ? "CONNECTED" : "PENDING");
              }
            } else if ("GET".equals(exchange.getRequestMethod())) {
              String id = path.substring(path.lastIndexOf('/') + 1);
              String host = "elsewhere".equals(id) ? "files.example.test" : "localhost";
              out =
                  "{\"url\":\"http://%s:%d/file/%s\",\"file_size\":\"%s\"}"
                      .formatted(
                          host,
                          exchange.getLocalAddress().getPort(),
                          id,
                          "huge".equals(id) ? "30000000" : "100");
            } else {
              JsonNode asked = json.readTree(in);
              ASKED.add(asked);
              if (breakOff) {
                exchange.close();
                return;
              }
              if (errorsLeft > 0) {
                errorsLeft--;
                status = 400;
                out = "{\"error\":{\"code\":" + errorCode + ",\"message\":\"Meta's words\"}}";
              } else if ("read".equals(asked.path("status").asText())) {
                out = "{\"success\":true}";
              } else if (path.endsWith("/register")) {
                registered = true;
                out = "{\"success\":true}";
              } else {
                out = "{\"messages\":[{\"id\":\"wamid.OUT" + SENT.incrementAndGet() + "\"}]}";
              }
            }
            byte[] bytes = out.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
          });
      server.start();
      return server;
    } catch (java.io.IOException ex) {
      throw new IllegalStateException(ex);
    }
  }

  private static final String NUMBER_AT_META =
      """
      {"display_phone_number":"+44 7700 900000","verified_name":"Cargem","quality_rating":"GREEN",
       "status":"%s","health_status":{"can_send_message":"LIMITED","entities":[
        {"entity_type":"PHONE_NUMBER","id":"1","can_send_message":"LIMITED",
         "additional_info":["The display name is not approved yet."]},
        {"entity_type":"APP","id":"77","can_send_message":"AVAILABLE",
         "errors":[{"error_code":138025,"error_description":"No SIP server"}]}]}}""";

  private static final String TEMPLATES =
      """
      {"data":[
       {"name":"enquiry_reply","language":"en_GB","category":"UTILITY","status":"APPROVED",
        "components":[{"type":"BODY","text":"Hello {{1}}, it's {{2}} at Cargem."},
                      {"type":"FOOTER","text":"Cargem"}]},
       {"name":"with_picture","language":"en_GB","category":"MARKETING","status":"APPROVED",
        "components":[{"type":"HEADER","format":"IMAGE"},{"type":"BODY","text":"Look"}]},
       {"name":"waiting","language":"en_GB","category":"UTILITY","status":"PENDING",
        "components":[{"type":"BODY","text":"Not yet"}]}]}""";

  @AfterAll
  static void stopMeta() {
    META.stop(0);
  }

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute(
        "TRUNCATE TABLE whatsapp_webhook_events, whatsapp_conversations, leads, customers"
            + " RESTART IDENTITY CASCADE");
    ASKED.clear();
    TOKENS.clear();
    FILES.clear();
    errorsLeft = 0;
    breakOff = false;
    registered = false;
    subscribed = false;
    nameChange = null;
    onPhone = false;
    platform = "CLOUD_API";
    phoneMessages = "";
    run = RUN.incrementAndGet();
    exec = as("wc.exec" + run + "@example.test", "SALES_EXECUTIVE");
    other = as("wc.other" + run + "@example.test", "SALES_EXECUTIVE");
    manager = as("wc.mgr" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    jdbc.execute("TRUNCATE TABLE whatsapp_webhook_events, whatsapp_conversations CASCADE");
    dealerships.removeAllButCargem();
  }

  // ------------------------------------------------------------------ whose message it is

  @Test
  @DisplayName("an unknown number becomes one customer and one lead, with everything they write")
  void unknownNumber() throws Exception {
    arrive(text("wamid.1", ROBIN, "GB.1", "Is the Golf still there?", now()));
    arrive(text("wamid.2", ROBIN, "GB.1", "Hello?", now()));

    assertThat(count("customers")).isEqualTo(1);
    assertThat(count("leads")).isEqualTo(1);
    Map<String, Object> lead =
        jdbc.queryForMap(
            "SELECT s.code, c.phone, c.first_name, c.last_name, l.assigned_user_id,"
                + " (SELECT string_agg(channel, ',') FROM lead_source_touches t"
                + "   WHERE t.lead_id = l.id) AS touches"
                + " FROM leads l JOIN lead_sources s ON s.id = l.source_id"
                + " JOIN customers c ON c.id = l.customer_id");
    assertThat(lead)
        .containsEntry("code", "WHATSAPP")
        .containsEntry("phone", "+447700900123")
        .containsEntry("first_name", "Robin")
        .containsEntry("last_name", "Test")
        .containsEntry("assigned_user_id", null)
        .containsEntry("touches", "WHATSAPP");
    assertThat(texts(manager, onlyLead())).containsExactly("Is the Golf still there?", "Hello?");
    assertThat(states()).containsOnly("PROCESSED");
  }

  @Test
  @DisplayName("what customers wrote before the server was given their number is handled later")
  void writtenBeforeTheNumberWasSet() throws Exception {
    for (String words : new String[] {"Open on Saturday?", "To someone else"}) {
      ObjectNode call = text("wamid." + words.length(), ROBIN, "GB.1", words, now());
      ((ObjectNode) value(call).get("metadata")).put("phone_number_id", "990001112223");
      arrive(call);
    }
    assertThat(states()).containsOnly("UNKNOWN_NUMBER");
    assertThat(count("leads")).isZero();

    // The server restarts with the number the first one was written to.
    jdbc.update(
        "UPDATE whatsapp_webhook_events SET body = replace(body, '990001112223', ?)"
            + " WHERE body LIKE '%Saturday%'",
        NUMBER);
    ReflectionTestUtils.setField(processor, "caughtUp", false);
    processor.run();

    assertThat(texts(manager, onlyLead())).containsExactly("Open on Saturday?");
    assertThat(states()).containsExactlyInAnyOrder("PROCESSED", "UNKNOWN_NUMBER");
  }

  @Test
  @DisplayName("a known customer's message goes on their open lead, however the number was typed")
  void knownCustomer() throws Exception {
    String lead = lead(exec, "07700 900123", "Robin");
    lead(exec, "07700 900999", "Someone Else");

    arrive(text("wamid.1", ROBIN, "GB.1", "Hi", now()));

    assertThat(count("leads")).isEqualTo(2);
    assertThat(texts(exec, lead)).containsExactly("Hi");
  }

  @Test
  @DisplayName(
      "a message brings a hidden lead back to the board and rings its salesperson's bell, also one"
          + " a manager puts there (ADR-163)")
  void hiddenLead() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    hide(lead);
    arrive(text("wamid.1", ROBIN, "GB.1", "Is it still there?", now()));
    assertThat(count("leads")).isEqualTo(1);
    assertThat(texts(exec, lead)).containsExactly("Is it still there?");
    assertThat(count("leads WHERE board_hidden_at IS NOT NULL")).isZero();
    assertThat(backInTheBell(exec)).isEqualTo(1);

    String theirs = lead(other, "07700900777", "Sam");
    hide(theirs);
    arrive(text("wamid.2", null, "GB.9", "Sam here", now()));
    assertThat(count("leads WHERE board_hidden_at IS NOT NULL")).as("still waiting").isEqualTo(1);
    JsonNode held = json(manager.getRaw(CRM + "/whatsapp/waiting")).get(0);
    json(
        manager.post(
            CRM + "/whatsapp/chats/" + held.get("conversationId").asText() + "/match",
            Map.of("leadPublicId", theirs)));
    assertThat(count("leads WHERE board_hidden_at IS NOT NULL")).isZero();
    assertThat(backInTheBell(other)).isEqualTo(1);
  }

  @Test
  @DisplayName("a number two customers share waits for a manager, who puts it on the right one")
  void sharedNumber() throws Exception {
    String mine = lead(exec, "07700900123", "Robin");
    String theirs = lead(other, "07700900777", "Sam");
    jdbc.update("UPDATE customers SET mobile = '+447700900123' WHERE first_name = 'Sam'");

    arrive(text("wamid.1", ROBIN, "GB.1", "It's me", now()));

    assertThat(texts(exec, mine)).isEmpty();
    assertThat(texts(other, theirs)).isEmpty();
    assertThat(count("leads")).isEqualTo(2);
    assertThat(json(manager.getRaw(CRM + "/whatsapp/unread")).get("waiting").asInt()).isEqualTo(1);
    assertThat(json(exec.getRaw(CRM + "/whatsapp/unread")).get("waiting").asInt()).isZero();
    assertThat(exec.getRaw(CRM + "/whatsapp/waiting").getStatusCode().value()).isEqualTo(403);
    JsonNode held = json(manager.getRaw(CRM + "/whatsapp/waiting")).get(0);
    assertThat(held.get("reason").asText()).isEqualTo("AMBIGUOUS");
    assertThat(held.get("candidates")).hasSize(2);
    assertThat(held.get("messages").get(0).get("text").asText()).isEqualTo("It's me");
    String match = CRM + "/whatsapp/chats/" + held.get("conversationId").asText() + "/match";
    assertThat(exec.post(match, Map.of("leadPublicId", mine)).getStatusCode().value())
        .isEqualTo(403);
    assertThat(manager.post(match, Map.of()).getStatusCode().value()).isEqualTo(422);

    assertThat(manager.post(match, Map.of("leadPublicId", theirs)).getStatusCode().value())
        .isEqualTo(200);

    assertThat(texts(other, theirs)).containsExactly("It's me");
    arrive(text("wamid.2", ROBIN, "GB.1", "Thanks", now()));
    assertThat(texts(other, theirs)).containsExactly("It's me", "Thanks");
    assertThat(texts(exec, mine)).isEmpty();

    // Matched to the wrong one: moving it takes every message along.
    assertThat(manager.post(match, Map.of("leadPublicId", mine)).getStatusCode().value())
        .isEqualTo(200);
    assertThat(texts(exec, mine)).containsExactly("It's me", "Thanks");
    assertThat(texts(other, theirs)).isEmpty();
  }

  @Test
  @DisplayName("a hidden number waits; once matched, the person is known by Meta's id")
  void hiddenNumber() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", null, "GB.9", "Hi", now()));

    assertThat(count("leads")).isEqualTo(1);
    JsonNode held = json(manager.getRaw(CRM + "/whatsapp/waiting")).get(0);
    assertThat(held.get("reason").asText()).isEqualTo("NO_NUMBER");
    assertThat(held.has("phone")).isFalse();
    manager.post(
        CRM + "/whatsapp/chats/" + held.get("conversationId").asText() + "/match",
        Map.of("leadPublicId", lead));
    arrive(text("wamid.2", null, "GB.9", "Again", now()));
    assertThat(texts(exec, lead)).containsExactly("Hi", "Again");

    assertThat(send(exec, lead, "Hello Robin").getStatusCode().value()).isEqualTo(201);
    assertThat(ASKED.get(0).get("recipient").asText()).isEqualTo("GB.9");
    assertThat(ASKED.get(0).has("to")).isFalse();
  }

  @Test
  @DisplayName("a number WhatsApp gave to someone else never reaches the old customer's chat")
  void reusedNumber() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "From Robin", now()));

    arrive(text("wamid.2", ROBIN, "GB.2", "From a stranger", now()));
    arrive(text("wamid.3", ROBIN, "GB.2", "Me again", now()));

    assertThat(texts(exec, lead)).containsExactly("From Robin");
    JsonNode held = json(manager.getRaw(CRM + "/whatsapp/waiting"));
    assertThat(held).hasSize(1);
    assertThat(held.get(0).get("reason").asText()).isEqualTo("NUMBER_REUSED");
    assertThat(held.get(0).get("messages")).hasSize(2);

    String placed =
        json(manager.post(
                CRM + "/whatsapp/chats/" + held.get(0).get("conversationId").asText() + "/match",
                Map.of("newCustomer", true)))
            .get("leadPublicId")
            .asText();
    assertThat(placed).isNotEqualTo(lead);
    assertThat(texts(manager, placed)).containsExactly("From a stranger", "Me again");
    assertThat(count("customers")).isEqualTo(2);
  }

  @Test
  @DisplayName("one call with two people and a repeated message keeps them apart and counts once")
  void batchAndRepeat() throws Exception {
    ObjectNode first = text("wamid.1", ROBIN, "GB.1", "From Robin", now());
    ObjectNode second = text("wamid.2", "447700900456", "GB.2", "From Alex", now());
    ObjectNode both = first.deepCopy();
    ArrayNode messages = (ArrayNode) value(both).get("messages");
    messages.add(value(second).get("messages").get(0));
    messages.add(value(first).get("messages").get(0));
    ObjectNode contact = (ObjectNode) value(second).get("contacts").get(0);
    ((ObjectNode) contact.get("profile")).put("name", "Alex");
    ((ArrayNode) value(both).get("contacts")).add(contact);

    arrive(both);
    // The same message in another call, as Meta may repeat it.
    ObjectNode again = first.deepCopy();
    ((ObjectNode) again.get("entry").get(0)).put("id", "2");
    arrive(again);

    assertThat(count("leads")).isEqualTo(2);
    assertThat(
            jdbc.queryForList(
                "SELECT c.first_name || ': ' || m.body FROM lead_messages m"
                    + " JOIN leads l ON l.id = m.lead_id JOIN customers c ON c.id = l.customer_id"
                    + " ORDER BY m.id",
                String.class))
        .containsExactly("Robin: From Robin", "Alex: From Alex");
  }

  @Test
  @DisplayName("after a lost lead a message stays there for 30 days, with a way to a new lead")
  void closedLead() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    lost(29);
    arrive(text("wamid.1", ROBIN, "GB.1", "Thank you", now()));
    assertThat(count("leads")).isEqualTo(1);
    JsonNode chat = chat(exec, lead);
    assertThat(chat.get("leadClosed").asBoolean()).isTrue();

    ResponseEntity<String> made = exec.post(CRM + "/leads/" + lead + "/whatsapp/new-lead", null);
    assertThat(made.getStatusCode().value()).as(made.getBody()).isEqualTo(201);
    String next = json(made).get("leadPublicId").asText();
    arrive(text("wamid.2", ROBIN, "GB.1", "I want another car", now()));
    // It is one chat, so both leads show all of it, and the old one says where it goes on.
    assertThat(texts(exec, next)).containsExactly("Thank you", "I want another car");
    assertThat(texts(exec, lead)).containsExactly("Thank you", "I want another car");
    assertThat(chat(exec, lead).at("/otherLead/leadPublicId").asText()).isEqualTo(next);
    assertThat(chat(exec, next).has("otherLead")).isFalse();
  }

  @Test
  @DisplayName(
      "each of a customer's leads shows the whole chat and where new messages arrive, to whoever may"
          + " open both")
  void twoLeadsOfOneCustomer() throws Exception {
    String golf = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "About the Golf", now()));
    jdbc.update("UPDATE leads SET vehicle_vrm = 'AB12CDE'");
    String polo =
        jdbc.queryForObject(
            "INSERT INTO leads (dealership_id, site_id, source_id, stage_id, customer_id,"
                + " assigned_user_id) SELECT dealership_id, site_id, source_id, stage_id, customer_id,"
                + " assigned_user_id FROM leads RETURNING public_id::text",
            String.class);

    JsonNode there = chat(exec, polo);
    assertThat(texts(exec, polo)).containsExactly("About the Golf");
    assertThat(there.at("/otherLead/leadPublicId").asText()).isEqualTo(golf);
    assertThat(there.at("/otherLead/vehicle").asText()).isEqualTo("AB12CDE");
    assertThat(there.has("conversationId")).isFalse();
    assertThat(there.get("person").asText()).isEqualTo("Robin Test");
    assertThat(chat(exec, golf).has("otherLead")).isFalse();
    assertThat(json(exec.getRaw(CRM + "/whatsapp/unread")).get("chats").asInt()).isEqualTo(1);

    // Reading it on either lead reads it, and the customer's ticks follow the chat's own lead.
    String read = CRM + "/leads/" + polo + "/whatsapp/read";
    assertThat(manager.post(read, null).getStatusCode().value()).isEqualTo(204);
    assertThat(ASKED).isEmpty();
    assertThat(exec.post(read, null).getStatusCode().value()).isEqualTo(204);
    assertThat(json(exec.getRaw(CRM + "/whatsapp/unread")).get("chats").asInt()).isZero();
    assertThat(ASKED).hasSize(1);
    assertThat(ASKED.get(0).get("message_id").asText()).isEqualTo("wamid.1");

    // A colleague who has only the second lead sees none of the first one's chat.
    jdbc.update(
        "UPDATE leads SET assigned_user_id = (SELECT id FROM users WHERE email = ?)"
            + " WHERE public_id = ?::uuid",
        "wc.other" + run + "@example.test",
        polo);
    assertThat(texts(other, polo)).isEmpty();
    assertThat(chat(other, polo).has("otherLead")).isFalse();
    other.post(read, null);
    assertThat(ASKED).hasSize(1);
    assertThat(texts(manager, polo)).containsExactly("About the Golf");

    // Whoever writes from a lead brings the chat there.
    assertThat(send(manager, polo, "We have a Polo too").getStatusCode().value()).isEqualTo(201);
    assertThat(chat(manager, polo).has("otherLead")).isFalse();
    assertThat(chat(manager, golf).at("/otherLead/leadPublicId").asText()).isEqualTo(polo);
    assertThat(texts(manager, golf)).containsExactly("About the Golf", "We have a Polo too");
    assertThat(texts(exec, golf)).containsExactly("About the Golf");
  }

  @Test
  @DisplayName("a message after a lead closed long ago opens a new lead on the same customer")
  void longClosedLead() throws Exception {
    lead(exec, "07700900123", "Robin");
    jdbc.update(
        "UPDATE leads SET lost_at = now() - interval '31 days',"
            + " lost_reason_id = (SELECT id FROM lost_reasons WHERE dealership_id = leads.dealership_id"
            + "   ORDER BY id LIMIT 1)");
    arrive(text("wamid.1", ROBIN, "GB.1", "Hello again", now()));
    assertThat(count("leads")).isEqualTo(2);
    assertThat(count("customers")).isEqualTo(1);
  }

  @Test
  @DisplayName("every kind of message shows as something; notices about an account show nothing")
  void kinds() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    kind("image", "{\"id\":\"1\",\"caption\":\"My car\"}");
    kind("audio", "{\"id\":\"2\",\"voice\":true}");
    kind("document", "{\"id\":\"3\",\"filename\":\"V5.pdf\"}");
    kind("reaction", "{\"message_id\":\"x\",\"emoji\":\"👍\"}");
    kind("location", "{\"latitude\":51.5,\"longitude\":0.2,\"name\":\"Rainham\"}");
    kind("interactive", "{\"button_reply\":{\"id\":\"y\",\"title\":\"Yes please\"}}");
    kind("something_new", "{}");
    kind("ephemeral", "{}");
    kind("system", "{\"body\":\"User changed number\"}");

    assertThat(texts(exec, lead))
        .containsExactly(
            "[Photo] My car",
            "[Voice note]",
            "[Document: V5.pdf]",
            "Reacted 👍",
            "[Location] Rainham (51.5, 0.2)",
            "Yes please",
            "[A kind of message Cargem cannot show. Ask the customer to send it as text.]",
            "[A kind of message Cargem cannot show. Ask the customer to send it as text.]");
  }

  @Test
  @DisplayName(
      "a customer's photo and voice note are kept and opened only by who may read the chat")
  void files() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    FILES.put("11", photo());
    FILES.put("12", "OggS, and the sound".getBytes(StandardCharsets.UTF_8));
    kind("image", "{\"id\":\"11\",\"mime_type\":\"image/jpeg\",\"caption\":\"My car\"}");
    kind("audio", "{\"id\":\"12\",\"mime_type\":\"audio/ogg; codecs=opus\",\"voice\":true}");
    assertThat(chat(exec, lead).at("/messages/0/file/state").asText()).isEqualTo("WAITING");

    assertThat(processor.fetchFiles()).isEqualTo(2);
    assertThat(processor.fetchFiles()).isZero();

    JsonNode messages = chat(exec, lead).get("messages");
    assertThat(messages.at("/0/file/state").asText()).isEqualTo("SAVED");
    assertThat(messages.at("/0/file/mimeType").asText()).isEqualTo("image/jpeg");
    assertThat(messages.at("/1/file/mimeType").asText()).isEqualTo("audio/ogg");
    String photo = CRM + "/whatsapp/messages/" + messages.at("/0/id").asLong() + "/file";
    ResponseEntity<String> opened = exec.getRaw(photo);
    assertThat(opened.getStatusCode().value()).isEqualTo(200);
    assertThat(opened.getHeaders().getContentType()).hasToString("image/jpeg");
    assertThat(opened.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(opened.getHeaders().getContentDisposition().getFilename())
        .matches("WhatsApp \\d{4}-\\d\\d-\\d\\d \\d{4}\\.jpg");
    assertThat(exec.getRaw(photo).getStatusCode().value()).isEqualTo(200);
    // A player on an iPhone asks for the file in parts.
    var cookie = exec.sessionCookie();
    var ask = new org.springframework.http.HttpHeaders();
    ask.add("Cookie", cookie.getName() + "=" + cookie.getValue());
    ask.add("Range", "bytes=0-3");
    var part =
        rest.exchange(
            CRM + "/whatsapp/messages/" + messages.at("/1/id").asLong() + "/file",
            org.springframework.http.HttpMethod.GET,
            new org.springframework.http.HttpEntity<>(ask),
            String.class);
    assertThat(part.getStatusCode().value()).isEqualTo(206);
    assertThat(part.getBody()).isEqualTo("OggS");
    assertThat(manager.getRaw(photo).getStatusCode().value()).isEqualTo(200);
    assertThat(other.getRaw(photo).getStatusCode().value()).isEqualTo(404);
    assertThat(asAnonymous().getRaw(photo).getStatusCode().value()).isEqualTo(401);
    HttpSession reception = as("wc.rec" + run + "@example.test", "RECEPTIONIST");
    assertThat(reception.getRaw(photo).getStatusCode().value()).isEqualTo(403);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'WHATSAPP_FILE_OPENED'"
                    + " AND entity_id = ?",
                Integer.class,
                messages.at("/0/id").asLong()))
        .isEqualTo(2);
  }

  @Test
  @DisplayName(
      "a file Cargem does not keep is named, a fault is tried again, and an old one is lost")
  void filesNotKept() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    FILES.put("21", "PK, an Office file".getBytes(StandardCharsets.UTF_8));
    kind("document", "{\"id\":\"21\",\"filename\":\"list.docx\"}");
    kind("video", "{\"id\":\"huge\"}");
    kind("image", "{\"id\":\"missing\"}");
    // The access token is never sent to an address that is not Meta's.
    kind("audio", "{\"id\":\"elsewhere\"}");
    kind("sticker", "{\"id\":\"25\"}");

    assertThat(processor.fetchFiles()).isZero();

    List<String> states = new ArrayList<>();
    chat(exec, lead).get("messages").forEach(m -> states.add(m.at("/file/state").asText("none")));
    assertThat(states).containsExactly("REFUSED", "REFUSED", "WAITING", "WAITING", "none");

    FILES.put("missing", photo());
    jdbc.update("UPDATE whatsapp_media SET next_attempt_at = now() WHERE state = 'WAITING'");
    assertThat(processor.fetchFiles()).isEqualTo(1);
    jdbc.update("UPDATE lead_messages SET occurred_at = now() - interval '8 days'");
    processor.fetchFiles();
    assertThat(
            jdbc.queryForList("SELECT state FROM whatsapp_media ORDER BY message_id", String.class))
        .containsExactly("REFUSED", "REFUSED", "SAVED", "LOST");
  }

  private static byte[] photo() throws Exception {
    var image = new java.awt.image.BufferedImage(8, 8, java.awt.image.BufferedImage.TYPE_INT_RGB);
    var out = new java.io.ByteArrayOutputStream();
    javax.imageio.ImageIO.write(image, "jpg", out);
    return out.toByteArray();
  }

  // ------------------------------------------------------------------ answering

  @Test
  @DisplayName("an answer goes to Meta once, and its ticks follow Meta in any order")
  void answerAndTicks() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "Hi", now()));
    Map<String, Object> body = Map.of("clientRef", UUID.randomUUID(), "text", "Hello Robin");
    List<CompletableFuture<Integer>> clicks = new ArrayList<>();
    for (int i = 0; i < 4; i++) {
      clicks.add(
          CompletableFuture.supplyAsync(
              () -> exec.post(CRM + "/leads/" + lead + "/whatsapp", body).getStatusCode().value()));
    }
    for (var click : clicks) {
      assertThat(click.get()).isEqualTo(201);
    }

    assertThat(ASKED).hasSize(1);
    assertThat(ASKED.get(0).get("to").asText()).isEqualTo(ROBIN);
    assertThat(ASKED.get(0).get("text").get("body").asText()).isEqualTo("Hello Robin");
    assertThat(TOKENS).containsOnly("Bearer " + ACCESS);
    JsonNode sent = last(lead);
    assertThat(sent.get("status").asText()).isEqualTo("ACCEPTED");
    assertThat(sent.get("actorName").asText()).isNotBlank();

    String wamid = "wamid.OUT" + SENT.get();
    arrive(status(wamid, null, "read", 0));
    assertThat(last(lead).get("status").asText()).isEqualTo("READ");
    arrive(status(wamid, null, "sent", 0));
    arrive(status(wamid, null, "delivered", 0));
    arrive(status(wamid, null, "failed", 131026));
    assertThat(last(lead).get("status").asText()).isEqualTo("READ");
    assertThat(last(lead).has("deliveredAt")).isTrue();
    assertThat(states()).containsOnly("PROCESSED");
  }

  // ------------------------------------------------------------------ written on the phone
  // (ADR-165)

  @Test
  @DisplayName("what staff write on the phone stands on the customer's lead, with its ticks")
  void writtenOnThePhone() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "Is it still there?", now().minusSeconds(60)));
    ObjectNode call = onThePhone("wamid.P1", ROBIN, "GB.1", "Yes, come and see it", now());
    arrive(call);
    ((ObjectNode) call.get("entry").get(0)).put("id", "2");
    arrive(call);

    assertThat(texts(exec, lead)).containsExactly("Is it still there?", "Yes, come and see it");
    JsonNode written = last(lead);
    assertThat(written.get("direction").asText()).isEqualTo("OUTBOUND");
    assertThat(written.get("actorName").asText()).isEqualTo("From the phone");
    assertThat(written.get("status").asText()).isEqualTo("SENT");
    JsonNode inbox = json(exec.getRaw(CRM + "/inbox?channel=WHATSAPP")).get(0);
    assertThat(inbox.get("actorName").asText()).isEqualTo("From the phone");
    assertThat(inbox.get("unread").asInt()).as("nobody opened the chat here").isEqualTo(1);

    arrive(status("wamid.P1", null, "read", 0));
    assertThat(last(lead).get("status").asText()).isEqualTo("READ");
    assertThat(ASKED).as("Cargem sends nothing for it").isEmpty();
    assertThat(count("leads")).isEqualTo(1);
    assertThat(states()).containsOnly("PROCESSED");
  }

  @Test
  @DisplayName("a status that comes ahead of its message is looked at once more, and only once")
  void statusAhead() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(status("wamid.P1", null, "delivered", 0));
    arrive(status("wamid.UNKNOWN", null, "delivered", 0));
    arrive(onThePhone("wamid.P1", ROBIN, "GB.1", "Hello Robin", now()));
    assertThat(last(lead).get("status").asText()).isEqualTo("SENT");
    assertThat(states()).containsExactlyInAnyOrder("RECEIVED", "RECEIVED", "PROCESSED");

    jdbc.update("UPDATE whatsapp_webhook_events SET next_attempt_at = now()");
    processor.run();

    assertThat(last(lead).get("status").asText()).isEqualTo("DELIVERED");
    assertThat(states()).containsOnly("PROCESSED");
  }

  @Test
  @DisplayName("writing to somebody Cargem does not know opens no lead; their answer does")
  void strangerOnThePhone() throws Exception {
    arrive(onThePhone("wamid.P1", ROBIN, "GB.1", "The parts are here", now().minusSeconds(60)));
    assertThat(count("leads")).isZero();
    assertThat(count("customers")).isZero();
    assertThat(json(manager.getRaw(CRM + "/whatsapp/waiting"))).isEmpty();
    assertThat(states()).containsOnly("PROCESSED");

    arrive(text("wamid.1", ROBIN, "GB.1", "Thanks. And a car?", now()));

    assertThat(count("customers")).isEqualTo(1);
    assertThat(texts(manager, onlyLead()))
        .containsExactly("The parts are here", "Thanks. And a car?");
    assertThat(count("lead_messages WHERE lead_id IS NULL")).isZero();
  }

  @Test
  @DisplayName("a lead made after staff wrote on the phone shows what they wrote, and can answer")
  void leadMadeAfterwards() throws Exception {
    arrive(onThePhone("wamid.P1", ROBIN, "GB.1", "You called us", now()));
    String lead = lead(exec, "07700900123", "Robin");
    assertThat(texts(exec, lead)).containsExactly("You called us");
    assertThat(chat(exec, lead).has("blocked")).isFalse();
    // Two customers with the number: nothing says yet whose it was.
    String second = lead(exec, "07700900456", "Alex");
    jdbc.update("UPDATE customers SET mobile = '+447700900123' WHERE first_name = 'Alex'");
    assertThat(texts(exec, lead)).isEmpty();

    assertThat(template(exec, lead, List.of("Robin", "Jo")).getStatusCode().value()).isEqualTo(201);

    assertThat(texts(exec, lead)).hasSize(2).startsWith("You called us");
    assertThat(texts(exec, second)).isEmpty();
    assertThat(count("lead_messages WHERE lead_id IS NULL")).isZero();
  }

  @Test
  @DisplayName("a number two customers share waits for a manager also when staff wrote first")
  void sharedNumberOnThePhone() throws Exception {
    String mine = lead(exec, "07700900123", "Robin");
    lead(other, "07700900777", "Sam");
    jdbc.update("UPDATE customers SET mobile = '+447700900123' WHERE first_name = 'Sam'");
    arrive(onThePhone("wamid.P1", ROBIN, "GB.1", "Hello", now()));
    JsonNode held = json(manager.getRaw(CRM + "/whatsapp/waiting")).get(0);
    assertThat(held.get("reason").asText()).isEqualTo("AMBIGUOUS");
    assertThat(held.at("/messages/0/actorName").asText()).isEqualTo("From the phone");
    json(
        manager.post(
            CRM + "/whatsapp/chats/" + held.get("conversationId").asText() + "/match",
            Map.of("leadPublicId", mine)));
    assertThat(texts(exec, mine)).containsExactly("Hello");
  }

  @Test
  @DisplayName("staff who write to a customer of long ago open no lead, and bring none back")
  void closedLongAgo() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    lost(90);

    arrive(onThePhone("wamid.P1", ROBIN, "GB.1", "Time for your MOT", now()));

    assertThat(count("leads")).isEqualTo(1);
    assertThat(texts(manager, lead)).containsExactly("Time for your MOT");
    arrive(text("wamid.1", ROBIN, "GB.1", "I want another car", now()));
    assertThat(count("leads")).as("a customer who writes does").isEqualTo(2);
  }

  @Test
  @DisplayName("a photo sent from the phone is kept like a customer's")
  void photoFromThePhone() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    FILES.put("31", photo());
    arrive(
        asKind(
            onThePhone("wamid.P1", ROBIN, "GB.1", "x", now()),
            "image",
            "{\"id\":\"31\",\"mime_type\":\"image/jpeg\",\"caption\":\"The Golf\"}"));
    assertThat(processor.fetchFiles()).isEqualTo(1);
    JsonNode message = last(lead);
    assertThat(message.get("text").asText()).isEqualTo("[Photo] The Golf");
    assertThat(message.at("/file/state").asText()).isEqualTo("SAVED");
    assertThat(
            exec.getRaw(CRM + "/whatsapp/messages/" + message.get("id").asLong() + "/file")
                .getStatusCode()
                .value())
        .isEqualTo(200);
    arrive(asKind(onThePhone("wamid.P2", ROBIN, "GB.1", "x", now()), "order", "{}"));
    assertThat(last(lead).get("text").asText()).contains("It is in WhatsApp on the phone");
  }

  @Test
  @DisplayName("a changed or deleted message is told, and the one before it stays")
  void changedAndDeleted() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    Instant yesterday = now().minus(Duration.ofHours(25));
    arrive(text("wamid.1", ROBIN, "GB.1", "I pay 9000", yesterday));
    arrive(onThePhone("wamid.P1", ROBIN, "GB.1", "At ten?", yesterday.plusSeconds(1)));
    String to =
        "{\"original_message_id\":\"%s\",\"message\":{\"type\":\"text\",\"text\":{\"body\":\"%s\"}}}";
    arrive(
        asKind(
            text("wamid.2", ROBIN, "GB.1", "x", yesterday.plusSeconds(2)),
            "edit",
            to.formatted("wamid.1", "I pay 8000")));
    arrive(
        asKind(
            onThePhone("wamid.P2", ROBIN, "GB.1", "x", yesterday.plusSeconds(3)),
            "edit",
            to.formatted("wamid.P1", "At eleven?")));
    String gone = "{\"original_message_id\":\"%s\"}";
    arrive(asKind(text("wamid.3", ROBIN, "GB.1", "x", now()), "revoke", gone.formatted("wamid.1")));
    arrive(
        asKind(
            onThePhone("wamid.P3", ROBIN, "GB.1", "x", now().plusSeconds(1)),
            "revoke",
            gone.formatted("wamid.P1")));
    arrive(
        asKind(
            text("wamid.4", ROBIN, "GB.1", "x", now()), "revoke", gone.formatted("wamid.NEVER")));

    assertThat(texts(exec, lead))
        .containsExactly(
            "I pay 9000",
            "At ten?",
            "[Changed a message] I pay 8000",
            "[Changed a message] At eleven?",
            "[Deleted a message] I pay 9000",
            "[Deleted a message] At ten?");
    assertThat(chat(exec, lead).has("textUntil")).as("taking back is not writing").isFalse();
    assertThat(states()).containsOnly("PROCESSED");
  }

  @Test
  @DisplayName("what was written on the phone before this version is shown after the update")
  void writtenBeforeTheUpdate() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.0", ROBIN, "GB.1", "Before", now()));
    jdbc.update("UPDATE whatsapp_webhook_events SET received_at = now() - interval '1 day'");
    deliver(status("wamid.P1", null, "delivered", 0));
    deliver(onThePhone("wamid.P1", ROBIN, "GB.1", "Written before", now()));
    // The version before this one saved both calls and passed them over.
    jdbc.update("UPDATE whatsapp_webhook_events SET state = 'PROCESSED', processed_at = now()");

    jdbc.execute(
        new String(
            getClass()
                .getResourceAsStream("/db/migration/V22_74__whatsapp_written_on_the_phone.sql")
                .readAllBytes(),
            StandardCharsets.UTF_8));

    assertThat(states()).containsExactlyInAnyOrder("PROCESSED", "RECEIVED", "RECEIVED");
    processor.run();
    jdbc.update("UPDATE whatsapp_webhook_events SET next_attempt_at = now()");
    processor.run();
    assertThat(texts(exec, lead)).containsExactly("Before", "Written before");
    assertThat(last(lead).get("status").asText()).isEqualTo("DELIVERED");
  }

  @Test
  @DisplayName("a broken connection is not confirmed and not sent again; Meta's status settles it")
  void unconfirmed() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "Hi", now()));
    breakOff = true;
    UUID ref = UUID.randomUUID();
    exec.post(CRM + "/leads/" + lead + "/whatsapp", Map.of("clientRef", ref, "text", "Hello"));
    assertThat(last(lead).get("status").asText()).isEqualTo("UNCONFIRMED");

    arrive(status("wamid.LATE", ref.toString(), "delivered", 0));

    assertThat(last(lead).get("status").asText()).isEqualTo("DELIVERED");
  }

  @Test
  @DisplayName("two people who answer in one chat at once both do, under their own names")
  void twoAnswer() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "Hi", now()));
    jdbc.update(
        "UPDATE users SET first_name = 'Morgan' WHERE email = ?", "wc.mgr" + run + "@example.test");
    var mine = CompletableFuture.supplyAsync(() -> send(exec, lead, "From the salesperson"));
    var theirs = CompletableFuture.supplyAsync(() -> send(manager, lead, "From the manager"));
    assertThat(mine.get().getStatusCode().value()).isEqualTo(201);
    assertThat(theirs.get().getStatusCode().value()).isEqualTo(201);

    assertThat(ASKED).hasSize(2);
    Map<String, String> names = new HashMap<>();
    chat(exec, lead)
        .get("messages")
        .forEach(m -> names.put(m.get("text").asText(), m.path("actorName").asText()));
    assertThat(names).hasSize(3).containsEntry("From the salesperson", "Test User");
    assertThat(names.get("From the manager")).isEqualTo("Morgan User");
  }

  @Test
  @DisplayName("what a restart cut off is settled once: nothing is sent again, nothing is lost")
  void restart() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "Hi", now()));
    send(exec, lead, "Hello");
    // As the server leaves it when it stops while Meta is being asked.
    jdbc.update(
        "UPDATE lead_messages SET send_status = 'QUEUED', occurred_at = now() - interval '3 minutes'"
            + " WHERE body = 'Hello'");
    ObjectNode second = text("wamid.2", ROBIN, "GB.1", "Are you there?", now());
    deliver(second);
    deliver(second);
    deliver(text("wamid.3", ROBIN, "GB.1", "I can come today", now()));

    processor.run();
    processor.run();

    assertThat(ASKED).as("sent once, before").hasSize(1);
    assertThat(texts(exec, lead))
        .containsExactlyInAnyOrder("Hi", "Hello", "Are you there?", "I can come today");
    assertThat(
            jdbc.queryForObject(
                "SELECT send_status FROM lead_messages WHERE body = 'Hello'", String.class))
        .isEqualTo("UNCONFIRMED");
  }

  @Test
  @DisplayName("Meta's refusals are explained in our words; 'too fast' is tried again")
  void refusals() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "Hi", now()));
    errorCode = 190;
    errorsLeft = 1;
    send(exec, lead, "One");
    JsonNode refused = last(lead);
    assertThat(refused.get("status").asText()).isEqualTo("FAILED");
    assertThat(refused.get("failureReason").asText())
        .contains("Tell an administrator")
        .doesNotContain("Meta's words");

    errorCode = 130429;
    errorsLeft = 1;
    send(exec, lead, "Two");
    assertThat(last(lead).get("status").asText()).isEqualTo("ACCEPTED");
  }

  @Test
  @DisplayName(
      "a message that fails later is told to its sender, a refused token to administrators")
  void told() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "Hi", now()));
    send(exec, lead, "Hello");
    arrive(status("wamid.OUT" + SENT.get(), null, "failed", 131026));
    String unread = CRM + "/whatsapp/unread";
    JsonNode mine = json(exec.getRaw(unread));
    assertThat(mine.at("/notDelivered/0/person").asText()).isEqualTo("Robin");
    assertThat(mine.at("/notDelivered/0/reason").asText()).contains("could not deliver");
    assertThat(json(manager.getRaw(unread)).get("notDelivered")).isEmpty();

    HttpSession admin = as("wc.admin" + run + "@example.test", "SYSTEM_ADMIN");
    assertThat(json(admin.getRaw(unread)).has("accessRefusedAt")).isFalse();
    errorCode = 190;
    errorsLeft = 1;
    send(exec, lead, "One");
    assertThat(json(admin.getRaw(unread)).has("accessRefusedAt")).isTrue();
    assertThat(json(exec.getRaw(unread)).has("accessRefusedAt")).isFalse();
    send(exec, lead, "Two");
    assertThat(json(admin.getRaw(unread)).has("accessRefusedAt")).isFalse();
  }

  @Test
  @DisplayName("after 24 hours, or before the customer ever wrote, only a template may be sent")
  void window() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    assertThat(chat(exec, lead).has("textUntil")).isFalse();
    assertThat(send(exec, lead, "Hello").getStatusCode().value()).isEqualTo(422);

    JsonNode templates = json(exec.getRaw(CRM + "/whatsapp/templates"));
    assertThat(templates).hasSize(1);
    assertThat(templates.get(0).get("placeholders")).hasSize(2);
    assertThat(template(exec, lead, List.of("Robin")).getStatusCode().value()).isEqualTo(422);
    ResponseEntity<String> sent = template(exec, lead, List.of("Robin", "Jo\nat the desk"));
    assertThat(sent.getStatusCode().value()).as(sent.getBody()).isEqualTo(201);
    assertThat(json(sent).get("text").asText())
        .isEqualTo("Hello Robin, it's Jo at the desk at Cargem.\n\nCargem");
    JsonNode asked = ASKED.get(0).get("template");
    assertThat(asked.get("name").asText()).isEqualTo("enquiry_reply");
    assertThat(asked.at("/components/0/parameters/1/text").asText()).isEqualTo("Jo at the desk");

    arrive(text("wamid.1", ROBIN, "GB.1", "Old", now().minus(25, ChronoUnit.HOURS)));
    assertThat(send(exec, lead, "Hello").getStatusCode().value()).isEqualTo(422);
    arrive(text("wamid.2", ROBIN, "GB.1", "New", now().minus(23, ChronoUnit.HOURS)));
    assertThat(send(exec, lead, "Hello").getStatusCode().value()).isEqualTo(201);
    assertThat(count("whatsapp_conversations")).isEqualTo(1);
  }

  @Test
  @DisplayName("a do-not-contact lead and another customer's chat are refused")
  void refusedLeads() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "Hi", now()));
    // The same number typed on another customer's profile: the chat stays Robin's.
    String wrong = lead(exec, "07700900777", "Sam");
    jdbc.update("UPDATE customers SET mobile = '07700900123' WHERE first_name = 'Sam'");
    assertThat(chat(exec, wrong).get("messages")).isEmpty();
    assertThat(chat(exec, wrong).get("blocked").asText()).contains("another customer");
    assertThat(send(exec, wrong, "Hello").getStatusCode().value()).isEqualTo(422);

    jdbc.update("UPDATE leads SET do_not_contact = true WHERE public_id = ?::uuid", lead);
    assertThat(send(exec, lead, "Hello").getStatusCode().value()).isEqualTo(422);
    assertThat(ASKED).isEmpty();
  }

  @Test
  @DisplayName("after a wrong number is corrected, the next message goes to the right one")
  void correctedNumber() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    template(exec, lead, List.of("Robin", "Jo"));
    jdbc.update("UPDATE customers SET phone = '+447700900321', mobile = '+447700900321'");
    assertThat(chat(exec, lead).get("phone").asText()).isEqualTo("+447700900321");
    template(exec, lead, List.of("Robin", "Jo"));
    assertThat(ASKED.get(0).get("to").asText()).isEqualTo(ROBIN);
    assertThat(ASKED.get(1).get("to").asText()).isEqualTo("447700900321");

    // Whoever has the wrong number answers after all: not Robin.
    arrive(text("wamid.1", ROBIN, "GB.5", "Who is this?", now()));
    assertThat(texts(exec, lead)).doesNotContain("Who is this?").hasSize(2);
    assertThat(count("customers")).isEqualTo(2);
    arrive(text("wamid.2", "447700900321", "GB.1", "Robin here", now()));
    assertThat(texts(exec, lead)).contains("Robin here").hasSize(3);
  }

  @Test
  @DisplayName("an answer goes to whoever wrote, also from a number the profile no longer has")
  void answersWhoWrote() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "Hi", now()));
    jdbc.update("UPDATE customers SET phone = '+447700900321', mobile = '+447700900321'");
    send(exec, lead, "Hello");
    assertThat(ASKED.get(0).get("to").asText()).isEqualTo(ROBIN);

    jdbc.update("UPDATE whatsapp_conversations SET last_inbound_at = now() - interval '2 days'");
    assertThat(chat(exec, lead).get("phone").asText()).isEqualTo("+447700900321");
    // A manager's word counts for more than the number on the profile.
    jdbc.update("UPDATE whatsapp_conversations SET matched_by = (SELECT min(id) FROM users)");
    assertThat(chat(exec, lead).get("phone").asText()).isEqualTo("+447700900123");
  }

  // ------------------------------------------------------------------ who may see what

  @Test
  @DisplayName("a chat is opened by the lead's owner and managers only, and follows the lead")
  void access() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "Hi", now()));
    String url = CRM + "/leads/" + lead + "/whatsapp";
    Map<String, Object> body = Map.of("clientRef", UUID.randomUUID(), "text", "Hello");

    assertThat(exec.getRaw(url).getStatusCode().value()).isEqualTo(200);
    assertThat(manager.getRaw(url).getStatusCode().value()).isEqualTo(200);
    assertThat(other.getRaw(url).getStatusCode().value()).isEqualTo(404);
    assertThat(other.post(url, body).getStatusCode().value()).isEqualTo(404);
    assertThat(other.post(url + "/read", null).getStatusCode().value()).isEqualTo(404);
    assertThat(other.post(url + "/new-lead", null).getStatusCode().value()).isEqualTo(404);
    HttpSession reception = as("wc.rec" + run + "@example.test", "RECEPTIONIST");
    for (String path :
        List.of(
            url,
            CRM + "/whatsapp/unread",
            CRM + "/whatsapp/waiting",
            CRM + "/whatsapp/templates")) {
      assertThat(reception.getRaw(path).getStatusCode().value()).isEqualTo(403);
      assertThat(asAnonymous().getRaw(path).getStatusCode().value()).isIn(401, 403);
    }
    SecondDealership.Ids away = dealerships.create();
    String email = "wc.away" + run + "@example.test";
    users.createActiveIn(away.id(), email, "SYSTEM_ADMIN");
    HttpSession outsider = asAnonymous();
    outsider.login(email, TestUserFactory.PASSWORD);
    assertThat(outsider.getRaw(url).getStatusCode().value()).isEqualTo(404);
    assertThat(json(outsider.getRaw(CRM + "/whatsapp/templates"))).isEmpty();

    jdbc.update(
        "UPDATE leads SET assigned_user_id = (SELECT id FROM users WHERE email = ?)",
        "wc.other" + run + "@example.test");
    assertThat(exec.getRaw(url).getStatusCode().value()).isEqualTo(404);
    assertThat(texts(other, lead)).containsExactly("Hi");
  }

  @Test
  @DisplayName("every role gets from every address what the plan gives it, and nothing else")
  void everyRole() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    FILES.put("11", photo());
    kind("image", "{\"id\":\"11\",\"mime_type\":\"image/jpeg\"}");
    processor.fetchFiles();
    String chat = CRM + "/leads/" + lead + "/whatsapp";
    String file =
        CRM + "/whatsapp/messages/" + chat(exec, lead).at("/messages/0/id").asLong() + "/file";
    String match =
        CRM
            + "/whatsapp/chats/"
            + jdbc.queryForObject(
                "SELECT public_id::text FROM whatsapp_conversations", String.class)
            + "/match";
    String page = "/api/v1/integrations/whatsapp";

    List<String> roles = jdbc.queryForList("SELECT DISTINCT code FROM roles", String.class);
    assertThat(roles).hasSizeGreaterThan(10);
    for (String role : roles) {
      HttpSession who = as("wc.r" + roles.indexOf(role) + "x" + run + "@example.test", role);
      // On a chat of somebody else's lead: a manager, a salesperson, anybody else.
      int as =
          List.of("SYSTEM_ADMIN", "SALES_MANAGER", "SALES_CONTROLLER").contains(role)
              ? 0
              : "SALES_EXECUTIVE".equals(role) ? 1 : 2;
      Map<String, Integer> got = new java.util.TreeMap<>();
      Map<String, Integer> planned = new java.util.TreeMap<>();
      got.put("chat", who.getRaw(chat).getStatusCode().value());
      planned.put("chat", List.of(200, 404, 403).get(as));
      got.put("send", send(who, lead, "Hello").getStatusCode().value());
      planned.put("send", List.of(201, 404, 403).get(as));
      got.put("read", who.post(chat + "/read", null).getStatusCode().value());
      planned.put("read", List.of(204, 404, 403).get(as));
      got.put("new lead", who.post(chat + "/new-lead", null).getStatusCode().value());
      planned.put("new lead", List.of(422, 404, 403).get(as));
      got.put("file", who.getRaw(file).getStatusCode().value());
      planned.put("file", List.of(200, 404, 403).get(as));
      got.put("unread", who.getRaw(CRM + "/whatsapp/unread").getStatusCode().value());
      planned.put("unread", List.of(200, 200, 403).get(as));
      got.put("templates", who.getRaw(CRM + "/whatsapp/templates").getStatusCode().value());
      planned.put("templates", List.of(200, 200, 403).get(as));
      got.put("waiting", who.getRaw(CRM + "/whatsapp/waiting").getStatusCode().value());
      planned.put("waiting", List.of(200, 403, 403).get(as));
      got.put("match", who.post(match, Map.of("leadPublicId", lead)).getStatusCode().value());
      planned.put("match", List.of(200, 403, 403).get(as));
      int settings = "SYSTEM_ADMIN".equals(role) ? 200 : 403;
      got.put("status", who.getRaw(page + "/status").getStatusCode().value());
      got.put("number", who.getRaw(page + "/number").getStatusCode().value());
      got.put(
          "connect",
          who.post(page + "/number/connect", Map.of("pin", "123456")).getStatusCode().value());
      planned.putAll(Map.of("status", settings, "number", settings, "connect", settings));
      assertThat(got).as(role).isEqualTo(planned);
    }
  }

  @Test
  @DisplayName("unread counts are each person's own; only the owner's reading shows the customer")
  void unread() throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "One", now()));
    arrive(text("wamid.2", ROBIN, "GB.1", "Two", now()));
    JsonNode mine = json(exec.getRaw(CRM + "/whatsapp/unread"));
    assertThat(mine.get("chats").asInt()).isEqualTo(1);
    assertThat(mine.at("/latest/0/unread").asInt()).isEqualTo(2);
    assertThat(mine.at("/latest/0/snippet").asText()).isEqualTo("Two");
    assertThat(json(other.getRaw(CRM + "/whatsapp/unread")).get("chats").asInt()).isZero();
    assertThat(json(exec.getRaw(CRM + "/inbox?channel=WHATSAPP")).at("/0/unread").asInt())
        .isEqualTo(2);

    String read = CRM + "/leads/" + lead + "/whatsapp/read";
    assertThat(manager.post(read, null).getStatusCode().value()).isEqualTo(204);
    assertThat(ASKED).isEmpty();
    assertThat(json(exec.getRaw(CRM + "/whatsapp/unread")).get("chats").asInt()).isEqualTo(1);
    exec.post(read, null);
    exec.post(read, null);
    assertThat(json(exec.getRaw(CRM + "/whatsapp/unread")).get("chats").asInt()).isZero();
    assertThat(ASKED).hasSize(1);
    assertThat(ASKED.get(0).get("message_id").asText()).isEqualTo("wamid.2");
  }

  @Test
  @DisplayName("an administrator sees what is missing at Meta and connects the number")
  void connectsTheNumber(CapturedOutput output) throws Exception {
    HttpSession admin = as("wc.admin" + run + "@example.test", "SYSTEM_ADMIN");
    String number = "/api/v1/integrations/whatsapp/number";
    JsonNode before = json(admin.getRaw(number));
    assertThat(before.get("phone").asText()).isEqualTo("+44 7700 900000");
    assertThat(before.get("connected").asBoolean()).isFalse();
    assertThat(before.get("delivering").asBoolean()).as("another app only").isFalse();
    assertThat(before.get("remarks")).hasSize(1);

    assertThat(admin.post(number + "/connect", Map.of("pin", "12345")).getBody())
        .contains("six digits");
    assertThat(ASKED).isEmpty();
    errorCode = 133015;
    errorsLeft = 1;
    assertThat(admin.post(number + "/connect", Map.of("pin", "739215")).getBody())
        .contains("Try again in five minutes");

    JsonNode after = json(admin.post(number + "/connect", Map.of("pin", "739215")));
    assertThat(after.get("connected").asBoolean()).isTrue();
    assertThat(after.get("delivering").asBoolean()).isTrue();
    assertThat(ASKED.get(1).toString())
        .isEqualTo("{\"messaging_product\":\"whatsapp\",\"pin\":\"739215\"}");
    json(admin.post(number + "/connect", Map.of()));
    assertThat(ASKED).as("a connected number is left alone").hasSize(2);

    // Meta approves a new name: customers see it once the number is connected again.
    assertThat(after.has("newName")).as("this account may not ask for it").isFalse();
    nameChange = "{\"new_display_name\":\"Cargem Cars\",\"new_name_status\":\"APPROVED\"}";
    JsonNode named = json(admin.getRaw(number));
    assertThat(named.get("newName").asText()).isEqualTo("Cargem Cars");
    assertThat(named.get("newNameStatus").asText()).isEqualTo("APPROVED");
    assertThat(admin.post(number + "/connect", Map.of("again", true)).getBody())
        .contains("six digits");
    json(admin.post(number + "/connect", Map.of("pin", "482913", "again", true)));
    assertThat(ASKED.subList(2, ASKED.size()))
        .extracting(JsonNode::toString)
        .as("the number's PIN is replaced first: nobody may know the old one")
        .containsExactly(
            "{\"pin\":\"482913\"}", "{\"messaging_product\":\"whatsapp\",\"pin\":\"482913\"}");

    assertThat(manager.getRaw(number).getStatusCode().value()).isEqualTo(403);
    assertThat(manager.post(number + "/connect", Map.of("pin", "739215")).getStatusCode().value())
        .isEqualTo(403);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'WHATSAPP_NUMBER_CONNECTED'",
                Integer.class))
        .isEqualTo(2);
    assertThat(output.getAll()).doesNotContain("739215", "482913");
  }

  @Test
  @DisplayName("a number that is on a phone too is not connected from here, and its PIN is left")
  void numberOnAPhone() throws Exception {
    HttpSession admin = as("wc.admin" + run + "@example.test", "SYSTEM_ADMIN");
    String number = "/api/v1/integrations/whatsapp/number";
    registered = true;
    subscribed = true;
    onPhone = true;
    nameChange = "{\"new_display_name\":\"Cargem Cars\",\"new_name_status\":\"APPROVED\"}";
    JsonNode shared = json(admin.getRaw(number));
    assertThat(shared.get("onPhone").asBoolean()).isTrue();
    assertThat(shared.has("newName")).as("the phone decides on its name").isFalse();
    assertThat(shared.get("phoneMessages").asBoolean()).as("not switched on at Meta").isFalse();
    phoneMessages = ",{\"name\":\"smb_message_echoes\"}";
    assertThat(json(admin.getRaw(number)).get("phoneMessages").asBoolean()).isTrue();
    assertThat(admin.post(number + "/connect", Map.of("pin", "739215", "again", true)).getBody())
        .contains("WhatsApp Business on a phone");
    assertThat(ASKED).isEmpty();
  }

  @Test
  @DisplayName("administrators are told when Meta has cut the number off, until it works again")
  void cutOff() throws Exception {
    String unread = CRM + "/whatsapp/unread";
    HttpSession admin = as("wc.admin" + run + "@example.test", "SYSTEM_ADMIN");
    registered = true;
    api.watchNumber();
    assertThat(json(admin.getRaw(unread)).has("disconnectedAt")).isFalse();

    platform = "NOT_APPLICABLE";
    api.watchNumber();
    String since = json(admin.getRaw(unread)).get("disconnectedAt").asText();
    api.watchNumber();
    assertThat(json(admin.getRaw(unread)).get("disconnectedAt").asText()).isEqualTo(since);
    assertThat(json(exec.getRaw(unread)).has("disconnectedAt")).isFalse();

    platform = "CLOUD_API";
    registered = false;
    api.watchNumber();
    assertThat(json(admin.getRaw(unread)).get("disconnectedAt").asText()).isEqualTo(since);
    registered = true;
    api.watchNumber();
    assertThat(json(admin.getRaw(unread)).has("disconnectedAt")).isFalse();
  }

  @Test
  @DisplayName("the log holds no message, phone number or token")
  void nothingPrivateIsLogged(CapturedOutput output) throws Exception {
    String lead = lead(exec, "07700900123", "Robin");
    arrive(text("wamid.1", ROBIN, "GB.1", "Very private words", now()));
    errorCode = 131026;
    errorsLeft = 1;
    send(exec, lead, "Our private answer");
    assertThat(output.getAll())
        .doesNotContain("Very private words")
        .doesNotContain("Our private answer")
        .doesNotContain("7700900123")
        .doesNotContain(ACCESS);
  }

  // ------------------------------------------------------------------ helpers

  private static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.SECONDS);
  }

  private void kind(String type, String part) throws Exception {
    arrive(asKind(text("wamid." + type, ROBIN, "GB.1", "x", now()), type, part));
  }

  private static JsonNode value(JsonNode call) {
    return call.at("/entry/0/changes/0/value");
  }

  private ObjectNode call() {
    ObjectNode root = mapper.createObjectNode().put("object", "whatsapp_business_account");
    ObjectNode change =
        root.putArray("entry").addObject().put("id", "1").putArray("changes").addObject();
    change
        .put("field", "messages")
        .putObject("value")
        .putObject("metadata")
        .put("phone_number_id", NUMBER);
    return root;
  }

  private ObjectNode text(String id, String phone, String user, String words, Instant at) {
    ObjectNode root = call();
    ObjectNode value = (ObjectNode) value(root);
    ObjectNode contact = value.putArray("contacts").addObject().put("user_id", user);
    contact.putObject("profile").put("name", "Robin Test");
    ObjectNode message = value.putArray("messages").addObject().put("id", id);
    message.put("from_user_id", user).put("type", "text");
    message.put("timestamp", String.valueOf(at.getEpochSecond()));
    message.putObject("text").put("body", words);
    if (phone != null) {
      contact.put("wa_id", phone);
      message.put("from", phone);
    }
    return root;
  }

  /** What Meta sends for a message staff wrote in WhatsApp Business on the phone. */
  private ObjectNode onThePhone(String id, String phone, String user, String words, Instant at) {
    ObjectNode root = call();
    ((ObjectNode) root.at("/entry/0/changes/0")).put("field", "smb_message_echoes");
    ObjectNode value = (ObjectNode) value(root);
    ObjectNode contact = value.putArray("contacts").addObject();
    contact.put("wa_id", phone).put("user_id", user).putObject("profile").put("username", "robin");
    ObjectNode message = value.putArray("message_echoes").addObject().put("id", id);
    message.put("from", "447700900000").put("to", phone).put("to_user_id", user);
    message.put("type", "text").put("timestamp", String.valueOf(at.getEpochSecond()));
    message.putObject("text").put("body", words);
    return root;
  }

  /** The same call, about another kind of message. */
  private ObjectNode asKind(ObjectNode call, String type, String part) throws Exception {
    JsonNode value = value(call);
    JsonNode list = value.has("messages") ? value.get("messages") : value.get("message_echoes");
    ObjectNode message = (ObjectNode) list.get(0);
    message.remove("text");
    message.put("type", type).set(type, mapper.readTree(part));
    return call;
  }

  private ObjectNode status(String id, String ref, String status, int error) {
    ObjectNode root = call();
    ObjectNode s = ((ObjectNode) value(root)).putArray("statuses").addObject();
    s.put("id", id).put("status", status).put("timestamp", "" + now().getEpochSecond());
    if (ref != null) {
      s.put("biz_opaque_callback_data", ref);
    }
    if (error > 0) {
      s.putArray("errors").addObject().put("code", error);
    }
    return root;
  }

  private void arrive(JsonNode call) throws Exception {
    deliver(call);
    processor.run();
  }

  /** Meta's call, saved and not handled yet. */
  private void deliver(JsonNode call) throws Exception {
    String body = call.toString();
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    headers.set("X-Hub-Signature-256", WhatsAppWebhookTest.sign(body, SECRET));
    assertThat(
            rest.exchange(
                    "/api/v1/webhooks/whatsapp",
                    HttpMethod.POST,
                    new HttpEntity<>(body.getBytes(StandardCharsets.UTF_8), headers),
                    String.class)
                .getStatusCode()
                .value())
        .isEqualTo(200);
  }

  private String lead(HttpSession who, String phone, String name) throws Exception {
    return json(who.post(
            CRM + "/leads", Map.of("phone", phone, "sourceCode", "WEBSITE", "firstName", name)))
        .get("publicId")
        .asText();
  }

  /** Every lead there is was lost so many days ago. */
  private void lost(int daysAgo) {
    jdbc.update(
        "UPDATE leads SET lost_at = now() - make_interval(days => ?),"
            + " lost_reason_id = (SELECT id FROM lost_reasons WHERE dealership_id = leads.dealership_id"
            + "   ORDER BY id LIMIT 1)",
        daysAgo);
  }

  private void hide(String lead) throws Exception {
    json(manager.post(CRM + "/leads/" + lead + "/board-visibility", Map.of("hidden", true)));
  }

  private long backInTheBell(HttpSession who) throws Exception {
    return json(who.getRaw(CRM + "/activities?status=OPEN&to=" + now().plusSeconds(172_800)))
        .findValuesAsText("subject")
        .stream()
        .filter("Back on the board: the customer got in touch again"::equals)
        .count();
  }

  private JsonNode json(ResponseEntity<String> answer) throws Exception {
    assertThat(answer.getStatusCode().is2xxSuccessful()).as(answer.getBody()).isTrue();
    return mapper.readTree(answer.getBody());
  }

  private JsonNode chat(HttpSession who, String lead) throws Exception {
    return json(who.getRaw(CRM + "/leads/" + lead + "/whatsapp"));
  }

  private List<String> texts(HttpSession who, String lead) throws Exception {
    List<String> texts = new ArrayList<>();
    chat(who, lead).get("messages").forEach(m -> texts.add(m.get("text").asText()));
    return texts;
  }

  private JsonNode last(String lead) throws Exception {
    JsonNode messages = chat(manager, lead).get("messages");
    return messages.get(messages.size() - 1);
  }

  private ResponseEntity<String> send(HttpSession who, String lead, String text) {
    return who.post(
        CRM + "/leads/" + lead + "/whatsapp", Map.of("clientRef", UUID.randomUUID(), "text", text));
  }

  private ResponseEntity<String> template(HttpSession who, String lead, List<String> values) {
    Map<String, Object> body = new HashMap<>();
    body.put("clientRef", UUID.randomUUID());
    body.put("templateName", "enquiry_reply");
    body.put("templateLanguage", "en_GB");
    body.put("values", values);
    return who.post(CRM + "/leads/" + lead + "/whatsapp", body);
  }

  private int count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
  }

  private List<String> states() {
    return jdbc.queryForList("SELECT state FROM whatsapp_webhook_events", String.class);
  }

  private String onlyLead() {
    return jdbc.queryForObject("SELECT public_id::text FROM leads", String.class);
  }
}
