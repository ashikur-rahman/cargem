package com.cargem.documents;

import static org.assertj.core.api.Assertions.assertThat;

import com.cargem.documents.api.TemplateDtos.Field;
import com.cargem.documents.api.TemplateDtos.FieldType;
import com.cargem.documents.internal.service.TemplateEngine;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The logic-less renderer and field checks (ADR-121, TPL-R-2…5; TST-DOC-009). */
class TemplateEngineTest {

  private static final List<Field> FINANCE =
      List.of(
          new Field(
              "monthlyPayment",
              "Monthly payment (£)",
              FieldType.MONEY,
              true,
              null,
              null,
              null,
              null),
          new Field(
              "financeTerm",
              "Finance term (months)",
              FieldType.INTEGER,
              true,
              null,
              null,
              1L,
              120L),
          new Field("apr", "APR (%)", FieldType.PERCENT, true, null, null, null, null));

  private static final String BODY =
      """
      # Good news

      Dear {{customer.firstName}},

      - Monthly payment: **{{monthlyPayment}}**
      - Term: {{financeTerm}} months
      - APR: {{apr}}""";

  @Test
  @DisplayName("an unknown placeholder, a reused key and an unused required field stop a save")
  void definitionProblems() {
    List<Field> fields =
        List.of(
            new Field("amount", "Amount", FieldType.MONEY, true, null, null, null, null),
            new Field("amount", "Amount again", FieldType.TEXT, false, null, null, null, null),
            new Field("unused", "Unused", FieldType.TEXT, true, null, null, null, null));
    List<String> problems =
        TemplateEngine.validateDefinition(
            "MESSAGE", "Hi", "{{amount}} {{madeUp}}", null, fields, false, false, null);
    assertThat(problems)
        .anyMatch(p -> p.contains("{{madeUp}}"))
        .anyMatch(p -> p.contains("used twice"))
        .anyMatch(p -> p.contains("\"Unused\" is not used"));
  }

  @Test
  @DisplayName("a missing or mistyped staff field is named; valid values are put in canonical form")
  void staffValues() {
    var bad = TemplateEngine.check(FINANCE, Map.of("monthlyPayment", "12x", "financeTerm", "500"));
    assertThat(bad.complete()).isFalse();
    assertThat(bad.problems())
        .extracting(p -> p.field())
        .containsExactlyInAnyOrder("monthlyPayment", "financeTerm", "apr");

    var good =
        TemplateEngine.check(
            FINANCE, Map.of("monthlyPayment", "£1,122.5", "financeTerm", "48", "apr", "0.90"));
    assertThat(good.complete()).isTrue();
    assertThat(good.values())
        .containsEntry("monthlyPayment", "1122.50")
        .containsEntry("apr", "0.9");
  }

  @Test
  @DisplayName("the rendered page shows the figures as the customer reads them")
  void renders() {
    var checked =
        TemplateEngine.check(
            FINANCE, Map.of("monthlyPayment", "122", "financeTerm", "48", "apr", "0.9"));
    var r =
        TemplateEngine.resolver(
            Map.of("customer.firstName", "Sam"), FINANCE, checked.values(), false);
    String html = TemplateEngine.renderHtml(BODY, r);
    assertThat(html)
        .contains("<h2>Good news</h2>")
        .contains("<p>Dear Sam,</p>")
        .contains("<li>Monthly payment: <strong>£122.00</strong></li>")
        .contains("<li>APR: 0.9%</li>");
    assertThat(TemplateEngine.renderText(BODY, r))
        .startsWith("GOOD NEWS")
        .contains("- Monthly payment: £122.00");
  }

  @Test
  @DisplayName("markup in a value or in the template text is shown as text, never as markup")
  void escapesEverything() {
    List<Field> f =
        List.of(new Field("note", "Note", FieldType.TEXT, true, null, null, null, null));
    var r =
        TemplateEngine.resolver(
            Map.of(), f, Map.of("note", "<script>alert(1)</script> **x**"), false);
    String html = TemplateEngine.renderHtml("<b>{{note}}</b>", r);
    assertThat(html).doesNotContain("<script>").doesNotContain("<b>").doesNotContain("<strong>");
    assertThat(html).contains("&lt;script&gt;").contains("&lt;b&gt;").contains("**x**");
  }

  @Test
  @DisplayName("the preview marks a field still to complete; the customer's copy leaves it out")
  void gaps() {
    var preview = TemplateEngine.resolver(Map.of(), FINANCE, Map.of(), true);
    assertThat(TemplateEngine.renderHtml("{{apr}}", preview)).contains("[APR (%)]");
    var sent = TemplateEngine.resolver(Map.of(), FINANCE, Map.of(), false);
    assertThat(TemplateEngine.renderHtml("A{{apr}}B", sent)).isEqualTo("<p>AB</p>\n");
  }

  @Test
  @DisplayName("blocks carry headings, bullets, bold and gaps as data, not HTML")
  void blocks() {
    var r = TemplateEngine.resolver(Map.of("customer.firstName", "<Sam>"), FINANCE, Map.of(), true);
    var blocks = TemplateEngine.renderBlocks(BODY, r);
    assertThat(blocks).extracting(b -> b.kind()).containsExactly("HEADING", "PARAGRAPH", "BULLETS");
    assertThat(blocks.get(1).items().get(0)).anyMatch(s -> s.text().equals("<Sam>"));
    var first = blocks.get(2).items().get(0);
    assertThat(first)
        .anyMatch(s -> s.bold() && s.missing() && s.text().equals("[Monthly payment (£)]"));
  }
}
