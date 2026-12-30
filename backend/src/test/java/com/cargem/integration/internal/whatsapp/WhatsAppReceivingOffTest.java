package com.cargem.integration.internal.whatsapp;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.IntegrationTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

/** ADR-160: as delivered, nothing set and receiving off. Meta is told "not now" and keeps it. */
@Tag("integration")
class WhatsAppReceivingOffTest extends IntegrationTestBase {

  private static final String HOOK = "/api/v1/webhooks/whatsapp";

  @Test
  @DisplayName("nothing set: calls get 503, the address check 403, and the status names the gaps")
  void offByDefault() throws Exception {
    String body = WhatsAppWebhookTest.message("1", "wamid.X", "Hello");
    HttpHeaders headers = new HttpHeaders();
    headers.set("X-Hub-Signature-256", WhatsAppWebhookTest.sign(body, "any"));

    assertThat(
            rest.exchange(HOOK, HttpMethod.POST, new HttpEntity<>(body, headers), String.class)
                .getStatusCode()
                .value())
        .isEqualTo(503);
    assertThat(
            rest.getForEntity(
                    HOOK + "?hub.mode=subscribe&hub.verify_token=&hub.challenge=1", String.class)
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM whatsapp_webhook_events", Integer.class))
        .isZero();
    assertThat(
            as("wa.off@example.test", "SYSTEM_ADMIN")
                .getRaw("/api/v1/integrations/whatsapp/status")
                .getBody())
        .contains("WHATSAPP_APP_SECRET", "WHATSAPP_VERIFY_TOKEN", "WHATSAPP_PHONE_NUMBER_ID")
        .contains("\"receiving\":false");
  }
}
