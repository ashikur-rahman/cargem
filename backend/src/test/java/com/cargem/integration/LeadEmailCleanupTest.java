package com.cargem.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.integration.internal.service.LeadEmailCleanup;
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

/** The one-time clean-up of lead emails saved before boilerplate was removed (INT-R-50). */
@Tag("integration")
class LeadEmailCleanupTest extends IntegrationTestBase {

  private static final String LEAD =
      "Name: Alex Fixture\nEmail: alex.fixture@example.com\nPhone number: 07700 900101";
  private static final String FOOTER =
      "\nCarGurus UK Limited, 1 Ashley Road, Altrincham\n"
          + "You received this email because you have a CarGurus package";

  @Autowired private LeadEmailCleanup cleanup;

  @BeforeEach
  void clear() {
    jdbc.execute(
        "TRUNCATE TABLE integration_ingestion, integration_connectors, leads, customers"
            + " RESTART IDENTITY CASCADE");
  }

  @Test
  @DisplayName(
      "an email saved with its boilerplate is cleaned once; a staff message and any other text"
          + " stay as they are, and so does the stored original")
  void savedEmailsAreCleanedOnce() throws Exception {
    HttpSession admin = as("cleanup.admin@example.test", "SYSTEM_ADMIN");
    String eml =
        "From: dealer-leads@messages.cargurus.com\r\nSubject: Lead submission from CarGurus\r\n"
            + "Message-ID: <fx-cleanup-1@fixtures.example>\r\n"
            + "Content-Type: text/plain; charset=utf-8\r\n\r\n"
            + LEAD
            + FOOTER;
    var response =
        admin.post(
            "/api/v1/integrations/email/mock",
            Map.of(
                "fileName",
                "cleanup.eml",
                "contentBase64",
                Base64.getEncoder().encodeToString(eml.getBytes(StandardCharsets.UTF_8))));
    assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
    JsonNode saved = messages();
    assertThat(saved).hasSize(1);
    assertThat(saved.get(0).asText()).as("a new email arrives clean").isEqualTo(LEAD);

    // As it was saved before INT-R-50, beside a colleague's message quoting it and an edited text.
    jdbc.update("UPDATE lead_messages SET body = ?", LEAD + FOOTER);
    jdbc.update(
        "INSERT INTO lead_messages (dealership_id, lead_id, channel, direction, body, occurred_at)"
            + " SELECT dealership_id, lead_id, 'EMAIL', 'OUTBOUND', body, occurred_at"
            + " FROM lead_messages");
    jdbc.update(
        "INSERT INTO lead_messages (dealership_id, lead_id, channel, direction, body, occurred_at)"
            + " SELECT dealership_id, lead_id, 'EMAIL', 'INBOUND', 'Other. ' || body, occurred_at"
            + " FROM lead_messages WHERE direction = 'INBOUND'");
    String original = original();

    assertThat(cleanup.clean()).isEqualTo(new LeadEmailCleanup.Result(1, 1));
    JsonNode after = messages();
    assertThat(after.get(0).asText()).isEqualTo(LEAD);
    assertThat(after.get(1).asText()).isEqualTo(LEAD + FOOTER);
    assertThat(after.get(2).asText()).isEqualTo("Other. " + LEAD + FOOTER);
    assertThat(original()).isEqualTo(original);

    assertThat(cleanup.clean()).as("again").isEqualTo(new LeadEmailCleanup.Result(1, 0));
  }

  private JsonNode messages() {
    return mapper.valueToTree(
        jdbc.queryForList("SELECT body FROM lead_messages ORDER BY id", String.class));
  }

  private String original() {
    return jdbc.queryForObject("SELECT raw_payload FROM integration_ingestion", String.class);
  }
}
