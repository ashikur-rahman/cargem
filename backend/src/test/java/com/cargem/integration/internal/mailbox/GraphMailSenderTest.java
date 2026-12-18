package com.cargem.integration.internal.mailbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Period;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ADR-129: email goes out as the person's own Microsoft 365 mailbox, or the shared one. */
class GraphMailSenderTest {

  private HttpServer server;
  private final List<String> paths = Collections.synchronizedList(new ArrayList<>());
  private final List<String> bodies = Collections.synchronizedList(new ArrayList<>());
  private volatile int sendStatus = 202;
  private final ObjectMapper json = new ObjectMapper();

  @BeforeEach
  void start() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/login", ex -> reply(ex, 200, "{\"access_token\":\"tok-1\",\"expires_in\":3600}"));
    server.createContext(
        "/graph",
        ex -> {
          paths.add(ex.getRequestMethod() + " " + ex.getRequestURI().getRawPath());
          bodies.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          reply(
              ex,
              sendStatus,
              sendStatus == 202 ? "" : "{\"error\":{\"code\":\"ErrorAccessDenied\"}}");
        });
    server.start();
  }

  @AfterEach
  void stop() {
    server.stop(0);
  }

  private static void reply(HttpExchange ex, int status, String body) throws IOException {
    byte[] b = body.getBytes(StandardCharsets.UTF_8);
    ex.sendResponseHeaders(status, b.length == 0 ? -1 : b.length);
    if (b.length > 0) {
      ex.getResponseBody().write(b);
    }
    ex.close();
  }

  private GraphMailSender sender(boolean enabled) {
    String base = "http://127.0.0.1:" + server.getAddress().getPort();
    M365Settings s =
        new M365Settings(
            "sales@cargem.example",
            "tenant-1",
            "client-1",
            "secret",
            true,
            "inbox",
            Duration.ofMinutes(10),
            Period.ofDays(1),
            "CARGEM",
            base + "/graph",
            base + "/login",
            200,
            enabled,
            "",
            "");
    return new GraphMailSender(s, new GraphMailbox(s, json, Clock.systemUTC()), json);
  }

  @Test
  @DisplayName("is off until M365_SEND_ENABLED is set")
  void offByDefault() {
    assertThat(sender(false).enabled()).isFalse();
    assertThat(sender(true).enabled()).isTrue();
  }

  @Test
  @DisplayName("sends as the person's own mailbox of the dealership's domain, kept in Sent Items")
  void sendsAsThePerson() throws Exception {
    GraphMailSender s = sender(true);
    assertThat(s.sendsAs("Jay.Smith@Cargem.example")).isTrue();
    assertThat(s.sendsAs("someone@gmail.com")).isFalse();
    assertThat(s.fallbackSender()).isEqualTo("sales@cargem.example");

    s.send(
        "jay@cargem.example",
        "jay@cargem.example",
        "cust@example.com",
        "Your IDD",
        "t",
        "<p>h</p>");

    assertThat(paths).containsExactly("POST /graph/users/jay%40cargem.example/sendMail");
    JsonNode body = json.readTree(bodies.get(0));
    assertThat(body.at("/message/toRecipients/0/emailAddress/address").asText())
        .isEqualTo("cust@example.com");
    assertThat(body.at("/message/replyTo/0/emailAddress/address").asText())
        .isEqualTo("jay@cargem.example");
    assertThat(body.at("/message/body/contentType").asText()).isEqualTo("HTML");
    assertThat(body.path("saveToSentItems").asBoolean()).isTrue();
  }

  @Test
  @DisplayName("never sends as an address outside the dealership's domain")
  void refusesOtherDomains() {
    assertThatThrownBy(
            () -> sender(true).send("x@gmail.com", "x@gmail.com", "c@example.com", "s", "t", null))
        .isInstanceOf(IllegalStateException.class);
    assertThat(paths).isEmpty();
  }

  @Test
  @DisplayName("a refusal names what to fix, so the lead shows why the email failed")
  void refusalIsExplained() {
    sendStatus = 403;
    assertThatThrownBy(
            () ->
                sender(true)
                    .send(
                        "jay@cargem.example",
                        "jay@cargem.example",
                        "c@example.com",
                        "s",
                        "t",
                        null))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Mail.Send");
  }
}
