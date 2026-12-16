package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.sql.Timestamp;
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

/** Quiet lead sources (ADR-107, EP-LBC-017/018) and source weight (ADR-053, EP-LBC-019). */
@Tag("integration")
class SourceHealthTest extends IntegrationTestBase {

  private static final String HEALTH = "/api/v1/crm/source-health";
  private static final String WEIGHT = "/api/v1/crm/lead-sources/%s/weight";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession manager;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    jdbc.update("UPDATE lead_sources SET quiet_after_hours = NULL");
    run = RUN.incrementAndGet();
    manager = as("src.mgr" + run + "@example.test", "SALES_MANAGER");
  }

  @AfterEach
  void tearDown() {
    jdbc.update("UPDATE lead_sources SET quiet_after_hours = NULL");
    dealerships.removeAllButCargem();
  }

  /**
   * A lead from this source, plus a touch through this channel this long ago (touches are
   * append-only).
   */
  private void arrived(String source, String channel, Duration ago) throws Exception {
    JsonNode lead =
        mapper.readTree(
            manager
                .post(
                    "/api/v1/crm/leads",
                    Map.of(
                        "phone",
                        "07700 9" + (100000 + (int) (Math.random() * 899999)),
                        "sourceCode",
                        source))
                .getBody());
    long leadId =
        jdbc.queryForObject(
            "SELECT id FROM leads WHERE public_id = ?::uuid",
            Long.class,
            lead.get("publicId").asText());
    jdbc.update(
        "INSERT INTO lead_source_touches (dealership_id, lead_id, source_id, channel, touched_at)"
            + " SELECT l.dealership_id, l.id, l.source_id, ?, ? FROM leads l WHERE l.id = ?",
        channel,
        Timestamp.from(Instant.now().minus(ago)),
        leadId);
  }

  private JsonNode source(HttpSession who, String code) throws Exception {
    for (JsonNode s : mapper.readTree(who.getRaw(HEALTH).getBody())) {
      if (s.get("code").asText().equals(code)) {
        return s;
      }
    }
    throw new AssertionError("no source " + code);
  }

  @Test
  @DisplayName("a source with a recent automatic lead is OK; past 48 hours it is quiet")
  void quietAfterDefaultWindow() throws Exception {
    arrived("AUTOTRADER", "EMAIL", Duration.ofHours(3));
    arrived("CARGURUS", "EMAIL", Duration.ofHours(60));

    JsonNode autotrader = source(manager, "AUTOTRADER");
    assertThat(autotrader.get("status").asText()).isEqualTo("OK");
    assertThat(autotrader.get("effectiveHours").asInt()).isEqualTo(48);
    assertThat(autotrader.get("leadsLast7Days").asLong()).isEqualTo(1);
    assertThat(source(manager, "CARGURUS").get("status").asText()).isEqualTo("QUIET");
  }

  @Test
  @DisplayName(
      "a lead typed by staff does not hide a broken feed, and staff-only sources are not watched")
  void staffLeadsDoNotCount() throws Exception {
    arrived("EBAY", "EMAIL", Duration.ofHours(72));
    arrived("EBAY", "STAFF", Duration.ofMinutes(5));
    arrived("PHONE", "STAFF", Duration.ofMinutes(5));

    assertThat(source(manager, "EBAY").get("status").asText()).isEqualTo("QUIET");
    JsonNode phone = source(manager, "PHONE");
    assertThat(phone.get("status").asText()).isEqualTo("NOT_WATCHED");
    assertThat(phone.has("lastAutomaticLeadAt") && !phone.get("lastAutomaticLeadAt").isNull())
        .isFalse();
  }

  @Test
  @DisplayName(
      "a manager sets a window, switches watching off, or returns to the default; it is audited")
  void windows() throws Exception {
    arrived("AUTOTRADER", "EMAIL", Duration.ofHours(10));
    assertThat(
            manager
                .put(HEALTH + "/AUTOTRADER", Map.of("quietAfterHours", 6))
                .getStatusCode()
                .value())
        .isEqualTo(200);
    assertThat(source(manager, "AUTOTRADER").get("status").asText()).isEqualTo("QUIET");

    manager.put(HEALTH + "/AUTOTRADER", Map.of("quietAfterHours", 0));
    assertThat(source(manager, "AUTOTRADER").get("status").asText()).isEqualTo("NOT_WATCHED");

    Map<String, Object> reset = new HashMap<>();
    reset.put("quietAfterHours", null);
    manager.put(HEALTH + "/AUTOTRADER", reset);
    assertThat(source(manager, "AUTOTRADER").get("status").asText()).isEqualTo("OK");

    // A watched source with nothing yet, given a window, is quiet: no success at all.
    manager.put(HEALTH + "/WHATSAPP", Map.of("quietAfterHours", 24));
    assertThat(source(manager, "WHATSAPP").get("status").asText()).isEqualTo("QUIET");

    assertThat(
            manager
                .put(HEALTH + "/AUTOTRADER", Map.of("quietAfterHours", 9999))
                .getStatusCode()
                .value())
        .isEqualTo(422);
    assertThat(manager.put(HEALTH + "/NOPE", Map.of("quietAfterHours", 5)).getStatusCode().value())
        .isEqualTo(404);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'SETTING_CHANGED' AND entity_type = 'LEAD_SOURCE'",
                Integer.class))
        .isGreaterThanOrEqualTo(4);
  }

  @Test
  @DisplayName("salespeople and reception cannot read it; a controller reads but cannot change it")
  void permissions() {
    HttpSession exec = as("src.exec" + run + "@example.test", "SALES_EXECUTIVE");
    HttpSession controller = as("src.ctrl" + run + "@example.test", "SALES_CONTROLLER");
    assertThat(exec.getRaw(HEALTH).getStatusCode().value()).isEqualTo(403);
    assertThat(
            as("src.rec" + run + "@example.test", "RECEPTIONIST")
                .getRaw(HEALTH)
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(controller.getRaw(HEALTH).getStatusCode().value()).isEqualTo(200);
    assertThat(
            controller
                .put(HEALTH + "/AUTOTRADER", Map.of("quietAfterHours", 5))
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(
            exec.put(HEALTH + "/AUTOTRADER", Map.of("quietAfterHours", 5)).getStatusCode().value())
        .isEqualTo(403);
  }

  @Test
  @DisplayName(
      "a manager sets a source weight from 1 to 5; it is audited, checked and kept per dealership")
  void weight() throws Exception {
    int before =
        jdbc.queryForObject(
            "SELECT weight FROM lead_sources WHERE code = 'EBAY' AND dealership_id ="
                + " (SELECT id FROM dealerships WHERE code = 'CARGEM')",
            Integer.class);
    try {
      var changed = manager.put(WEIGHT.formatted("ebay"), Map.of("weight", 4));
      assertThat(changed.getStatusCode().value()).isEqualTo(200);
      for (JsonNode s : mapper.readTree(changed.getBody())) {
        if (s.get("code").asText().equals("EBAY")) {
          assertThat(s.get("weight").asInt()).isEqualTo(4);
        }
      }
      assertThat(
              jdbc.queryForObject(
                  "SELECT changes::text FROM audit_logs WHERE action = 'SETTING_CHANGED'"
                      + " AND entity_type = 'LEAD_SOURCE' ORDER BY id DESC LIMIT 1",
                  String.class))
          .contains("weight")
          .contains(before + " -> 4");

      for (int bad : new int[] {0, 6}) {
        assertThat(
                manager
                    .put(WEIGHT.formatted("EBAY"), Map.of("weight", bad))
                    .getStatusCode()
                    .value())
            .isEqualTo(422);
      }
      assertThat(manager.put(WEIGHT.formatted("EBAY"), Map.of()).getStatusCode().value())
          .isEqualTo(422);
      assertThat(manager.put(WEIGHT.formatted("NOPE"), Map.of("weight", 3)).getStatusCode().value())
          .isEqualTo(404);
      HttpSession controller = as("src.wctrl" + run + "@example.test", "SALES_CONTROLLER");
      assertThat(
              controller.put(WEIGHT.formatted("EBAY"), Map.of("weight", 1)).getStatusCode().value())
          .isEqualTo(403);

      var other = dealerships.create();
      users.createActiveIn(other.id(), "src.wtheirs" + run + "@example.test", "SALES_MANAGER");
      HttpSession theirs = new HttpSession(rest, mapper);
      theirs.login("src.wtheirs" + run + "@example.test", TestUserFactory.PASSWORD);
      assertThat(theirs.put(WEIGHT.formatted("EBAY"), Map.of("weight", 1)).getStatusCode().value())
          .isEqualTo(200);
      assertThat(
              jdbc.queryForObject(
                  "SELECT weight FROM lead_sources WHERE code = 'EBAY' AND dealership_id ="
                      + " (SELECT id FROM dealerships WHERE code = 'CARGEM')",
                  Integer.class))
          .isEqualTo(4);
    } finally {
      jdbc.update(
          "UPDATE lead_sources SET weight = ? WHERE code = 'EBAY' AND dealership_id ="
              + " (SELECT id FROM dealerships WHERE code = 'CARGEM')",
          before);
    }
  }

  @Test
  @DisplayName("another dealership sees only its own sources and cannot change ours")
  void dealershipIsolation() throws Exception {
    arrived("AUTOTRADER", "EMAIL", Duration.ofHours(1));
    var other = dealerships.create();
    users.createActiveIn(other.id(), "src.theirs" + run + "@example.test", "SALES_MANAGER");
    HttpSession theirs = new HttpSession(rest, mapper);
    theirs.login("src.theirs" + run + "@example.test", TestUserFactory.PASSWORD);

    for (JsonNode s : mapper.readTree(theirs.getRaw(HEALTH).getBody())) {
      assertThat(s.get("leadsLast7Days").asLong()).isZero();
    }
    theirs.put(HEALTH + "/AUTOTRADER", Map.of("quietAfterHours", 1));
    assertThat(
            jdbc.queryForObject(
                "SELECT quiet_after_hours FROM lead_sources s JOIN dealerships d ON d.id = s.dealership_id"
                    + " WHERE s.code = 'AUTOTRADER' AND s.dealership_id <> ?",
                Integer.class,
                other.id()))
        .isNull();
  }
}
