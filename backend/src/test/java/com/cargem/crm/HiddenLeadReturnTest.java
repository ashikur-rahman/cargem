package com.cargem.crm;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * A lead a manager hid from the board comes back to it when its customer gets in touch again, and
 * the salesperson who has it is told in the bell (ADR-163).
 */
@Tag("integration")
class HiddenLeadReturnTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String BACK = "Back on the board: the customer got in touch again";
  private static final AtomicInteger RUN = new AtomicInteger();

  private int run;
  private HttpSession admin;
  private HttpSession manager;
  private HttpSession exec;

  @BeforeEach
  void setUp() {
    jdbc.execute(
        "TRUNCATE TABLE integration_ingestion, integration_connectors, leads, customers"
            + " RESTART IDENTITY CASCADE");
    jdbc.execute("TRUNCATE TABLE document_templates CASCADE");
    run = RUN.incrementAndGet();
    admin = as("hl.admin" + run + "@example.test", "SYSTEM_ADMIN");
    manager = as("hl.mgr" + run + "@example.test", "SALES_MANAGER");
    exec = as("hl.exec" + run + "@example.test", "SALES_EXECUTIVE");
  }

  @Test
  @DisplayName(
      "an email from the customer of a hidden lead puts it back on the board and rings its"
          + " salesperson's bell at once; while the lead is on the board an email rings nothing")
  void anEmailBringsItBack() throws Exception {
    String lead = lead(exec, Map.of("email", "robin.fixture@example.com"));
    hide(lead);
    assertThat(onBoard(exec, lead)).isFalse();

    JsonNode item = email("hl-a" + run);
    assertThat(item.get("leadOutcome").asText()).isEqualTo("ATTACHED");
    assertThat(item.get("leadPublicId").asText()).isEqualTo(lead);

    assertThat(onBoard(exec, lead)).isTrue();
    assertThat(detail(lead).get("boardHidden").asBoolean()).isFalse();
    JsonNode bell = bell(exec);
    assertThat(bell).hasSize(1);
    JsonNode task = bell.get(0);
    assertThat(task.get("subject").asText()).isEqualTo(BACK);
    assertThat(task.get("typeCode").asText()).isEqualTo("TASK");
    assertThat(task.get("leadPublicId").asText()).isEqualTo(lead);
    assertThat(task.get("overdue").asBoolean()).isFalse();
    assertThat(Instant.parse(task.get("remindAt").asText())).isBeforeOrEqualTo(Instant.now());
    assertThat(audited(lead)).containsExactly("{\"hidden\": true}", "{\"hidden\": false}");

    email("hl-b" + run);
    assertThat(bell(exec)).hasSize(1);
    assertThat(audited(lead)).hasSize(2);
  }

  @Test
  @DisplayName(
      "so does an enquiry a colleague enters, with or without a car; whoever enters it on their own"
          + " lead is not told, and a lead nobody has just comes back")
  void anEnquiryEnteredByStaffBringsItBack() throws Exception {
    Map<String, Object> sam = Map.of("phone", "07700 905001");
    String lead = lead(exec, sam);

    hide(lead);
    assertThat(lead(exec, sam)).isEqualTo(lead);
    assertThat(onBoard(exec, lead)).isTrue();
    assertThat(bell(exec)).isEmpty();

    hide(lead);
    lead(manager, sam);
    assertThat(onBoard(exec, lead)).isTrue();
    assertThat(bell(exec).findValuesAsText("subject")).containsExactly(BACK);

    hide(lead);
    lead(manager, Map.of("phone", "07700 905001", "vehicleRegistration", "CD34 EFG"));
    assertThat(onBoard(exec, lead)).isTrue();
    assertThat(bell(exec)).hasSize(2);

    jdbc.update("UPDATE leads SET assigned_user_id = NULL WHERE public_id = ?::uuid", lead);
    hide(lead);
    lead(manager, sam);
    assertThat(onBoard(manager, lead)).isTrue();
    assertThat(jdbc.queryForObject("SELECT count(*) FROM crm_activities", Integer.class))
        .isEqualTo(2);
  }

  @Test
  @DisplayName(
      "so does a document the customer acknowledges or a file they send through a link; opening the"
          + " document does not, and neither brings back a lead that is lost")
  void anAnswerThroughALinkBringsItBack() throws Exception {
    String lead = lead(exec, Map.of("email", "ada" + run + "@example.test"));
    String idd = document(lead);
    hide(lead);
    HttpSession customer = asAnonymous();
    ok(customer.getRaw(idd));
    assertThat(onBoard(exec, lead)).as("only opened").isFalse();
    assertThat(bell(exec)).isEmpty();

    ok(customer.post(idd + "/acknowledge", Map.of("consent", true)));
    assertThat(onBoard(exec, lead)).as("acknowledged").isTrue();
    assertThat(bell(exec).findValuesAsText("subject")).containsExactly(BACK);

    String request = request(lead);
    String proof = ok(customer.getRaw(request)).get("items").get(0).get("publicId").asText();
    hide(lead);
    sendFile(customer, request, proof);
    assertThat(onBoard(exec, lead)).as("a file sent").isTrue();
    assertThat(bell(exec)).hasSize(2);

    hide(lead);
    ok(exec.post(LEADS + "/" + lead + "/lost", Map.of("reasonCode", anyLostReason())));
    sendFile(customer, request, proof);
    assertThat(detail(lead).get("boardHidden").asBoolean()).as("lost").isTrue();
    assertThat(bell(exec)).isEmpty();
  }

  // --- helpers -------------------------------------------------------------

  private String lead(HttpSession who, Map<String, Object> contact) throws Exception {
    Map<String, Object> body = new HashMap<>(contact);
    body.put("firstName", "Sam");
    body.put("sourceCode", "WEBSITE");
    return ok(who.post(LEADS, body)).get("publicId").asText();
  }

  private void hide(String lead) throws Exception {
    JsonNode hidden =
        ok(manager.post(LEADS + "/" + lead + "/board-visibility", Map.of("hidden", true)));
    assertThat(hidden.get("boardHidden").asBoolean()).isTrue();
  }

  private boolean onBoard(HttpSession who, String lead) throws Exception {
    return ok(who.getRaw("/api/v1/crm/board")).toString().contains(lead);
  }

  private JsonNode detail(String lead) throws Exception {
    return ok(manager.getRaw(LEADS + "/" + lead));
  }

  /** What the bell reads: the caller's open follow-ups of the next two days. */
  private JsonNode bell(HttpSession who) throws Exception {
    return ok(
        who.getRaw("/api/v1/crm/activities?status=OPEN&to=" + Instant.now().plusSeconds(172_800)));
  }

  private List<String> audited(String lead) {
    return jdbc.queryForList(
        "SELECT a.changes::text FROM audit_logs a JOIN leads l ON l.id = a.entity_id"
            + " WHERE a.entity_type = 'LEAD' AND a.action = 'LEAD_BOARD_VISIBILITY_CHANGED'"
            + " AND l.public_id = ?::uuid ORDER BY a.id",
        String.class,
        lead);
  }

  /** The customer's address of an Initial Document Disclosure for this lead. */
  private String document(String lead) throws Exception {
    JsonNode issued = ok(exec.post(LEADS + "/" + lead + "/idd", Map.of("channel", "LINK")));
    String link = issued.get("link").asText();
    return "/api/v1/public/documents/" + link.substring(link.indexOf("/d/") + 3);
  }

  /** The customer's address of a request for one document. */
  private String request(String lead) throws Exception {
    String customer =
        ok(exec.getRaw(LEADS + "/" + lead + "/documents")).get("customerPublicId").asText();
    JsonNode issued =
        ok(
            exec.post(
                "/api/v1/crm/customers/" + customer + "/document-requests",
                Map.of(
                    "leadPublicId",
                    lead,
                    "types",
                    List.of("PROOF_OF_ADDRESS"),
                    "channel",
                    "LINK")));
    String link = issued.get("link").asText();
    return "/api/v1/public/document-requests/" + link.substring(link.indexOf("/u/") + 3);
  }

  private void sendFile(HttpSession customer, String request, String item) throws Exception {
    byte[] pdf = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\ntrailer\n<<>>\n%%EOF\n".getBytes();
    ok(
        customer.upload(
            request + "/files", "proof.pdf", "application/pdf", pdf, Map.of("item", item)));
  }

  /** A ClickDealer enquiry from Robin about FX19CDR, with its own Message-ID. */
  private JsonNode email(String messageId) throws Exception {
    try (InputStream in =
        HiddenLeadReturnTest.class.getResourceAsStream(
            "/lead-emails/clickdealer-reservation.eml")) {
      byte[] text =
          new String(in.readAllBytes(), StandardCharsets.ISO_8859_1)
              .replace(
                  "<fx-clickdealer-reservation@fixtures.example>", "<" + messageId + "@x.test>")
              .getBytes(StandardCharsets.ISO_8859_1);
      return ok(
          admin.post(
              "/api/v1/integrations/email/mock",
              Map.of(
                  "fileName",
                  "enquiry.eml",
                  "contentBase64",
                  Base64.getEncoder().encodeToString(text))));
    }
  }

  private JsonNode ok(ResponseEntity<String> r) throws Exception {
    assertThat(r.getStatusCode().is2xxSuccessful()).as(r.getBody()).isTrue();
    return mapper.readTree(r.getBody());
  }

  private String anyLostReason() {
    return jdbc.queryForObject(
        "SELECT code FROM lost_reasons WHERE is_active ORDER BY code LIMIT 1", String.class);
  }
}
