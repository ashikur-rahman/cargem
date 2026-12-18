package com.cargem.documents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.cargem.support.TestUserFactory;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

/**
 * The IDD end to end: issuing from a lead, the customer link, acknowledgement evidence, the finance
 * gate, template messages, link security, permissions and dealership isolation (ADR-120, ADR-122;
 * EP-DOC-013…021, 027; TST-DOC-006…008, TST-DOC-010).
 */
@Tag("security")
class CustomerDocumentTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String PUBLIC = "/api/v1/public/documents/";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  private int run;
  private HttpSession seller;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    jdbc.execute("TRUNCATE TABLE document_templates CASCADE");
    run = RUN.incrementAndGet();
    seller = as("cd.seller" + run + "@example.test", "SALES_EXECUTIVE");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private JsonNode ok(ResponseEntity<String> r) throws Exception {
    assertThat(r.getStatusCode().value()).as(r.getBody()).isIn(200, 201);
    return mapper.readTree(r.getBody());
  }

  private String code(ResponseEntity<String> r) throws Exception {
    return mapper.readTree(r.getBody()).path("code").asText();
  }

  /** A lead the seller owns, for a customer with an email address and a mobile. */
  private String lead(HttpSession who) throws Exception {
    return ok(who.post(
            LEADS,
            Map.of(
                "firstName",
                "Ada",
                "lastName",
                "Lovelace" + run,
                "email",
                "ada" + run + "@example.test",
                "phone",
                "0779599" + String.format("%04d", run),
                "sourceCode",
                "CARGURUS",
                "vehicleRegistration",
                "TY14MAZ")))
        .get("publicId")
        .asText();
  }

  private String tokenOf(JsonNode issued) {
    String link = issued.get("link").asText();
    assertThat(link).contains("/d/");
    return link.substring(link.indexOf("/d/") + 3);
  }

  private JsonNode financeStatus(HttpSession who, String lead, String status, long version)
      throws Exception {
    return mapper.readTree(
        who.post(
                LEADS + "/" + lead + "/finance-application/status",
                Map.of("status", status, "version", version))
            .getBody());
  }

  @Test
  @DisplayName(
      "IDD by link: the customer opens it, must tick consent, and the evidence is recorded once")
  void iddAcknowledgedThroughTheLink() throws Exception {
    String lead = lead(seller);
    JsonNode card = ok(seller.getRaw(LEADS + "/" + lead + "/documents"));
    assertThat(card.get("idd").get("status").asText()).isEqualTo("NOT_SENT");
    assertThat(card.get("finance").get("canStart").asBoolean()).isFalse();

    JsonNode issued = ok(seller.post(LEADS + "/" + lead + "/idd", Map.of("channel", "LINK")));
    String token = tokenOf(issued);
    assertThat(issued.get("document").get("status").asText()).isEqualTo("SENT");
    assertThat(issued.get("document").get("reference").asText()).startsWith("IDD-");

    // The token is never stored: only its hash.
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM customer_links WHERE token_hash = ?", Long.class, token))
        .isZero();

    HttpSession customer = asAnonymous();
    ResponseEntity<String> opened = customer.getRaw(PUBLIC + token);
    JsonNode page = ok(opened);
    assertThat(opened.getHeaders().getFirst("Cache-Control")).isEqualTo("no-store");
    assertThat(opened.getHeaders().getFirst("Referrer-Policy")).isEqualTo("no-referrer");
    assertThat(opened.getHeaders().getFirst("X-Robots-Tag")).contains("noindex");
    assertThat(page.get("status").asText()).isEqualTo("OPEN");
    assertThat(page.get("consentText").asText()).contains("not an approval of finance");
    assertThat(page.get("blocks").size()).isGreaterThan(2);
    assertThat(page.toString()).doesNotContain("cd.seller");
    assertThat(
            ok(seller.getRaw(LEADS + "/" + lead + "/documents")).get("idd").get("status").asText())
        .isEqualTo("VIEWED");

    ResponseEntity<String> noConsent =
        customer.post(PUBLIC + token + "/acknowledge", Map.of("consent", false));
    assertThat(noConsent.getStatusCode().value()).isEqualTo(422);

    JsonNode done = ok(customer.post(PUBLIC + token + "/acknowledge", Map.of("consent", true)));
    assertThat(done.get("status").asText()).isEqualTo("ACKNOWLEDGED");
    assertThat(done.get("receipt").get("bodySha256").asText()).hasSize(64);
    // A second press returns the same receipt and records nothing new.
    ok(customer.post(PUBLIC + token + "/acknowledge", Map.of("consent", true)));
    assertThat(jdbc.queryForObject("SELECT count(*) FROM document_acknowledgements", Long.class))
        .isEqualTo(1);

    Map<String, Object> evidence =
        jdbc.queryForMap(
            "SELECT host(ip_address) AS ip, template_version_no, consent_text, body_sha256,"
                + " customer_link_id FROM document_acknowledgements");
    assertThat(evidence.get("ip")).isNotNull();
    assertThat(evidence.get("template_version_no")).isEqualTo(1);
    assertThat((String) evidence.get("consent_text")).contains("credit check");
    assertThat(evidence.get("customer_link_id")).isNotNull();

    JsonNode after = ok(seller.getRaw(LEADS + "/" + lead + "/documents"));
    assertThat(after.get("idd").get("status").asText()).isEqualTo("ACKNOWLEDGED");
    assertThat(after.get("idd").path("validUntil").asText()).isNotBlank();
    JsonNode doc = after.get("documents").get(0);
    assertThat(doc.get("evidence").get("kind").asText()).isEqualTo("ACKNOWLEDGEMENT");
    assertThat(doc.get("evidence").get("bodySha256").asText())
        .isEqualTo(done.get("receipt").get("bodySha256").asText());

    // The lead's conversation tells the salesperson (IDD-R-12).
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM lead_messages WHERE body LIKE 'The customer acknowledged%'",
                Long.class))
        .isEqualTo(1);
    // The evidence is append-only in the database itself.
    assertThatThrownBy(() -> jdbc.update("UPDATE document_acknowledgements SET user_agent = 'x'"))
        .hasMessageContaining("append-only");
    assertThatThrownBy(() -> jdbc.update("DELETE FROM document_acknowledgements"))
        .hasMessageContaining("append-only");

    // Already acknowledged and still valid: no second IDD.
    assertThat(
            seller
                .post(LEADS + "/" + lead + "/idd", Map.of("channel", "LINK"))
                .getStatusCode()
                .value())
        .isEqualTo(422);
  }

  @Test
  @DisplayName(
      "an IDD set to be signed: the customer types their name, draws and ticks both boxes; finance"
          + " unlocks")
  void iddSignedThroughTheLink() throws Exception {
    String lead = lead(seller);
    HttpSession admin = as("cd.admin" + run + "@example.test", "SYSTEM_ADMIN");
    JsonNode list = ok(admin.getRaw("/api/v1/document-templates")).get("templates");
    long id = 0;
    for (JsonNode t : list) {
      if (t.get("code").asText().equals("IDD")) {
        id = t.get("id").asLong();
      }
    }
    JsonNode idd = ok(admin.getRaw("/api/v1/document-templates/" + id));
    JsonNode current = idd.get("current");
    Map<String, Object> content = new java.util.HashMap<>();
    content.put("subject", current.get("subject").asText());
    content.put("body", current.get("body").asText());
    content.put("fields", List.of());
    content.put("consentText", current.get("consentText").asText());
    content.put("linkValidDays", current.get("linkValidDays").asInt());
    content.put("acknowledgementRequired", false);
    content.put("signatureRequired", true);
    content.put("changeNote", "Signed instead");
    ok(
        admin.patch(
            "/api/v1/document-templates/" + id,
            Map.of("version", idd.get("version").asLong(), "content", content)));
    String token = tokenOf(ok(seller.post(LEADS + "/" + lead + "/idd", Map.of("channel", "LINK"))));
    HttpSession customer = asAnonymous();
    JsonNode page = ok(customer.getRaw(PUBLIC + token));
    assertThat(page.get("signatureRequired").asBoolean()).isTrue();
    assertThat(page.get("acknowledgementRequired").asBoolean()).isFalse();
    // Acknowledging a document that must be signed is refused.
    assertThat(
            customer
                .post(PUBLIC + token + "/acknowledge", Map.of("consent", true))
                .getStatusCode()
                .value())
        .isEqualTo(422);

    List<List<List<Integer>>> drawn =
        List.of(
            List.of(
                List.of(10, 100),
                List.of(40, 60),
                List.of(80, 120),
                List.of(120, 70),
                List.of(160, 110),
                List.of(200, 80)),
            List.of(List.of(220, 90), List.of(260, 60), List.of(300, 130), List.of(340, 90)));
    Map<String, Object> sign = new java.util.HashMap<>();
    sign.put("consent", true);
    sign.put("electronicSignature", true);
    sign.put("signerName", "Iris Customer");
    sign.put("strokes", drawn);

    // Each box, the name and the drawing are required; nothing is recorded until all are there.
    Map<String, Object> noEsign = new java.util.HashMap<>(sign);
    noEsign.put("electronicSignature", false);
    Map<String, Object> noConsent = new java.util.HashMap<>(sign);
    noConsent.put("consent", false);
    Map<String, Object> tooShort = new java.util.HashMap<>(sign);
    tooShort.put("strokes", List.of(List.of(List.of(1, 1), List.of(2, 2))));
    Map<String, Object> outside = new java.util.HashMap<>(sign);
    outside.put("strokes", List.of(List.of(List.of(10, 10), List.of(9999, 10))));
    Map<String, Object> noName = new java.util.HashMap<>(sign);
    noName.put("signerName", " ");
    for (Map<String, Object> bad : List.of(noEsign, noConsent, tooShort, outside, noName)) {
      int status = customer.post(PUBLIC + token + "/sign", bad).getStatusCode().value();
      assertThat(status).isIn(400, 422);
    }
    assertThat(jdbc.queryForObject("SELECT count(*) FROM document_acknowledgements", Long.class))
        .isZero();
    String docId =
        ok(seller.getRaw(LEADS + "/" + lead + "/documents"))
            .get("documents")
            .get(0)
            .get("publicId")
            .asText();
    // No signed copy before the customer signs (ADR-130).
    assertThat(
            seller.getRaw("/api/v1/generated-documents/" + docId + "/pdf").getStatusCode().value())
        .isEqualTo(422);

    JsonNode done = ok(customer.post(PUBLIC + token + "/sign", sign));
    assertThat(done.get("status").asText()).isEqualTo("SIGNED");
    assertThat(done.get("receipt").get("signerName").asText()).isEqualTo("Iris Customer");
    assertThat(done.get("receipt").get("signature").size()).isEqualTo(2);
    ok(customer.post(PUBLIC + token + "/sign", sign));
    Map<String, Object> evidence =
        jdbc.queryForMap(
            "SELECT kind, signer_name, signature_sha256, consent_text, host(ip_address) AS ip"
                + " FROM document_acknowledgements");
    assertThat(evidence.get("kind")).isEqualTo("SIGNATURE");
    assertThat(evidence.get("signer_name")).isEqualTo("Iris Customer");
    assertThat((String) evidence.get("signature_sha256")).hasSize(64);
    assertThat((String) evidence.get("consent_text"))
        .contains("credit check")
        .contains("sign this document electronically");
    assertThat(evidence.get("ip")).isNotNull();

    // The signed PDF is made as the customer signs and kept with the customer's documents.
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM generated_documents WHERE signed_pdf_file_id IS NOT NULL",
                Long.class))
        .isEqualTo(1);
    ResponseEntity<String> pdf = seller.getRaw("/api/v1/generated-documents/" + docId + "/pdf");
    assertThat(pdf.getStatusCode().value()).isEqualTo(200);
    assertThat(pdf.getBody()).startsWith("%PDF-1.4").contains("(Iris Customer)").contains("%%EOF");
    assertThat(pdf.getHeaders().getFirst("Content-Disposition")).startsWith("attachment");
    assertThat(pdf.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(pdf.getHeaders().getFirst("Cache-Control")).contains("no-store");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE action = 'DOCUMENT_DOWNLOADED'", Long.class))
        .isEqualTo(1);
    // A salesperson who cannot see the lead cannot download its documents.
    HttpSession other = as("cd.other" + run + "@example.test", "SALES_EXECUTIVE");
    assertThat(
            other.getRaw("/api/v1/generated-documents/" + docId + "/pdf").getStatusCode().value())
        .isEqualTo(404);
    // A copy lost from the store is made again from the frozen record on the next download.
    jdbc.update("UPDATE generated_documents SET signed_pdf_file_id = NULL");
    assertThat(seller.getRaw("/api/v1/generated-documents/" + docId + "/pdf").getBody())
        .startsWith("%PDF-1.4");

    JsonNode card = ok(seller.getRaw(LEADS + "/" + lead + "/documents"));
    assertThat(card.get("idd").get("status").asText()).isEqualTo("SIGNED");
    assertThat(card.get("idd").path("validUntil").asText()).isNotBlank();
    assertThat(card.get("finance").get("canStart").asBoolean()).isTrue();
    JsonNode ev = card.get("documents").get(0).get("evidence");
    assertThat(ev.get("kind").asText()).isEqualTo("SIGNATURE");
    assertThat(ev.get("signature").size()).isEqualTo(2);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM lead_messages WHERE body LIKE 'The customer signed%'",
                Long.class))
        .isEqualTo(1);
    assertThat(
            financeStatus(seller, lead, "IN_PROGRESS", card.get("finance").get("version").asLong())
                .get("status")
                .asText())
        .isEqualTo("IN_PROGRESS");
  }

  @Test
  @DisplayName("finance cannot start until the IDD is acknowledged, then follows its statuses")
  void financeGate() throws Exception {
    String lead = lead(seller);
    JsonNode refused = financeStatus(seller, lead, "IN_PROGRESS", 0);
    assertThat(refused.get("code").asText()).isEqualTo("IDD_NOT_ACKNOWLEDGED");

    String token = tokenOf(ok(seller.post(LEADS + "/" + lead + "/idd", Map.of("channel", "LINK"))));
    HttpSession customer = asAnonymous();
    ok(customer.getRaw(PUBLIC + token));
    ok(customer.post(PUBLIC + token + "/acknowledge", Map.of("consent", true)));

    JsonNode started = financeStatus(seller, lead, "IN_PROGRESS", 0);
    assertThat(started.get("status").asText()).isEqualTo("IN_PROGRESS");
    assertThat(started.get("next"))
        .extracting(JsonNode::asText)
        .containsExactly("APPROVED", "DECLINED", "WITHDRAWN");
    // A stale version is refused; a move that does not exist is refused.
    assertThat(
            seller
                .post(
                    LEADS + "/" + lead + "/finance-application/status",
                    Map.of("status", "APPROVED", "version", 0))
                .getStatusCode()
                .value())
        .isEqualTo(412);
    assertThat(
            financeStatus(seller, lead, "NOT_STARTED", started.get("version").asLong())
                .get("code")
                .asText())
        .isEqualTo("INVALID_TRANSITION");

    JsonNode approved = financeStatus(seller, lead, "APPROVED", started.get("version").asLong());
    assertThat(approved.get("status").asText()).isEqualTo("APPROVED");
    assertThat(approved.get("history")).hasSize(2);
    assertThat(
            jdbc.queryForObject(
                "SELECT idd_acknowledgement_id IS NOT NULL FROM finance_applications",
                Boolean.class))
        .isTrue();
    assertThatThrownBy(() -> jdbc.update("UPDATE finance_application_history SET note = 'x'"))
        .hasMessageContaining("append-only");
  }

  @Test
  @DisplayName("re-sending revokes the old link; cancelling revokes all; unknown links say nothing")
  void linkSecurity() throws Exception {
    String lead = lead(seller);
    JsonNode first = ok(seller.post(LEADS + "/" + lead + "/idd", Map.of("channel", "LINK")));
    String oldToken = tokenOf(first);
    JsonNode second = ok(seller.post(LEADS + "/" + lead + "/idd", Map.of("channel", "WHATSAPP")));
    String newToken = tokenOf(second);
    assertThat(second.get("whatsappText").asText()).contains(newToken);
    // Same issued document, a fresh link.
    assertThat(second.get("document").get("publicId").asText())
        .isEqualTo(first.get("document").get("publicId").asText());

    HttpSession customer = asAnonymous();
    ResponseEntity<String> revoked = customer.getRaw(PUBLIC + oldToken);
    ResponseEntity<String> unknown = customer.getRaw(PUBLIC + "A".repeat(43));
    ResponseEntity<String> malformed = customer.getRaw(PUBLIC + "nope");
    for (ResponseEntity<String> r : List.of(revoked, unknown, malformed)) {
      assertThat(r.getStatusCode().value()).isEqualTo(400);
      assertThat(code(r)).isEqualTo("INVALID_TOKEN");
    }
    assertThat(revoked.getBody()).doesNotContain("Ada").doesNotContain("IDD-");
    ok(customer.getRaw(PUBLIC + newToken));

    ok(
        seller.post(
            "/api/v1/generated-documents/"
                + first.get("document").get("publicId").asText()
                + "/cancel",
            Map.of("reason", "Sent to the wrong address")));
    assertThat(customer.getRaw(PUBLIC + newToken).getStatusCode().value()).isEqualTo(400);
    assertThat(
            ok(seller.getRaw(LEADS + "/" + lead + "/documents")).get("idd").get("status").asText())
        .isEqualTo("NOT_SENT");
  }

  @Test
  @DisplayName("an emailed IDD goes through the lead conversation without storing the link")
  void emailNeverStoresTheLink() throws Exception {
    String lead = lead(seller);
    JsonNode issued = ok(seller.post(LEADS + "/" + lead + "/idd", Map.of("channel", "EMAIL")));
    assertThat(issued.path("link").isMissingNode() || issued.path("link").isNull()).isTrue();
    String body =
        jdbc.queryForObject(
            "SELECT body FROM lead_messages WHERE channel = 'EMAIL' ORDER BY id DESC LIMIT 1",
            String.class);
    assertThat(body).contains("[secure link]").doesNotContain("/d/");
    JsonNode delivery =
        ok(seller.getRaw(LEADS + "/" + lead + "/documents"))
            .get("documents")
            .get(0)
            .get("deliveries")
            .get(0);
    assertThat(delivery.get("channel").asText()).isEqualTo("EMAIL");
    assertThat(delivery.get("recipient").asText()).isEqualTo("ada" + run + "@example.test");
  }

  @Test
  @DisplayName("a finance message is refused until its fields are complete, then sent")
  void templateMessage() throws Exception {
    String lead = lead(seller);
    ResponseEntity<String> missing =
        seller.post(
            LEADS + "/" + lead + "/template-messages",
            Map.of("templateCode", "FINANCE_APPROVED", "values", Map.of("monthlyPayment", "122")));
    assertThat(missing.getStatusCode().value()).isEqualTo(422);

    JsonNode sent =
        ok(
            seller.post(
                LEADS + "/" + lead + "/template-messages",
                Map.of(
                    "templateCode",
                    "FINANCE_APPROVED",
                    "values",
                    Map.of("monthlyPayment", "122", "financeTerm", "48", "apr", "9.9"))));
    assertThat(sent.get("templateCode").asText()).isEqualTo("FINANCE_APPROVED");
    String text =
        jdbc.queryForObject(
            "SELECT rendered_text FROM document_deliveries WHERE template_code = 'FINANCE_APPROVED'",
            String.class);
    assertThat(text).contains("£122.00").contains("48").contains("9.9%");
    assertThat(
            seller
                .post(
                    LEADS + "/" + lead + "/template-messages",
                    Map.of("templateCode", "DOCUMENT_LINK", "values", Map.of()))
                .getStatusCode()
                .value())
        .isEqualTo(422);
  }

  @Test
  @DisplayName(
      "board markers show each card's IDD and finance state, only for leads the member may see")
  void boardMarkers() throws Exception {
    String lead = lead(seller);
    HttpSession manager = as("cd.bm" + run + "@example.test", "SALES_MANAGER");
    // A different customer, so the two enquiries are not matched as one.
    String managersLead =
        ok(manager.post(
                LEADS,
                Map.of(
                    "firstName",
                    "Grace",
                    "lastName",
                    "Hopper" + run,
                    "email",
                    "grace" + run + "@example.test",
                    "sourceCode",
                    "CARGURUS")))
            .get("publicId")
            .asText();
    assertThat(managersLead).isNotEqualTo(lead);
    String markers = "/api/v1/crm/board/document-markers";

    JsonNode before =
        ok(seller.post(markers, Map.of("leads", java.util.List.of(lead, managersLead, "junk"))));
    assertThat(before).hasSize(1);
    assertThat(before.get(0).get("leadPublicId").asText()).isEqualTo(lead);
    assertThat(before.get(0).get("idd").asText()).isEqualTo("NOT_SENT");
    assertThat(before.get(0).get("finance").asText()).isEqualTo("NOT_STARTED");

    ok(seller.post(LEADS + "/" + lead + "/idd", Map.of("channel", "LINK")));
    JsonNode sent =
        ok(manager.post(markers, Map.of("leads", java.util.List.of(lead, managersLead))));
    assertThat(sent).hasSize(2);
    JsonNode mine =
        sent.get(0).get("leadPublicId").asText().equals(lead) ? sent.get(0) : sent.get(1);
    assertThat(mine.get("idd").asText()).isEqualTo("SENT");
    assertThat(mine.hasNonNull("iddAt")).isTrue();

    HttpSession reception = as("cd.bmr" + run + "@example.test", "RECEPTIONIST");
    int refused =
        reception.post(markers, Map.of("leads", java.util.List.of(lead))).getStatusCode().value();
    assertThat(refused).isIn(200, 403);
    if (refused == 200) {
      assertThat(ok(reception.post(markers, Map.of("leads", java.util.List.of(lead))))).isEmpty();
    }
  }

  @Test
  @DisplayName(
      "a salesperson reaches only their own leads; roles without the capability are refused")
  void permissions() throws Exception {
    HttpSession manager = as("cd.mgr" + run + "@example.test", "SALES_MANAGER");
    String managersLead = lead(manager);
    assertThat(seller.getRaw(LEADS + "/" + managersLead + "/documents").getStatusCode().value())
        .isEqualTo(404);
    assertThat(
            seller
                .post(LEADS + "/" + managersLead + "/idd", Map.of("channel", "LINK"))
                .getStatusCode()
                .value())
        .isEqualTo(404);
    ok(manager.getRaw(LEADS + "/" + managersLead + "/documents"));

    HttpSession reception = as("cd.rec" + run + "@example.test", "RECEPTIONIST");
    assertThat(
            reception
                .post(LEADS + "/" + managersLead + "/idd", Map.of("channel", "LINK"))
                .getStatusCode()
                .value())
        .isEqualTo(403);
    assertThat(
            asAnonymous().getRaw(LEADS + "/" + managersLead + "/documents").getStatusCode().value())
        .isIn(401, 403);
  }

  @Test
  @DisplayName("another dealership cannot reach the lead's documents or the customer's repository")
  void isolation() throws Exception {
    HttpSession manager = as("cd.iso" + run + "@example.test", "SALES_MANAGER");
    String lead = lead(manager);
    String customer =
        ok(manager.getRaw(LEADS + "/" + lead + "/documents")).get("customerPublicId").asText();
    ok(manager.getRaw("/api/v1/crm/customers/" + customer + "/documents"));

    SecondDealership.Ids other = dealerships.create();
    String name = "cd.other" + run;
    users.createActiveIn(other.id(), name + "@example.test", "SALES_MANAGER");
    HttpSession them = asAnonymous();
    them.login(name + "@example.test", TestUserFactory.PASSWORD);
    assertThat(them.getRaw(LEADS + "/" + lead + "/documents").getStatusCode().value())
        .isEqualTo(404);
    assertThat(
            them.post(LEADS + "/" + lead + "/idd", Map.of("channel", "LINK"))
                .getStatusCode()
                .value())
        .isEqualTo(404);
    assertThat(
            them.getRaw("/api/v1/crm/customers/" + customer + "/documents").getStatusCode().value())
        .isEqualTo(404);
  }
}
