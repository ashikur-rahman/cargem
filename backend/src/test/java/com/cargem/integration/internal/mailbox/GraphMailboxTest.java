package com.cargem.integration.internal.mailbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.Period;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ADR-102: the Graph reader reads one mailbox, read-only, and never leaks its secret. */
class GraphMailboxTest {

  private FakeGraph fake;
  private GraphMailbox graph;

  @BeforeEach
  void start() throws Exception {
    fake = new FakeGraph();
    graph = new GraphMailbox(settings(FakeGraph.SECRET), new ObjectMapper(), Clock.systemUTC());
  }

  @AfterEach
  void stop() {
    assertThat(fake.failures).isEmpty();
    fake.close();
  }

  private M365Settings settings(String secret) {
    return new M365Settings(
        "Sales@Cargem.example",
        "tenant-1",
        "client-1",
        secret,
        true,
        "inbox",
        Duration.ofMinutes(10),
        Period.ofDays(1),
        "CARGEM",
        fake.base() + "/graph/",
        fake.base() + "/login",
        200,
        false,
        "",
        "");
  }

  @Test
  @DisplayName("lists across pages, oldest first, then downloads the original")
  void listsAndDownloads() {
    Instant t = Instant.parse("2026-12-15T10:00:00Z");
    fake.add("m1", "Message-ID: <a@x>\r\n\r\nhello", t);
    fake.add("m2", "Message-ID: <b@x>\r\n\r\nhello", t.plusSeconds(60));
    fake.add("m3", "Message-ID: <c@x>\r\n\r\nhello", t.plusSeconds(120));

    var found = graph.receivedSince(t.minusSeconds(1), 10);

    assertThat(found).extracting(MailboxSource.Summary::id).containsExactly("m1", "m2", "m3");
    assertThat(found.get(0).internetMessageId()).isEqualTo("<a@x>");
    assertThat(new String(graph.original("m2", 1000), StandardCharsets.ISO_8859_1))
        .contains("<b@x>");
  }

  @Test
  @DisplayName("every request names the configured mailbox only, and only reads")
  void onlyTheConfiguredMailbox() {
    fake.add("m1", "Message-ID: <a@x>\r\n\r\nhello", Instant.parse("2026-12-15T10:00:00Z"));
    graph.receivedSince(Instant.EPOCH, 10);
    graph.original("m1", 1000);

    assertThat(fake.requests)
        .filteredOn(r -> r.startsWith("GET "))
        .allMatch(r -> r.startsWith("GET /graph/users/sales%40cargem.example/"));
    assertThat(fake.requests)
        .filteredOn(r -> !r.startsWith("GET "))
        .allMatch(r -> r.equals("POST /login/tenant-1/oauth2/v2.0/token"));
  }

  @Test
  @DisplayName("stops at the limit, and refuses a message over the size cap")
  void limits() {
    Instant t = Instant.parse("2026-12-15T10:00:00Z");
    for (int i = 0; i < 5; i++) {
      fake.add("m" + i, "Message-ID: <" + i + "@x>\r\n\r\nhello", t.plusSeconds(i));
    }
    assertThat(graph.receivedSince(t, 3)).hasSize(3);
    assertThatThrownBy(() -> graph.original("m1", 5)).isInstanceOf(MailboxSource.TooLarge.class);
  }

  @Test
  @DisplayName("a refused sign-in or a refused mailbox gives a readable reason without the secret")
  void failuresAreReadableAndSecretFree() {
    var wrong = new GraphMailbox(settings("wrong-secret"), new ObjectMapper(), Clock.systemUTC());
    assertThatThrownBy(() -> wrong.receivedSince(Instant.EPOCH, 10))
        .isInstanceOf(MailboxSource.MailboxException.class)
        .hasMessageContaining("invalid_client")
        .hasMessageContaining("secret's Value")
        .hasMessageNotContaining("wrong-secret");

    fake.listStatus = 403;
    assertThatThrownBy(() -> graph.receivedSince(Instant.EPOCH, 10))
        .isInstanceOf(MailboxSource.MailboxException.class)
        .hasMessageContaining("403, ErrorAccessDenied")
        .hasMessageNotContaining(FakeGraph.SECRET);
  }

  @Test
  @DisplayName("a message that cannot be fetched is told apart from a refusal of the whole mailbox")
  void oneMessageUnavailable() {
    fake.add("m1", "Message-ID: <a@x>\r\n\r\nhello", Instant.parse("2026-12-15T10:00:00Z"));
    for (int status : new int[] {400, 404, 500, 504}) {
      fake.refused.put("m1", status);
      assertThatThrownBy(() -> graph.original("m1", 1000))
          .as("%d", status)
          .isInstanceOf(MailboxSource.Unavailable.class);
    }
    for (int status : new int[] {401, 403, 429}) {
      fake.refused.put("m1", status);
      assertThatThrownBy(() -> graph.original("m1", 1000))
          .as("%d", status)
          .isInstanceOf(MailboxSource.MailboxException.class);
    }
  }

  @Test
  @DisplayName("a download that stops halfway ends after a while, and the next message is read")
  void stalledDownloadEnds() {
    Instant t = Instant.parse("2026-12-15T10:00:00Z");
    fake.add("m1", "Message-ID: <a@x>\r\n\r\nhello", t);
    fake.add("m2", "Message-ID: <b@x>\r\n\r\nhello", t);
    fake.stalled = "m1";
    var hasty =
        new GraphMailbox(
            settings(FakeGraph.SECRET),
            new ObjectMapper(),
            Clock.systemUTC(),
            Duration.ofMillis(300));

    assertTimeoutPreemptively(
        Duration.ofSeconds(10),
        () -> {
          assertThatThrownBy(() -> hasty.original("m1", 1000))
              .isInstanceOf(MailboxSource.Unavailable.class);
          assertThat(hasty.original("m2", 1000)).isNotEmpty();
        });
  }

  @Test
  @DisplayName("the settings never print the secret")
  void settingsHideTheSecret() {
    assertThat(settings(FakeGraph.SECRET).toString()).doesNotContain(FakeGraph.SECRET);
    assertThat(settings(FakeGraph.SECRET).configured()).isTrue();
    assertThat(settings("").missing()).containsExactly("M365_CLIENT_SECRET");
  }
}
