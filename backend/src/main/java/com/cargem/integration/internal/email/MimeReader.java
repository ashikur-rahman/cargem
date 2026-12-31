package com.cargem.integration.internal.email;

import jakarta.mail.BodyPart;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.ContentType;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeUtility;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Decodes a raw RFC 822 message: transfer encodings (quoted-printable, base64) and charsets (utf-8,
 * iso-8859-1, windows-1252, windows-1256…) are Jakarta Mail's job. Prefers {@code text/plain};
 * falls back to the HTML part with tags removed. Attachments are ignored here and kept only in the
 * stored original.
 *
 * <p>Anyone may write to the mailbox, and every lead email waits for the one being read, so no text
 * may take long (ADR-167): each step goes through the text once, and a message put together unlike
 * any real email is not read.
 */
public final class MimeReader {

  private static final Session SESSION = Session.getInstance(new Properties());
  private static final Pattern BREAK =
      Pattern.compile("(?i)<br\\s*+/?>|</(?:p|div|tr|li|h\\d|table)>");
  private static final Pattern LINK_TARGET =
      Pattern.compile("(?i)href\\s*+=\\s*+[\"']((?:mailto|tel):[^\"']++)[\"']");

  /**
   * PostgreSQL text columns reject U+0000; we also cap length defensively (code review finding 4).
   */
  private static final int MAX_TEXT = 200_000;

  /** An HTML part longer than this is truncated before flattening, to bound the work. */
  private static final int MAX_HTML = 500_000;

  /** Far more than any real email has; beyond these, Jakarta Mail may take minutes over one. */
  private static final int MAX_HEADERS = 256 * 1024;

  private static final int MAX_HEADER = 10_000;
  private static final int MAX_LINES = 500_000;
  private static final int MAX_PART_LINES = 5_000;
  private static final int MAX_BOUNDARY = 200;
  private static final int MAX_DEPTH = 10;

  private MimeReader() {}

  /** Thrown when the bytes are not a readable message. */
  public static final class UnreadableMessage extends Exception {
    public UnreadableMessage(String message, Throwable cause) {
      super(message, cause);
    }
  }

  public static MailMessage read(byte[] raw) throws UnreadableMessage {
    if (!builtLikeAnEmail(raw)) {
      throw new UnreadableMessage("The message is not put together like an email", null);
    }
    try {
      MimeMessage message = new MimeMessage(SESSION, new ByteArrayInputStream(raw));
      String from = null;
      var senders =
          tooLong(message, "From") || tooLong(message, "Sender") ? null : message.getFrom();
      if (senders != null && senders.length > 0 && senders[0] instanceof InternetAddress a) {
        from = a.getAddress() == null ? null : clean(a.getAddress()).toLowerCase(Locale.ROOT);
      }
      Instant sent = message.getSentDate() == null ? null : message.getSentDate().toInstant();
      String[] plain = new String[1];
      String[] html = new String[1];
      collect(message, plain, html, 0);
      String text = clean(plain[0] != null ? plain[0] : html[0] != null ? htmlToText(html[0]) : "");
      return new MailMessage(
          clean(message.getMessageID()),
          from,
          clean(subject(message)),
          sent,
          text.replace(' ', ' '));
    } catch (MessagingException | IOException | RuntimeException | StackOverflowError ex) {
      // The last one: Jakarta Mail reads a long run of quoted-printable line ends by recursion.
      throw new UnreadableMessage("The message could not be read", ex);
    }
  }

  /** Whether the headers, the lines and the parts are in the range of real emails. */
  private static boolean builtLikeAnEmail(byte[] raw) {
    int lines = 0;
    int partLines = 0;
    int headers = -1;
    int lineStart = 0;
    for (int i = 0; i < raw.length; i++) {
      boolean end =
          raw[i] == '\n' || (raw[i] == '\r' && (i + 1 == raw.length || raw[i + 1] != '\n'));
      if (!end) {
        continue;
      }
      lines++;
      // The headers end at the first empty line; a part begins with "--" and its boundary.
      if (headers < 0 && (i == lineStart || (i == lineStart + 1 && raw[lineStart] == '\r'))) {
        headers = i;
      }
      if (i + 2 < raw.length && raw[i + 1] == '-' && raw[i + 2] == '-') {
        partLines++;
      }
      lineStart = i + 1;
    }
    return (headers < 0 ? raw.length : headers) <= MAX_HEADERS
        && lines <= MAX_LINES
        && partLines <= MAX_PART_LINES;
  }

  private static boolean tooLong(Part part, String header) throws MessagingException {
    String[] values = part.getHeader(header);
    int length = 0;
    for (int i = 0; values != null && i < values.length; i++) {
      length += values[i].length();
    }
    return length > MAX_HEADER;
  }

  /** The subject, decoded; only the beginning of one that is too long to be real. */
  private static String subject(MimeMessage message) throws MessagingException {
    String raw = message.getHeader("Subject", null);
    if (raw == null) {
      return null;
    }
    String kept = raw.length() > MAX_HEADER ? raw.substring(0, MAX_HEADER) : raw;
    try {
      return MimeUtility.decodeText(MimeUtility.unfold(kept));
    } catch (UnsupportedEncodingException ex) {
      return kept;
    }
  }

  private static void collect(Part part, String[] plain, String[] html, int depth)
      throws MessagingException, IOException {
    if (depth > MAX_DEPTH
        || tooLong(part, "Content-Type")
        || tooLong(part, "Content-Disposition")
        || Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition())) {
      return;
    }
    if (part.isMimeType("text/plain") && plain[0] == null) {
      plain[0] = String.valueOf(part.getContent());
    } else if (part.isMimeType("text/html") && html[0] == null) {
      html[0] = String.valueOf(part.getContent());
    } else if (part.isMimeType("multipart/*") && hasBoundary(part)) {
      Multipart multipart = (Multipart) part.getContent();
      for (int i = 0; i < multipart.getCount(); i++) {
        BodyPart child = multipart.getBodyPart(i);
        collect(child, plain, html, depth + 1);
      }
    } else if (part.isMimeType("message/rfc822") && part instanceof Message) {
      collect((Part) part.getContent(), plain, html, depth + 1);
    }
  }

  /** Whether it names its boundary: Jakarta Mail would take a whole line, however long, for one. */
  private static boolean hasBoundary(Part multipart) throws MessagingException {
    String boundary = new ContentType(multipart.getContentType()).getParameter("boundary");
    return boundary != null && boundary.length() <= MAX_BOUNDARY;
  }

  /** Text only: tags dropped, common entities decoded. The result is never rendered as HTML. */
  static String htmlToText(String html) {
    if (html.length() > MAX_HTML) {
      html = html.substring(0, MAX_HTML);
    }
    String text = withContactTargets(withoutScripts(html));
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

  private static final String[] NOT_TEXT = {"script", "style", "head"};

  /** Without what a script, style or head tag holds, up to its own closing tag. */
  private static String withoutScripts(String html) {
    StringBuilder out = new StringBuilder(html.length());
    Set<String> neverClosed = new HashSet<>();
    int kept = 0;
    for (int at = html.indexOf('<'); at >= 0; at = html.indexOf('<', at + 1)) {
      String tag = null;
      for (String name : NOT_TEXT) {
        if (html.regionMatches(true, at + 1, name, 0, name.length())) {
          tag = name;
        }
      }
      if (tag == null || neverClosed.contains(tag)) {
        continue;
      }
      int open = html.indexOf('>', at);
      int end = open < 0 ? -1 : indexOfTag(html, "</" + tag + ">", open + 1);
      if (end < 0) {
        neverClosed.add(tag);
        continue;
      }
      out.append(html, kept, at).append(' ');
      kept = end + tag.length() + 3;
      at = kept - 1;
    }
    return out.append(html, kept, html.length()).toString();
  }

  /**
   * Keeps mailto: and tel: targets as text, the way a plain-text part shows them ("Call Sam
   * &lt;tel:…>"). Web links are dropped: never followed, not needed (INT-R-37).
   */
  private static String withContactTargets(String html) {
    StringBuilder out = new StringBuilder(html.length());
    int kept = 0;
    for (int at = indexOfTag(html, "<a", 0); at >= 0; at = indexOfTag(html, "<a", kept)) {
      int open = html.indexOf('>', at);
      if (open < 0) {
        break;
      }
      String target = Character.isWhitespace(html.charAt(at + 2)) ? target(html, at, open) : null;
      if (target == null) {
        out.append(html, kept, open + 1);
        kept = open + 1;
        continue;
      }
      int close = indexOfTag(html, "</a>", open + 1);
      if (close < 0) {
        break;
      }
      out.append(html, kept, at).append(html, open + 1, close);
      out.append(" \u0001").append(target).append('\u0002');
      kept = close + 4;
    }
    return out.append(html, kept, html.length()).toString();
  }

  /** The mailto: or tel: address of the tag between two places; null when it has none. */
  private static String target(String html, int from, int to) {
    Matcher m = LINK_TARGET.matcher(html).region(from, to);
    String target = null;
    while (m.find()) {
      target = m.group(1);
    }
    return target;
  }

  /** Where {@code tag} next stands, in capitals or not; -1 when it does not. */
  private static int indexOfTag(String html, String tag, int from) {
    for (int at = html.indexOf('<', from); at >= 0; at = html.indexOf('<', at + 1)) {
      if (html.regionMatches(true, at, tag, 0, tag.length())) {
        return at;
      }
    }
    return -1;
  }

  /**
   * Removes U+0000 and other C0 control characters (keeping tab and newline) that a PostgreSQL text
   * column rejects, writes every line end as a newline, and caps the length (code review finding
   * 4).
   */
  private static String clean(String s) {
    if (s == null) {
      return null;
    }
    int limit = Math.min(s.length(), MAX_TEXT);
    StringBuilder b = new StringBuilder(limit);
    for (int i = 0; i < limit; i++) {
      char c = s.charAt(i);
      if (c == '\r') {
        // "\r\n" is one line end, and so is a lone "\r".
        char next = i + 1 < s.length() ? s.charAt(i + 1) : ' ';
        if (next != '\r' && next != '\n') {
          b.append('\n');
        }
      } else {
        b.append(c == '\t' || c == '\n' || c >= ' ' ? c : ' ');
      }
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
