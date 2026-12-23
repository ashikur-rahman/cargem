package com.cargem.integration.internal.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.util.Properties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * MimeReader's defences against a message that would otherwise jam the mailbox reader (code review
 * finding 4): a control character the database cannot store, and a hostile body that took quadratic
 * time to flatten.
 */
class MimeReaderTest {

  private static byte[] message(String subject, String contentType, String body) throws Exception {
    MimeMessage m = new MimeMessage(Session.getInstance(new Properties()));
    m.setFrom("sender@example.com");
    m.setSubject(subject, "UTF-8");
    m.setContent(body, contentType);
    m.saveChanges();
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    m.writeTo(out);
    return out.toByteArray();
  }

  @Test
  @DisplayName("a NUL in the subject is stripped so a text column can store it, keeping the rest")
  void subjectControlCharacterIsRemoved() throws Exception {
    byte[] raw = message("Enquiry\u0000 about a \u0000Focus", "text/plain; charset=UTF-8", "Hi");
    MailMessage mail = MimeReader.read(raw);
    assertThat(mail.subject()).doesNotContain("\u0000").contains("Enquiry").contains("Focus");
  }

  @Test
  @DisplayName("a NUL in the body is stripped from the extracted text")
  void bodyControlCharacterIsRemoved() throws Exception {
    byte[] raw = message("Hello", "text/plain; charset=UTF-8", "Call me\u0000 on 07700 900900");
    MailMessage mail = MimeReader.read(raw);
    assertThat(mail.text()).doesNotContain("\u0000").contains("07700 900900");
  }

  @Test
  @DisplayName("a huge run of '<' in an HTML body is flattened in linear time, not quadratic")
  void hostileHtmlIsFlattenedQuickly() {
    String hostile = "<".repeat(300_000);
    assertTimeoutPreemptively(
        Duration.ofSeconds(5),
        () -> {
          String text = MimeReader.htmlToText(hostile);
          assertThat(text.length()).isLessThanOrEqualTo(500_000);
        });
  }

  @Test
  @DisplayName("ordinary HTML still becomes readable text with the tags removed")
  void ordinaryHtmlConverts() {
    String text = MimeReader.htmlToText("<p>Hi <b>Sam</b>,</p><p>I want the <i>Focus</i>.</p>");
    assertThat(text).contains("Hi").contains("Sam").contains("Focus").doesNotContain("<");
  }
}
