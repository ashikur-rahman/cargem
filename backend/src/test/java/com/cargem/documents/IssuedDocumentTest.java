package com.cargem.documents;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.documents.internal.service.DocumentExpiryJob;
import com.cargem.support.HttpSession;
import com.cargem.support.IntegrationTestBase;
import com.cargem.support.SecondDealership;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.HashMap;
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
 * Phase 3: documents other than the IDD issued from a lead, signed by the customer, sent again,
 * opened by staff, and expired by the daily job (DOC-01..10, DST-R-1..3; EP-DOC-017, EP-DOC-028).
 */
@Tag("security")
class IssuedDocumentTest extends IntegrationTestBase {

  private static final String LEADS = "/api/v1/crm/leads";
  private static final String PUBLIC = "/api/v1/public/documents/";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;
  @Autowired private DocumentExpiryJob expiry;

  private int run;
  private HttpSession seller;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    jdbc.execute("TRUNCATE TABLE leads, customers RESTART IDENTITY CASCADE");
    jdbc.execute("TRUNCATE TABLE document_templates CASCADE");
    run = RUN.incrementAndGet();
    seller = as("id.seller" + run + "@example.test", "SALES_EXECUTIVE");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private JsonNode ok(ResponseEntity<String> r) throws Exception {
    assertThat(r.getStatusCode().value()).as(r.getBody()).isIn(200, 201);
    return mapper.readTree(r.getBody());
  }

  private String lead(HttpSession who) throws Exception {
    return ok(who.post(
            LEADS,
            Map.of(
                "firstName",
                "Grace",
                "lastName",
                "Hopper" + run,
                "email",
                "grace" + run + "@example.test",
                "phone",
                "0779588" + String.format("%04d", run),
                "sourceCode",
                "CARGURUS",
                "vehicleRegistration",
                "TY14MAZ")))
        .get("publicId")
        .asText();
  }

  private static String token(JsonNode issued) {
    String link = issued.get("link").asText();
    return link.substring(link.indexOf("/d/") + 3);
  }

  private Map<String, Object> reservation(String channel) {
    Map<String, Object> body = new HashMap<>();
    body.put("templateCode", "RESERVATION_CONFIRMATION");
    body.put("values", Map.of("reservationFee", "250", "reservedUntil", "2026-12-24"));
    body.put("channel", channel);
    return body;
  }

  @Test
  @DisplayName("a reservation confirmation is issued with its fields, signed online, and filed")
  void issueAndSign() throws Exception {
    String lead = lead(seller);
    JsonNode card = ok(seller.getRaw(LEADS + "/" + lead + "/documents"));
    List<String> codes = card.get("documentOptions").findValuesAsText("code");
    assertThat(codes)
        .contains("RESERVATION_CONFIRMATION", "DEPOSIT_RECEIPT", "COLLECTION_CONFIRMATION")
        .doesNotContain("IDD");

    // A missing field is named; nothing is issued.
    Map<String, Object> missing = reservation("LINK");
    missing.put("values", Map.of("reservationFee", "250"));
    ResponseEntity<String> refused = seller.post(LEADS + "/" + lead + "/documents", missing);
    assertThat(refused.getStatusCode().value()).isEqualTo(422);
    assertThat(refused.getBody()).contains("Reserved until");
    assertThat(jdbc.queryForObject("SELECT count(*) FROM generated_documents", Long.class))
        .isZero();

    JsonNode issued = ok(seller.post(LEADS + "/" + lead + "/documents", reservation("LINK")));
    assertThat(issued.get("document").get("reference").asText()).startsWith("RES-");
    assertThat(issued.get("document").get("signatureRequired").asBoolean()).isTrue();
    String text =
        jdbc.queryForObject("SELECT rendered_text FROM generated_documents", String.class);
    assertThat(text).contains("£250.00").contains("TY14MAZ");

    HttpSession customer = asAnonymous();
    String token = token(issued);
    JsonNode page = ok(customer.getRaw(PUBLIC + token));
    assertThat(page.get("signatureRequired").asBoolean()).isTrue();
    Map<String, Object> sign = new HashMap<>();
    sign.put("electronicSignature", true);
    sign.put("consent", true);
    sign.put("signerName", "Grace Hopper");
    sign.put(
        "strokes",
        List.of(
            List.of(
                List.of(10, 10),
                List.of(30, 40),
                List.of(50, 20),
                List.of(70, 60),
                List.of(90, 30),
                List.of(110, 70),
                List.of(130, 40),
                List.of(150, 80),
                List.of(170, 50),
                List.of(190, 90))));
    JsonNode signed = ok(customer.post(PUBLIC + token + "/sign", sign));
    assertThat(signed.get("status").asText()).isEqualTo("SIGNED");

    // Filed on the customer: the repository and the staff copy both show it signed.
    String customerId = card.get("customerPublicId").asText();
    JsonNode repo = ok(seller.getRaw("/api/v1/crm/customers/" + customerId + "/documents"));
    assertThat(repo.get("documents").get(0).get("status").asText()).isEqualTo("SIGNED");
    String docId = issued.get("document").get("publicId").asText();
    JsonNode copy = ok(seller.getRaw("/api/v1/generated-documents/" + docId));
    assertThat(copy.get("blocks").size()).isGreaterThan(1);
    assertThat(copy.get("document").get("evidence").get("signerName").asText())
        .isEqualTo("Grace Hopper");
    assertThat(copy.get("leadPublicId").asText()).isEqualTo(lead);
    // Not the IDD, and not an invoice before invoicing is decided.
    Map<String, Object> idd = reservation("LINK");
    idd.put("templateCode", "IDD");
    assertThat(seller.post(LEADS + "/" + lead + "/documents", idd).getStatusCode().value())
        .isEqualTo(422);
    Map<String, Object> invoice = reservation("LINK");
    invoice.put("templateCode", "FINAL_INVOICE");
    invoice.put("values", Map.of("invoiceTotal", "1000"));
    assertThat(seller.post(LEADS + "/" + lead + "/documents", invoice).getStatusCode().value())
        .isEqualTo(422);
  }

  @Test
  @DisplayName("sending again revokes the old link; a completed document cannot be sent again")
  void sendAgain() throws Exception {
    String lead = lead(seller);
    JsonNode first = ok(seller.post(LEADS + "/" + lead + "/documents", reservation("LINK")));
    String docId = first.get("document").get("publicId").asText();
    Map<String, Object> again = new HashMap<>();
    again.put("documentPublicId", docId);
    again.put("channel", "LINK");
    JsonNode second = ok(seller.post(LEADS + "/" + lead + "/documents", again));
    assertThat(second.get("document").get("publicId").asText()).isEqualTo(docId);
    assertThat(asAnonymous().getRaw(PUBLIC + token(first)).getStatusCode().value()).isEqualTo(400);
    ok(asAnonymous().getRaw(PUBLIC + token(second)));
    assertThat(jdbc.queryForObject("SELECT count(*) FROM generated_documents", Long.class))
        .isEqualTo(1);

    jdbc.update("UPDATE generated_documents SET status = 'SIGNED'");
    assertThat(seller.post(LEADS + "/" + lead + "/documents", again).getStatusCode().value())
        .isEqualTo(422);
  }

  @Test
  @DisplayName("the daily job expires overdue documents and leaves completed ones alone")
  void expiryJob() throws Exception {
    String lead = lead(seller);
    String a =
        ok(seller.post(LEADS + "/" + lead + "/documents", reservation("LINK")))
            .get("document")
            .get("publicId")
            .asText();
    ok(seller.post(LEADS + "/" + lead + "/documents", reservation("LINK")));
    jdbc.update("UPDATE generated_documents SET expires_at = now() - interval '1 day'");
    jdbc.update(
        "UPDATE generated_documents SET status = 'ACKNOWLEDGED' WHERE public_id = ?::uuid", a);
    assertThat(expiry.run()).isEqualTo(1);
    assertThat(
            jdbc.queryForList("SELECT status FROM generated_documents ORDER BY id", String.class))
        .containsExactly("ACKNOWLEDGED", "EXPIRED");
    assertThat(expiry.run()).isZero();
  }

  @Test
  @DisplayName("staff open only copies of leads they can see; other dealerships see nothing")
  void copyVisibility() throws Exception {
    HttpSession manager = as("id.mgr" + run + "@example.test", "SALES_MANAGER");
    String lead = lead(manager);
    String docId =
        ok(manager.post(LEADS + "/" + lead + "/documents", reservation("LINK")))
            .get("document")
            .get("publicId")
            .asText();
    ok(manager.getRaw("/api/v1/generated-documents/" + docId));
    assertThat(seller.getRaw("/api/v1/generated-documents/" + docId).getStatusCode().value())
        .isEqualTo(404);
    assertThat(
            seller
                .post(
                    LEADS + "/" + lead + "/documents",
                    Map.of("documentPublicId", docId, "channel", "LINK"))
                .getStatusCode()
                .value())
        .isEqualTo(404);
    HttpSession reception = as("id.rec" + run + "@example.test", "RECEPTIONIST");
    assertThat(
            reception
                .post(LEADS + "/" + lead + "/documents", reservation("LINK"))
                .getStatusCode()
                .value())
        .isEqualTo(403);
  }
}
