package com.cargem.crm.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** ADR-100: the email markup renders formatting and nothing else a user types. */
class EmailMarkupTest {

  @Test
  void bold_italic_underline_and_a_link_become_html() {
    String html =
        EmailMarkup.toHtml("Hello **Rosa**, *thanks* __today__ [see it](https://cargem.co.uk/a)");

    assertThat(html)
        .contains("Hello <strong>Rosa</strong>, <em>thanks</em> <u>today</u> ")
        .contains("<a href=\"https://cargem.co.uk/a\">see it</a>");
  }

  @Test
  void typed_html_is_escaped_never_passed_through() {
    String html = EmailMarkup.toHtml("<script>alert(1)</script> & <b onclick=\"x\">");

    assertThat(html)
        .doesNotContain("<script>")
        .doesNotContain("<b ")
        .contains("&lt;script&gt;alert(1)&lt;/script&gt; &amp; &lt;b onclick=&quot;x&quot;&gt;");
  }

  @Test
  void only_http_links_are_links() {
    String html =
        EmailMarkup.toHtml("[click](javascript:alert(1)) [x](https://a.test/\"onmouseover)");

    assertThat(html).doesNotContain("<a ").contains("[click](javascript:alert(1))");
  }

  @Test
  void lists_paragraphs_and_line_breaks() {
    String markup = "Dear Rosa\nThank you.\n\n- Service history\n- Two keys\n\n1. Visit\n2. Drive";

    assertThat(EmailMarkup.toHtml(markup))
        .contains("<p style=\"margin:0 0 12px\">Dear Rosa<br>Thank you.</p>")
        .contains("<li>Service history</li><li>Two keys</li></ul>")
        .contains("<li>Visit</li><li>Drive</li></ol>");
    assertThat(EmailMarkup.toPlain(markup))
        .isEqualTo("Dear Rosa\nThank you.\n\n• Service history\n• Two keys\n\n1. Visit\n2. Drive");
  }

  @Test
  void escaped_and_unclosed_markers_stay_literal() {
    assertThat(EmailMarkup.toPlain("2 \\* 3 = 6, john\\_smith, **open"))
        .isEqualTo("2 * 3 = 6, john_smith, **open");
    assertThat(EmailMarkup.toHtml("\\- not a list")).doesNotContain("<ul").contains("- not a list");
  }

  @Test
  void the_plain_part_shows_a_link_address() {
    assertThat(EmailMarkup.toPlain("See **[the car](https://cargem.co.uk/c)**"))
        .isEqualTo("See the car (https://cargem.co.uk/c)");
  }
}
