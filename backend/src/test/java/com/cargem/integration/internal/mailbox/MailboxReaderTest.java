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
    FAKE.refused.clear();
    FAKE.listStatus = 200;
  }

  @AfterEach
  void noFakeErrors() {
    acceptAll();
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
  @DisplayName("an email the database refuses for a moment is a lead at the next check")
  void shortOutageLosesNothing() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    FAKE.add("g-1", fixture("cargurus-web.eml"), now.minusSeconds(300));
    FAKE.add("g-2", fixture("ebay-lead.eml"), now.minusSeconds(100));
    refuse("NEW.external_ref LIKE '%cargurus%'");

    var during = reader.check();

    assertThat(during.added()).isEqualTo(1); // the later one did not wait for it
    assertThat(during.waiting()).isEqualTo(1);
    assertThat(during.error()).startsWith("1 email could not be stored yet");
    assertThat(lastError()).isEqualTo(during.error());
    assertThat(states()).containsExactly("IMPORTED");

    acceptAll();
    var after = reader.check();

    assertThat(after.added()).isEqualTo(1);
    assertThat(after.waiting()).isZero();
    assertThat(after.error()).isNull();
    assertThat(lastError()).isNull();
    assertThat(states()).containsExactly("IMPORTED", "IMPORTED");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM leads", Integer.class)).isEqualTo(2);
    assertThat(reader.check().added()).isZero();
    assertThat(FAKE.downloads()).isEqualTo(3); // the refused one twice, the other once
  }

  @Test
  @DisplayName("while the database takes no email, nothing is given up; all are leads afterwards")
  void longOutageLosesNothing() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    for (int i = 0; i < 5; i++) {
      FAKE.add("g-" + i, enquiry(i), now.minusSeconds(500 - i));
    }
    refuse("true");

    assertThat(reader.check().waiting()).isEqualTo(3); // three in a row: the check stops
    for (int i = 0; i < 4; i++) {
      assertThat(reader.check().putAside()).isZero();
    }
    assertThat(states()).isEmpty();

    acceptAll();
    var after = reader.check();

    assertThat(after.added()).isEqualTo(5);
    assertThat(after.waiting()).isZero();
    assertThat(states()).hasSize(5).containsOnly("IMPORTED");
  }

  @Test
  @DisplayName("an email that can never be stored is put aside in its third check, not lost")
  void putAsideAfterThreeTries() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    FAKE.add("g-bad", fixture("cargurus-web.eml"), now.minusSeconds(900));
    refuse("NEW.external_ref LIKE '%cargurus%' AND NEW.state <> 'FAILED'");

    for (int i = 0; i < 2; i++) {
      FAKE.add("g-" + i, enquiry(i), now.minusSeconds(500 - i));
      var check = reader.check();
      assertThat(check.added()).isEqualTo(1);
      assertThat(check.waiting()).isEqualTo(1);
    }
    var third = reader.check();
    assertThat(third.putAside()).isEqualTo(1);
    assertThat(third.waiting()).isZero();
    assertThat(third.error()).isNull();
    HttpSession admin = as("m365.aside" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    JsonNode status = mapper.readTree(admin.getRaw(STATUS).getBody());
    assertThat(status.get("lastCheck").get("putAside").asInt()).isEqualTo(1);
    assertThat(status.hasNonNull("lastError")).isFalse();

    // It stays where staff see it, with its original, and is not downloaded again.
    long id =
        jdbc.queryForObject(
            "SELECT id FROM integration_ingestion WHERE state = 'FAILED'"
                + " AND failure_detail = 'COULD_NOT_PROCESS'",
            Long.class);
    long downloads = FAKE.downloads();
    reader.check();
    assertThat(FAKE.downloads()).isEqualTo(downloads);
    acceptAll();
    JsonNode retried =
        mapper.readTree(
            admin.post("/api/v1/integrations/email/items/" + id + "/retry", Map.of()).getBody());
    assertThat(retried.get("state").asText()).isEqualTo("IMPORTED");
  }

  @Test
  @DisplayName("an email whose original the database refuses is put aside without it")
  void putAsideWithoutTheOriginal() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    FAKE.add("g-bad", fixture("cargurus-web.eml"), now.minusSeconds(900));
    refuse("NEW.external_ref LIKE '%cargurus%' AND NEW.raw_payload->>'mimeBase64' <> ''");

    for (int i = 0; i < 3; i++) {
      FAKE.add("g-" + i, enquiry(i), now.minusSeconds(500 - i));
      assertThat(reader.check().added()).isEqualTo(1);
    }

    assertThat(states()).containsExactlyInAnyOrder("IMPORTED", "IMPORTED", "IMPORTED", "FAILED");
  }

  @Test
  @DisplayName("an email Microsoft cannot give does not hold up the others")
  void unavailableMessageHoldsUpNothing() throws Exception {
    Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    FAKE.add("g-bad", fixture("cargurus-web.eml"), now.minusSeconds(900));
    FAKE.refused.put("g-bad", 500);

    for (int i = 0; i < 3; i++) {
      FAKE.add("g-" + i, enquiry(i), now.minusSeconds(500 - i));
      assertThat(reader.check().added()).isEqualTo(1);
    }

    assertThat(states()).containsExactlyInAnyOrder("IMPORTED", "IMPORTED", "IMPORTED", "FAILED");

    // A refusal that is not about one message stops the check, and nothing is counted against it.
    FAKE.add("g-4", enquiry(4), now.minusSeconds(100));
    FAKE.refused.put("g-4", 429);
    var slowDown = reader.check();
    assertThat(slowDown.error()).contains("429");
    assertThat(slowDown.waiting()).isZero();
    FAKE.refused.clear();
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

  /** The database refuses these rows of integration_ingestion, as when its disk is full. */
  private void refuse(String when) {
    jdbc.execute(
        "CREATE FUNCTION test_refuse() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF "
            + when
            + " THEN RAISE EXCEPTION 'refused by the test' USING ERRCODE = '53100'; END IF;"
            + " RETURN NEW; END $$");
    jdbc.execute(
        "CREATE TRIGGER test_refuse BEFORE INSERT OR UPDATE ON integration_ingestion"
            + " FOR EACH ROW EXECUTE FUNCTION test_refuse()");
  }

  private void acceptAll() {
    jdbc.execute("DROP FUNCTION IF EXISTS test_refuse() CASCADE");
  }

  private String lastError() {
    return jdbc.queryForObject(
        "SELECT last_error FROM integration_connectors WHERE code = 'M365_SALES'", String.class);
  }

  /** An eBay enquiry of its own: another message, another customer. */
  private static String enquiry(int number) throws Exception {
    return fixture("ebay-lead.eml")
        .replaceFirst("(?m)^Message-ID: <", "Message-ID: <n" + number + "-")
        .replaceAll("casey\\.example@", "n" + number + ".casey@");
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
