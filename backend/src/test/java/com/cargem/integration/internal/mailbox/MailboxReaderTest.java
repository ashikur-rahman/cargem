package com.cargem.integration.internal.mailbox;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * ADR-102 end to end: the Microsoft 365 reader against a fake Graph, through the real ingestion
 * path into leads; the status and "Check now" endpoints, their permissions and dealership scope.
 */
@Tag("integration")
class MailboxReaderTest extends IntegrationTestBase {

  private static final String STATUS = "/api/v1/integrations/email/mailbox";
  private static final String CHECK = "/api/v1/integrations/email/mailbox/check";
  private static final String MOCK = "/api/v1/integrations/email/mock";
  private static final AtomicInteger RUN = new AtomicInteger();
  private static final FakeGraph FAKE;

  static {
    try {
      FAKE = new FakeGraph();
    } catch (java.io.IOException ex) {
      throw new IllegalStateException(ex);
    }
  }

  @DynamicPropertySource
  static void m365(DynamicPropertyRegistry registry) {
    registry.add("cargem.integration.m365.enabled", () -> "true");
    registry.add("cargem.integration.m365.mailbox", () -> "sales@cargem.example");
    registry.add("cargem.integration.m365.tenant-id", () -> "tenant-1");
    registry.add("cargem.integration.m365.client-id", () -> "client-1");
    registry.add("cargem.integration.m365.client-secret", () -> FakeGraph.SECRET);
    registry.add("cargem.integration.m365.graph-base-url", () -> FAKE.base() + "/graph");
    registry.add("cargem.integration.m365.login-base-url", () -> FAKE.base() + "/login");
    registry.add("cargem.integration.m365.backfill", () -> "P1D");
  }

  @AfterAll
  static void stopFake() {
    FAKE.close();
  }

  @Autowired private MailboxReader reader;
  @Autowired private SecondDealership dealerships;

  @BeforeEach
  void reset() {
    dealerships.removeAllButCargem();
    jdbc.execute(
        "TRUNCATE TABLE integration_ingestion, integration_connectors, leads, customers"
            + " RESTART IDENTITY CASCADE");
    FAKE.messages.clear();
    FAKE.requests.clear();
    FAKE.listStatus = 200;
  }

  @AfterEach
  void noFakeErrors() {
    assertThat(FAKE.failures).isEmpty();
    dealerships.removeAllButCargem();
  }

  @Test
  @DisplayName("new messages become leads or review items; the next check downloads nothing again")
  void readsNewMessagesOnce() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    FAKE.add("g-1", fixture("cargurus-web.eml"), now.minusSeconds(300));
    FAKE.add("g-2", fixture("unknown-sender.eml"), now.minusSeconds(200));
    FAKE.add("g-3", fixture("ebay-lead.eml"), now.minusSeconds(100));
    FAKE.add("g-old", fixture("carwow-web.eml"), now.minus(3, ChronoUnit.DAYS));

    var first = reader.check();

    assertThat(first.error()).isNull();
    assertThat(first.added()).isEqualTo(3); // the 3-day-old message is before the backfill
    assertThat(states()).containsExactlyInAnyOrder("IMPORTED", "NEEDS_REVIEW", "IMPORTED");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(2);
    assertThat(FAKE.downloads()).isEqualTo(3);

    var second = reader.check();

    assertThat(second.added()).isZero();
    assertThat(FAKE.downloads()).isEqualTo(3);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM integration_ingestion", Integer.class))
        .isEqualTo(3);
    JsonNode config =
        mapper.readTree(
            jdbc.queryForObject(
                "SELECT config::text FROM integration_connectors WHERE code = 'M365_SALES'",
                String.class));
    assertThat(config.get("mailbox").asText()).isEqualTo("sales@cargem.example");
    assertThat(Instant.parse(config.get("cursor").asText())).isEqualTo(now.minusSeconds(100));
  }

  @Test
  @DisplayName("a message already uploaded by hand is neither downloaded nor made a second lead")
  void respectsManualUploads() throws Exception {
    HttpSession admin = as("m365.admin" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    String eml = fixture("cargurus-web.eml");
    assertThat(
            admin
                .post(
                    MOCK,
                    Map.of(
                        "contentBase64",
                        Base64.getEncoder()
                            .encodeToString(eml.getBytes(StandardCharsets.ISO_8859_1))))
                .getStatusCode()
                .value())
        .isEqualTo(200);
    FAKE.add("g-1", eml, Instant.now().minusSeconds(60));

    var result = reader.check();

    assertThat(result.skipped()).isEqualTo(1);
    assertThat(FAKE.downloads()).isZero();
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(1);
  }

  @Test
  @DisplayName("an email read from the mailbox and then uploaded by hand stays one lead")
  void uploadAfterMailboxIsAReplay() throws Exception {
    String eml = fixture("ebay-lead.eml");
    FAKE.add("g-1", eml, Instant.now().minusSeconds(60));
    assertThat(reader.check().added()).isEqualTo(1);
    HttpSession admin = as("m365.after" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");

    var upload =
        admin.post(
            MOCK,
            Map.of(
                "contentBase64",
                Base64.getEncoder().encodeToString(eml.getBytes(StandardCharsets.ISO_8859_1))));

    assertThat(mapper.readTree(upload.getBody()).get("replayed").asBoolean()).isTrue();
    assertThat(jdbc.queryForObject("SELECT count(*) FROM integration_ingestion", Integer.class))
        .isEqualTo(1);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM lead_source_touches", Integer.class))
        .isEqualTo(1);
  }

  @Test
  @DisplayName("a refusal from Microsoft is recorded on the connector and nothing moves")
  void failureIsVisible() throws Exception {
    FAKE.add("g-1", fixture("cargurus-web.eml"), Instant.now().minusSeconds(60));
    FAKE.listStatus = 403;

    var result = reader.check();

    assertThat(result.error()).contains("403");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM integration_ingestion", Integer.class))
        .isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT last_error FROM integration_connectors WHERE code = 'M365_SALES'",
                String.class))
        .contains("403")
        .doesNotContain(FakeGraph.SECRET);

    FAKE.listStatus = 200;
    assertThat(reader.check().added()).isEqualTo(1);
  }

  @Test
  @DisplayName("status and Check now: admins of this dealership only; audited; never the secret")
  void endpoints() throws Exception {
    int run = RUN.incrementAndGet();
    HttpSession admin = as("m365.cargem" + run + "@example.test", "SYSTEM_ADMIN");
    FAKE.add("g-1", fixture("cargurus-web.eml"), Instant.now().minusSeconds(60));

    var check = admin.post(CHECK, Map.of());
    assertThat(check.getStatusCode().value()).isEqualTo(200);
    JsonNode status = mapper.readTree(check.getBody());
    assertThat(status.get("connected").asBoolean()).isTrue();
    assertThat(status.get("mailbox").asText()).isEqualTo("sales@cargem.example");
    assertThat(status.get("lastCheck").get("added").asInt()).isEqualTo(1);
    assertThat(check.getBody()).doesNotContain(FakeGraph.SECRET).doesNotContain("client-1");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'EMAIL_MAILBOX_CHECKED'",
                Integer.class))
        .isEqualTo(1);

    HttpSession sales = as("m365.sales" + run + "@example.test", "SALES_MANAGER");
    assertThat(sales.getRaw(STATUS).getStatusCode().value()).isEqualTo(403);
    assertThat(sales.post(CHECK, Map.of()).getStatusCode().value()).isEqualTo(403);
    assertThat(asAnonymous().getRaw(STATUS).getStatusCode().value()).isIn(401, 403);
    assertThat(asAnonymous().post(CHECK, Map.of()).getStatusCode().value()).isIn(401, 403);

    // Another dealership's administrator: not their mailbox. Nothing about it, and no check.
    var other = dealerships.create();
    String otherName = "m365.other" + run;
    users.createActiveIn(other.id(), otherName + "@example.test", "SYSTEM_ADMIN");
    HttpSession otherAdmin = asAnonymous();
    otherAdmin.login(otherName + "@example.test", TestUserFactory.PASSWORD);
    JsonNode theirs = mapper.readTree(otherAdmin.getRaw(STATUS).getBody());
    assertThat(theirs.get("connected").asBoolean()).isFalse();
    assertThat(theirs.path("mailbox").isMissingNode() || theirs.path("mailbox").isNull()).isTrue();
    assertThat(otherAdmin.post(CHECK, Map.of()).getStatusCode().value()).isEqualTo(404);
  }

  private java.util.List<String> states() {
    return jdbc.queryForList("SELECT state FROM integration_ingestion", String.class);
  }

  private static String fixture(String name) throws Exception {
    try (InputStream in = MailboxReaderTest.class.getResourceAsStream("/lead-emails/" + name)) {
      return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
    }
  }
}
