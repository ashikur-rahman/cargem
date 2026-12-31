package com.cargem.integration.internal.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * No email may take long to read (INT-R-52, ADR-167): every lead email waits for the one being
 * read, and anyone can write to the mailbox. Each text here took a former version minutes or more;
 * read once through, it takes a fraction of a second.
 */
class EmailReadingTimeTest {

  private static final Duration LIMIT = Duration.ofSeconds(4);
  private static final int LETTERS = 100_000;

  /** Who the text comes from and its subject: between them they reach every parser rule. */
  private static final String[][] MAILS = {
    {"noreply@theaacars.com", "Hiltop Motors, you've got a new lead"},
    {"no-reply@autotrader.co.uk", "You have a new online lead via Autotrader"},
    {"noreply@clickdealer.co.uk", "A customer made a reservation"},
    {"someone@example.test", "FW: Hello"}
  };

  /** What stands before a run, what the run repeats, and what ends it. */
  private static final String[][] RUNS = {
    {"", "\n", "x"},
    {"", "\u2028", "x"},
    {"", "a", ""},
    {"", "a@", ""},
    {"", "Email ", ""},
    {"", "Reg ", "x"},
    {"", "<https://", ""},
    {"", "[https://", ""},
    {"", "<mailto:", "x"},
    {"", "(tel:", ""},
    {"(tel:1", " ", "x"},
    {"Name: x", " ", "x"},
    {"Phone: 1", " ", "x"},
    {"Phone: 1", "\n", "x"},
    {"Email: a@", ".", "@"},
    {"== ", " ", "x"},
    {"* ", " ", "x"},
    {"Reservation Amount: ", "\t", "x"},
    {"From: ", "a", "\nSubject: x\n"},
    {"From: a@b.c\nSent: x\nSubject: ", " ", "x"}
  };

  @Test
  @DisplayName("a text with a long run of anything is read in a moment, whoever sent it")
  void texts() {
    for (String[] run : RUNS) {
      String text = run[0] + run[1].repeat(LETTERS / run[1].length()) + run[2];
      for (String[] from : MAILS) {
        MailMessage mail = new MailMessage("<a@b>", from[0], from[1], null, text);
        inTime(
            show(run) + " from " + from[0],
            () -> {
              LeadEmailParsers.parse(mail);
              LeadEmailParsers.suggest(mail);
              LeadEmailParsers.reservation(mail);
              LeadEmailParsers.readableText(mail);
              LeadEmailParsers.earlierTexts(mail);
            });
      }
    }
  }

  @Test
  @DisplayName("so is an HTML part, however its tags are left open")
  void html() {
    for (String tag :
        new String[] {
          "<",
          "<script>",
          "<head",
          "<style><",
          "<br ",
          "<a ",
          "<a href=",
          "<a href='mailto:a",
          "<a href='tel:1'>",
          "</a>",
          "&",
          "\n "
        }) {
      inTime(tag, () -> MimeReader.htmlToText(tag.repeat(400_000 / tag.length()) + "x"));
    }
  }

  @Test
  @DisplayName("and an email put together unlike any real one is read or refused in a moment")
  void structures() {
    String mixed = "Content-Type: multipart/mixed; boundary=\"b\"\n\n";
    Map<String, String> emails = new LinkedHashMap<>();
    emails.put("parts without end", mixed + "--b\n\nx\n".repeat(300_000));
    StringBuilder nested = new StringBuilder();
    for (int i = 0; i < 2_000; i++) {
      nested.append("Content-Type: multipart/mixed; boundary=\"b" + i + "\"\n\n--b" + i + "\n");
    }
    emails.put("parts within parts", nested + "\n" + "x\n".repeat(400_000));
    emails.put("no boundary named", "Content-Type: multipart/mixed\n\n--" + "a".repeat(1_000_000));
    emails.put(
        "long boundaries",
        mixed
            + ("--b\nContent-Type: multipart/mixed; boundary=\"" + "a".repeat(9_000) + "\"\n\nx\n")
                .repeat(1_000));
    emails.put("a part of headers", mixed + "--b\n" + "a:\n".repeat(3_000_000) + "\nx\n--b--\n");
    emails.put("a folded type", mixed + "--b\nContent-Type: a" + "\n x".repeat(300_000) + "\n\nx");
    emails.put("a folded subject", "Subject: a" + "\n x".repeat(80_000) + "\n\nx");
    emails.put("senders without end", "From: " + "a@b, ".repeat(50_000) + "\n\nx");
    emails.put(
        "quoted line ends",
        "Content-Transfer-Encoding: quoted-printable\n\n" + "=\n".repeat(200_000));
    emails.forEach(
        (name, email) ->
            inTime(
                name,
                () -> {
                  try {
                    assertThat(MimeReader.read(email.getBytes(StandardCharsets.UTF_8))).isNotNull();
                  } catch (MimeReader.UnreadableMessage refused) {
                    assertThat(refused).hasMessageContaining("message");
                  }
                }));
  }

  private static void inTime(String what, org.junit.jupiter.api.function.Executable reading) {
    assertTimeoutPreemptively(LIMIT, reading, what);
  }

  private static String show(String[] run) {
    return '"' + String.join("|", run).replace("\n", "\\n").replace("\t", "\\t") + '"';
  }
}
