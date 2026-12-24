package com.cargem.integration.internal.email;

import jakarta.mail.BodyPart;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * Decodes a raw RFC 822 message: transfer encodings (quoted-printable, base64) and charsets (utf-8,
 * iso-8859-1, windows-1252, windows-1256…) are Jakarta Mail's job. Prefers {@code text/plain};
 * falls back to the HTML part with tags removed. Attachments are ignored here and kept only in the
 * stored original.
 */
public final class MimeReader {

  private static final Session SESSION = Session.getInstance(new Properties());
  private static final Pattern SCRIPT_STYLE =
      Pattern.compile("(?is)<(script|style|head)[^>]*>.*?</\\1>");
  private static final Pattern BREAK =
      Pattern.compile("(?i)<br\\s*/?>|</(p|div|tr|li|h\\d|table)>");
  private static final Pattern LINK =
      Pattern.compile(
          "(?is)<a\\s[^>]*href\\s*=\\s*[\"']((?:mailto|tel):[^\"']+)[\"'][^>]*>(.*?)</a>");

  /**
   * PostgreSQL text columns reject U+0000; we also cap length defensively (code review finding 4).
   */
  private static final int MAX_TEXT = 200_000;

  /** An HTML part longer than this is truncated before flattening, to bound the work. */
  private static final int MAX_HTML = 500_000;

  private MimeReader() {}

  /** Thrown when the bytes are not a readable message. */
  public static final class UnreadableMessage extends Exception {
    public UnreadableMessage(String message, Throwable cause) {
      super(message, cause);
    }
  }

  public static MailMessage read(byte[] raw) throws UnreadableMessage {
    try {
      MimeMessage message = new MimeMessage(SESSION, new ByteArrayInputStream(raw));
      String from = null;
      var senders = message.getFrom();
      if (senders != null && senders.length > 0 && senders[0] instanceof InternetAddress a) {
        from = a.getAddress() == null ? null : a.getAddress().toLowerCase(Locale.ROOT);
      }
      Instant sent = message.getSentDate() == null ? null : message.getSentDate().toInstant();
      String[] plain = new String[1];
      String[] html = new String[1];
      collect(message, plain, html);
      String text = clean(plain[0] != null ? plain[0] : html[0] != null ? htmlToText(html[0]) : "");
      return new MailMessage(
          message.getMessageID(),
          from,
          clean(message.getSubject()),
          sent,
          text.replace("\r\n", "\n").replace(' ', ' '));
    } catch (MessagingException | IOException | RuntimeException ex) {
      throw new UnreadableMessage("The message could not be read", ex);
    }
  }

  private static void collect(Part part, String[] plain, String[] html)
      throws MessagingException, IOException {
    if (Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition())) {
      return;
    }
    if (part.isMimeType("text/plain") && plain[0] == null) {
      plain[0] = String.valueOf(part.getContent());
    } else if (part.isMimeType("text/html") && html[0] == null) {
      html[0] = String.valueOf(part.getContent());
    } else if (part.isMimeType("multipart/*")) {
      Multipart multipart = (Multipart) part.getContent();
      for (int i = 0; i < multipart.getCount(); i++) {
        BodyPart child = multipart.getBodyPart(i);
        collect(child, plain, html);
      }
    } else if (part.isMimeType("message/rfc822") && part instanceof Message) {
      collect((Part) part.getContent(), plain, html);
    }
  }

  /** Text only: tags dropped, common entities decoded. The result is never rendered as HTML. */
  static String htmlToText(String html) {
    if (html.length() > MAX_HTML) {
      html = html.substring(0, MAX_HTML);
    }
    String text = SCRIPT_STYLE.matcher(html).replaceAll(" ");
    // Keep mailto:/tel: targets as text, the way a plain-text part shows them ("Call Sam <tel:…>").
    // Web links are dropped: never followed, not needed (INT-R-37).
    text = LINK.matcher(text).replaceAll("$2 \u0001$1\u0002");
    text = BREAK.matcher(text).replaceAll("\n");
    text = stripTags(text).replace('\u0001', '<').replace('\u0002', '>');
    text =
        text.replace("&nbsp;", " ")
            .replace("&pound;", "£")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'");
    return text.replaceAll("[ \\t]+", " ").replaceAll("\\n\\s*\\n+", "\n");
  }

  /**
   * Removes U+0000 and other C0 control characters (keeping tab, newline and carriage return) that
   * a PostgreSQL text column rejects, and caps the length (code review finding 4).
   */
  private static String clean(String s) {
    if (s == null) {
      return null;
    }
    int limit = Math.min(s.length(), MAX_TEXT);
    StringBuilder b = new StringBuilder(limit);
    for (int i = 0; i < limit; i++) {
      char c = s.charAt(i);
      b.append(c == '\t' || c == '\n' || c == '\r' || c >= ' ' ? c : ' ');
    }
    return b.toString();
  }

  /** Drops HTML tags in one linear pass; a regexp did this in quadratic time on a hostile body. */
  private static String stripTags(String html) {
    StringBuilder out = new StringBuilder(html.length());
    boolean inTag = false;
    for (int i = 0; i < html.length(); i++) {
      char c = html.charAt(i);
      if (c == '<') {
        inTag = true;
        out.append(' ');
      } else if (c == '>') {
        inTag = false;
      } else if (!inTag) {
        out.append(c);
      }
    }
    return out.toString();
  }
}
