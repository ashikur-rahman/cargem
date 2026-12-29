package com.cargem.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.integration.internal.service.ReviewEmailClearing;
import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Review emails older than seven days are cleared by the system (ADR-150, MD-19). */
@Tag("integration")
class ReviewEmailClearingTest extends IntegrationTestBase {

  private static final String MAIL = "/api/v1/integrations/email";

  @Autowired private ReviewEmailClearing clearing;

  private HttpSession admin;

  @BeforeEach
  void clear() {
    jdbc.execute(
        "TRUNCATE TABLE integration_ingestion, integration_connectors, leads, customers"
            + " RESTART IDENTITY CASCADE");
    admin = as("clearing.admin@example.test", "SYSTEM_ADMIN");
  }

  private long email(int n, int daysOld) throws Exception {
    String eml =
        "From: someone"
            + n
            + "@example.com\r\nSubject: Private words "
            + n
            + "\r\nMessage-ID: <fx-clearing-"
            + n
            + "@fixtures.example>\r\nContent-Type: text/plain; charset=utf-8\r\n\r\nHello there";
    var response =
        admin.post(
            MAIL + "/mock",
            Map.of(
                "fileName",
                "clearing" + n + ".eml",
                "contentBase64",
                Base64.getEncoder().encodeToString(eml.getBytes(StandardCharsets.UTF_8))));
    assertThat(response.getStatusCode().is2xxSuccessful()).as(response.getBody()).isTrue();
    long id = jdbc.queryForObject("SELECT max(id) FROM integration_ingestion", Long.class);
    jdbc.update(
        "UPDATE integration_ingestion SET received_at = now() - make_interval(days => ?),"
            + " state = 'NEEDS_REVIEW' WHERE id = ?",
        daysOld,
        id);
    return id;
  }

  private String state(long id) {
    return jdbc.queryForObject(
        "SELECT state FROM integration_ingestion WHERE id = ?", String.class, id);
  }

  @Test
  @DisplayName(
      "only emails still waiting after 7 days are cleared, once; each says the system did it, the"
          + " original stays, and the audit holds a count and no words")
  void clearsOldOnes() throws Exception {
    long old = email(1, 8);
    long fresh = email(2, 6);
    long finance = email(3, 30);
    jdbc.update("UPDATE integration_ingestion SET is_finance = true WHERE id = ?", finance);
    long unread = email(4, 30);
    jdbc.update("UPDATE integration_ingestion SET state = 'FAILED' WHERE id = ?", unread);
    long byHand = email(5, 1);
    assertThat(admin.post(MAIL + "/items/" + byHand + "/dismiss", Map.of()).getStatusCode().value())
        .isEqualTo(200);

    assertThat(clearing.run()).isEqualTo(1);
    assertThat(state(old)).isEqualTo("IGNORED");
    assertThat(state(fresh)).isEqualTo("NEEDS_REVIEW");
    assertThat(state(finance)).isEqualTo("NEEDS_REVIEW");
    assertThat(state(unread)).isEqualTo("FAILED");
    assertThat(clearing.run()).isZero();

    JsonNode deleted = mapper.readTree(admin.getRaw(MAIL + "/items?state=IGNORED").getBody());
    for (JsonNode item : deleted.findParents("clearedBySystem")) {
      assertThat(item.get("clearedBySystem").asBoolean()).isEqualTo(item.get("id").asLong() == old);
    }
    assertThat(deleted.findParents("clearedBySystem")).hasSize(2);
    assertThat(admin.getRaw(MAIL + "/items/" + old).getStatusCode().value()).isEqualTo(200);

    String audited =
        jdbc.queryForObject(
            "SELECT changes::text FROM audit_logs WHERE action = 'EMAIL_ITEM_DISMISSED'"
                + " AND actor_user_id IS NULL",
            String.class);
    assertThat(audited).contains("cleared").doesNotContain("Private", "someone");
  }
}
