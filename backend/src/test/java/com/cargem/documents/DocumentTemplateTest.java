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

/**
 * The template catalogue end to end: starter seeding, versioning, preview, permissions and
 * dealership isolation (ADR-121, EP-DOC-001…005; TST-DOC-001, TST-DOC-009).
 */
@Tag("security")
class DocumentTemplateTest extends IntegrationTestBase {

  private static final String BASE = "/api/v1/document-templates";
  private static final AtomicInteger RUN = new AtomicInteger();

  @Autowired private SecondDealership dealerships;

  @BeforeEach
  void setUp() {
    dealerships.removeAllButCargem();
    // TRUNCATE users CASCADE above also empties the versions (created_by); start the catalogue
    // afresh.
    jdbc.execute("TRUNCATE TABLE document_templates CASCADE");
  }

  @AfterEach
  void tearDown() {
    dealerships.removeAllButCargem();
  }

  private JsonNode json(org.springframework.http.ResponseEntity<String> r) throws Exception {
    assertThat(r.getStatusCode().value()).as(r.getBody()).isEqualTo(200);
    return mapper.readTree(r.getBody());
  }

  private long idOf(HttpSession s, String code) throws Exception {
    for (JsonNode t : json(s.getRaw(BASE)).get("templates")) {
      if (t.get("code").asText().equals(code)) {
        return t.get("id").asLong();
      }
    }
    throw new AssertionError(code + " not in the catalogue");
  }

  @Test
  @DisplayName("the starter catalogue is seeded once, with the IDD and its link email")
  void starterCatalogue() throws Exception {
    HttpSession admin = as("dt.admin" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    JsonNode list = json(admin.getRaw(BASE)).get("templates");
    assertThat(list).hasSize(11);
    json(admin.getRaw(BASE));
    assertThat(json(admin.getRaw(BASE)).get("templates")).hasSize(11);

    JsonNode idd = json(admin.getRaw(BASE + "/" + idOf(admin, "IDD")));
    assertThat(idd.get("kind").asText()).isEqualTo("DOCUMENT");
    assertThat(idd.get("deliveryTemplateCode").asText()).isEqualTo("DOCUMENT_LINK");
    assertThat(idd.get("current").get("acknowledgementRequired").asBoolean()).isTrue();
    assertThat(idd.get("current").get("consentText").asText())
        .contains("not an approval of finance");

    JsonNode invoice = json(admin.getRaw(BASE + "/" + idOf(admin, "FINAL_INVOICE")));
    assertThat(invoice.get("unavailableReason").asText()).contains("OD-002");
  }

  @Test
  @DisplayName(
      "editing creates version 2; version 1 stays readable and cannot be changed in the database")
  void versioning() throws Exception {
    HttpSession admin = as("dt.v" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    long id = idOf(admin, "FOLLOW_UP");
    JsonNode before = json(admin.getRaw(BASE + "/" + id));
    Map<String, Object> content =
        Map.of(
            "subject", "Checking in from {{dealership.name}}",
            "body", "Hello {{customer.firstName}},\n\n{{message}}",
            "fields",
                List.of(
                    Map.of(
                        "key",
                        "message",
                        "label",
                        "Message",
                        "type",
                        "MULTILINE",
                        "required",
                        true)),
            "changeNote", "Shorter greeting");
    JsonNode after =
        json(
            admin.patch(
                BASE + "/" + id,
                Map.of("version", before.get("version").asLong(), "content", content)));
    assertThat(after.get("current").get("versionNo").asInt()).isEqualTo(2);

    JsonNode history = json(admin.getRaw(BASE + "/" + id + "/versions")).get("versions");
    assertThat(history).hasSize(2);
    assertThat(history.get(1).get("body").asText()).contains("Kind regards");

    // A stale version is refused.
    assertThat(
            admin
                .patch(
                    BASE + "/" + id,
                    Map.of("version", before.get("version").asLong(), "active", false))
                .getStatusCode()
                .value())
        .isEqualTo(412);

    assertThatThrownBy(
            () ->
                jdbc.update(
                    "UPDATE document_template_versions SET body = 'x' WHERE template_id = ?", id))
        .hasMessageContaining("immutable");
  }

  @Test
  @DisplayName("a body with a placeholder that matches no field is refused")
  void unknownPlaceholderRefused() throws Exception {
    HttpSession admin = as("dt.p" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    long id = idOf(admin, "FOLLOW_UP");
    long version = json(admin.getRaw(BASE + "/" + id)).get("version").asLong();
    var r =
        admin.patch(
            BASE + "/" + id,
            Map.of(
                "version",
                version,
                "content",
                Map.of("subject", "Hi", "body", "{{nonsense}}", "fields", List.of())));
    assertThat(r.getStatusCode().value()).isEqualTo(422);
    assertThat(r.getBody()).contains("{{nonsense}}");
  }

  @Test
  @DisplayName("the preview says Required fields completed only when every staff field is valid")
  void preview() throws Exception {
    HttpSession sales = as("dt.s" + RUN.incrementAndGet() + "@example.test", "SALES_EXECUTIVE");
    long id = idOf(sales, "FINANCE_APPROVED");
    JsonNode partial =
        json(
            sales.post(
                BASE + "/" + id + "/preview", Map.of("values", Map.of("monthlyPayment", "122"))));
    assertThat(partial.get("complete").asBoolean()).isFalse();
    assertThat(partial.get("html").asText()).contains("[APR (%)]");

    JsonNode full =
        json(
            sales.post(
                BASE + "/" + id + "/preview",
                Map.of(
                    "values", Map.of("monthlyPayment", "122", "financeTerm", "48", "apr", "0.9"))));
    assertThat(full.get("complete").asBoolean()).isTrue();
    assertThat(full.get("html").asText())
        .contains("Monthly payment: £122.00")
        .contains("Finance term: 48 months")
        .contains("APR: 0.9%");
  }

  @Test
  @DisplayName("only template managers edit; readers read; anonymous is refused")
  void permissions() throws Exception {
    int run = RUN.incrementAndGet();
    HttpSession admin = as("dt.a" + run + "@example.test", "SYSTEM_ADMIN");
    long id = idOf(admin, "FOLLOW_UP");
    for (String role : new String[] {"SALES_EXECUTIVE", "SALES_MANAGER", "FINANCE_OFFICER"}) {
      HttpSession s = as("dt." + role.toLowerCase() + run + "@example.test", role);
      assertThat(s.getRaw(BASE).getStatusCode().value()).as(role).isEqualTo(200);
      assertThat(
              s.patch(BASE + "/" + id, Map.of("version", 0, "active", false))
                  .getStatusCode()
                  .value())
          .as(role)
          .isEqualTo(403);
      assertThat(s.post(BASE, newTemplate()).getStatusCode().value()).as(role).isEqualTo(403);
    }
    HttpSession reception = as("dt.r" + run + "@example.test", "RECEPTIONIST");
    assertThat(reception.getRaw(BASE).getStatusCode().value()).isEqualTo(403);
    assertThat(asAnonymous().getRaw(BASE).getStatusCode().value()).isIn(401, 403);
  }

  private static Map<String, Object> newTemplate() {
    return Map.of(
        "code", "THANK_YOU",
        "name", "Thank you",
        "category", "NOTIFICATION",
        "kind", "MESSAGE",
        "content",
            Map.of(
                "subject", "Thank you",
                "body", "Thank you, {{customer.firstName}}.",
                "fields", List.of()));
  }

  @Test
  @DisplayName("a template manager can add a template to the catalogue")
  void create() throws Exception {
    HttpSession admin = as("dt.n" + RUN.incrementAndGet() + "@example.test", "SYSTEM_ADMIN");
    JsonNode created = json(admin.post(BASE, newTemplate()));
    assertThat(created.get("code").asText()).isEqualTo("THANK_YOU");
    assertThat(created.get("current").get("versionNo").asInt()).isEqualTo(1);
    assertThat(json(admin.getRaw(BASE)).get("templates")).hasSize(12);
    assertThat(admin.post(BASE, newTemplate()).getStatusCode().value()).isEqualTo(422);
  }

  @Test
  @DisplayName("another dealership has its own catalogue and cannot reach ours")
  void isolation() throws Exception {
    int run = RUN.incrementAndGet();
    HttpSession cargem = as("dt.c" + run + "@example.test", "SYSTEM_ADMIN");
    long ours = idOf(cargem, "IDD");
    SecondDealership.Ids other = dealerships.create();
    String name = "dt.o" + run;
    users.createActiveIn(other.id(), name + "@example.test", "SYSTEM_ADMIN");
    HttpSession them = asAnonymous();
    them.login(name + "@example.test", TestUserFactory.PASSWORD);
    assertThat(json(them.getRaw(BASE)).get("templates")).hasSize(11);
    assertThat(idOf(them, "IDD")).isNotEqualTo(ours);
    assertThat(them.getRaw(BASE + "/" + ours).getStatusCode().value()).isEqualTo(404);
    assertThat(them.post(BASE + "/" + ours + "/preview", Map.of()).getStatusCode().value())
        .isEqualTo(404);
  }
}
