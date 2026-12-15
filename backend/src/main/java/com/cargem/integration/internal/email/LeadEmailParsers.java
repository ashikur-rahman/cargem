package com.cargem.integration.internal.email;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Per-source parsers for the marketplace lead emails (LEAD_EMAIL_FORMATS_2026-12-15, INT-R-33/34).
 *
 * <p>The source is decided by the sender address alone, never by the body. Each sender has one or
 * more formats, recognised by subject; a message whose subject or layout does not match is sent to
 * review, never force-parsed. Extraction is best-effort: what is confidently found is returned, the
 * rest is left null (INT-R-23).
 */
public final class LeadEmailParsers {

  /** What a parser found. Any field may be null. */
  public record ParsedEnquiry(
      String parserSource,
      String formatKey,
      String leadSourceCode,
      String firstName,
      String lastName,
      String email,
      String phone,
      String vrm,
      String message,
      String businessRef) {

    public boolean identifies() {
      return email != null || phone != null || firstName != null || vrm != null;
    }
  }

  /** The outcome: a parsed enquiry, or a reason to send the message to review. */
  public sealed interface Result permits Parsed, Review {}

  public record Parsed(ParsedEnquiry enquiry) implements Result {}

  public record Review(String reason, String parserSource, String formatKey) implements Result {}

  public static final String UNKNOWN_SENDER = "UNKNOWN_SENDER";
  public static final String FORWARDED = "FORWARDED";
  public static final String FORMAT_MISMATCH = "FORMAT_MISMATCH";
  public static final String NOTHING_TO_IDENTIFY = "NOTHING_TO_IDENTIFY";

  private record Format(String key, Pattern subject, Function<Ctx, ParsedEnquiry> parse) {}

  private record Source(String code, String leadSource, List<Format> formats) {}

  /** The parsing context: the message, and the subject match of the chosen format. */
  private record Ctx(MailMessage mail, Matcher subject, Source source, Format format) {
    String text() {
      return mail.text();
    }

    ParsedEnquiry enquiry(
        String first, String last, String email, String phone, String vrm, String ref) {
      return new ParsedEnquiry(
          source.code(),
          format.key(),
          source.leadSource(),
          cleanName(first),
          cleanName(last),
          cleanEmail(email),
          cleanPhone(phone),
          cleanVrm(vrm),
          messageText(mail.text()),
          clean(ref));
    }
  }

  private static final Map<String, Source> BY_SENDER = senders();

  private LeadEmailParsers() {}

  public static Result parse(MailMessage mail) {
    if (looksForwarded(mail)) {
      // A copy forwarded by staff (for example from the sales mailbox) is read from the original it
      // quotes, when that original's sender is a known lead source. Anything else stays in review.
      MailMessage inner = unwrapForward(mail);
      if (inner == null || !BY_SENDER.containsKey(inner.fromAddress())) {
        return new Review(FORWARDED, null, null);
      }
      mail = inner;
    }
    String sender = mail.fromAddress() == null ? "" : mail.fromAddress();
    Source source = BY_SENDER.get(sender);
    if (source == null) {
      return new Review(UNKNOWN_SENDER, null, null);
    }
    String subject = mail.subject() == null ? "" : mail.subject().trim();
    for (Format format : source.formats()) {
      Matcher m = format.subject().matcher(subject);
      if (m.find()) {
        ParsedEnquiry enquiry = format.parse().apply(new Ctx(mail, m, source, format));
        if (enquiry == null) {
          return new Review(FORMAT_MISMATCH, source.code(), format.key());
        }
        if (!enquiry.identifies()) {
          return new Review(NOTHING_TO_IDENTIFY, source.code(), format.key());
        }
        return new Parsed(enquiry);
      }
    }
    return new Review(FORMAT_MISMATCH, source.code(), null);
  }

  // --- the sources ---------------------------------------------------------------------------

  private static Map<String, Source> senders() {
    Source autotrader =
        new Source(
            "AUTOTRADER",
            "AUTOTRADER",
            List.of(
                new Format(
                    "AUTOTRADER_ONLINE",
                    Pattern.compile("(?i)new online lead via Autotrader"),
                    LeadEmailParsers::autotrader)));
    Source cargurus =
        new Source(
            "CARGURUS",
            "CARGURUS",
            List.of(
                new Format(
                    "CARGURUS_WEB",
                    Pattern.compile("(?i)^Lead submission from CarGurus"),
                    LeadEmailParsers::cargurusWeb),
                new Format(
                    "CARGURUS_PHONE",
                    Pattern.compile("(?i)^Phone Lead from CarGurus"),
                    LeadEmailParsers::cargurusPhone)));
    Source carwow =
        new Source(
            "CARWOW",
            "CARWOW",
            List.of(
                new Format(
                    "CARWOW_CALL",
                    Pattern.compile("(?i)new inbound call enquiry from carwow"),
                    LeadEmailParsers::carwowCall),
                new Format(
                    "CARWOW_WEB",
                    Pattern.compile("(?i)new enquiry from carwow"),
                    LeadEmailParsers::carwowWeb)));
    Source cazoo =
        new Source(
            "CAZOO",
            "CAZOO",
            List.of(
                new Format(
                    "CAZOO_ENQUIRY",
                    Pattern.compile("^Enquiry - (.+?) ([A-Z0-9]{2,8}) - (.+)$"),
                    LeadEmailParsers::cazoo)));
    Source ebay =
        new Source(
            "EBAY",
            "EBAY",
            List.of(
                new Format(
                    "EBAY_LEAD",
                    Pattern.compile("(?i)sales lead from eBay Motors Group for \\[([A-Z0-9 ]+)]"),
                    LeadEmailParsers::ebay)));
    Source clickEngage =
        new Source(
            "CLICKDEALER",
            "WEBSITE",
            List.of(
                new Format(
                    "CLICKDEALER_ENGAGE",
                    Pattern.compile("(?i)^A customer made an enquiry"),
                    LeadEmailParsers::clickEngage)));
    Source clickWebsite =
        new Source(
            "CLICKDEALER",
            "WEBSITE",
            List.of(
                new Format(
                    "CLICKDEALER_WEBSITE",
                    Pattern.compile("(?i)^New Enquiry$"),
                    LeadEmailParsers::clickWebsite)));
    return Map.of(
        "no-reply@autotrader.co.uk", autotrader,
        "dealer-leads@messages.cargurus.com", cargurus,
        "dealers@t.carwow.co.uk", carwow,
        "dealerleads@info.cazoo.co.uk", cazoo,
        "dealerleads@info.ebaymotorsgroup.co.uk", ebay,
        "noreply@clickdealer.co.uk", clickEngage,
        "enquiries@clickdealer.co.uk", clickWebsite);
  }

  private static final Pattern AUTOTRADER_SENTENCE =
      Pattern.compile(
          "(?m)^\\s*(\\S+)(?: (\\S+))? has submitted an online lead for your (.+?),"
              + " registration ([A-Z0-9]{2,8})\\.");

  /** No phone or email in this format; the surname is masked (LEAD_EMAIL_FORMATS §3.1). */
  private static ParsedEnquiry autotrader(Ctx c) {
    Matcher m = AUTOTRADER_SENTENCE.matcher(c.text());
    if (!m.find()) {
      return null;
    }
    String surname = m.group(2) != null && !m.group(2).contains("*") ? m.group(2) : null;
    return c.enquiry(m.group(1), surname, null, null, m.group(4), null);
  }

  private static ParsedEnquiry cargurusWeb(Ctx c) {
    String text = c.text();
    String name = label(text, "Name", ":");
    String email = label(text, "Email", ":");
    String phone = label(text, "Phone number", ":");
    if (name == null && email == null && phone == null) {
      return null;
    }
    String[] parts = splitName(name);
    return c.enquiry(
        parts[0],
        parts[1],
        email,
        phone,
        label(text, "Reg", ":"),
        label(text, "Transaction ID", ":"));
  }

  private static ParsedEnquiry cargurusPhone(Ctx c) {
    String text = c.text();
    String phone = label(text, "Phone", ":");
    if (phone == null) {
      return null;
    }
    return c.enquiry(null, null, null, phone, label(text, "Registration", ":"), null);
  }

  private static ParsedEnquiry carwowWeb(Ctx c) {
    String text = c.text();
    String name = label(text, "Name", "-");
    String email = label(text, "Email address", "-");
    String phone = label(text, "Telephone number", "-");
    if (name == null && email == null && phone == null) {
      return null;
    }
    String[] parts = splitName(name);
    return c.enquiry(
        parts[0],
        parts[1],
        email,
        phone,
        label(text, "Vehicle Registration", "-"),
        label(text, "Offer ID", "-"));
  }

  /** An inbound call: a phone number and nothing else (no name, no vehicle). */
  private static ParsedEnquiry carwowCall(Ctx c) {
    String phone = label(c.text(), "Telephone number", "-");
    if (phone == null) {
      return null;
    }
    return c.enquiry(null, null, null, phone, null, null);
  }

  private static final Pattern TEL = Pattern.compile("<tel:([^>]+)>");
  private static final Pattern MAILTO = Pattern.compile("<mailto:([^>?]+)");

  /** Phone and email appear only inside tel:/mailto: links; the first name is in the subject. */
  private static ParsedEnquiry cazoo(Ctx c) {
    String text = c.text();
    Matcher tel = TEL.matcher(text);
    Matcher mail = MAILTO.matcher(text);
    String phone = tel.find() ? tel.group(1).replace("%20", " ") : null;
    String email = mail.find() ? mail.group(1) : null;
    if (phone == null && email == null && !text.contains("Customer message")) {
      return null;
    }
    return c.enquiry(
        c.subject().group(3),
        null,
        email,
        phone,
        c.subject().group(2),
        label(text, "CorrelationID", ":"));
  }

  /** Email only, no phone (LEAD_EMAIL_FORMATS §3.3); the registration is in the subject. */
  private static ParsedEnquiry ebay(Ctx c) {
    String text = c.text();
    String name = label(text, "Customer", ":");
    String email = label(text, "Email", ":");
    if (name == null && email == null) {
      return null;
    }
    String[] parts = splitName(name);
    return c.enquiry(
        parts[0], parts[1], email, null, c.subject().group(1), label(text, "CorrelationID", ":"));
  }

  private static ParsedEnquiry clickEngage(Ctx c) {
    String text = c.text();
    String name = label(text, "Name", ":");
    String email = label(text, "Email", ":");
    String phone = label(text, "Telephone", ":");
    if (name == null && email == null && phone == null) {
      return null;
    }
    String[] parts = splitName(name);
    return c.enquiry(parts[0], parts[1], email, phone, label(text, "Registration", ":"), null);
  }

  private static final Pattern RESERVE_VRM = Pattern.compile("vehicle:\\s*([A-Z0-9]{2,8})\\b");

  private static ParsedEnquiry clickWebsite(Ctx c) {
    String text = c.text();
    String name = label(text, "Name", "=");
    String email = label(text, "Email", "=");
    String phone = label(text, "Telephone", "=");
    if (name == null && email == null && phone == null) {
      return null;
    }
    String subjectLine = label(text, "Subject", "=");
    String vrm = null;
    if (subjectLine != null) {
      Matcher m = RESERVE_VRM.matcher(subjectLine);
      vrm = m.find() ? m.group(1) : null;
    }
    String[] parts = splitName(name);
    return c.enquiry(parts[0], parts[1], email, phone, vrm, label(text, "Vehicle id", "="));
  }

  // --- helpers ---------------------------------------------------------------------------------

  /**
   * A forwarded copy wraps the original in From:/Sent:/To:/Subject: lines. Production mail arrives
   * directly, so a forward is sent to review rather than parsed (LEAD_EMAIL_FORMATS §3.9).
   */
  public static boolean looksForwarded(MailMessage mail) {
    String subject = mail.subject() == null ? "" : mail.subject().trim().toLowerCase(Locale.ROOT);
    if (subject.startsWith("fw:") || subject.startsWith("fwd:")) {
      return true;
    }
    int seen = 0;
    int lines = 0;
    for (String line : mail.text().split("\n")) {
      String t = line.trim();
      if (t.isEmpty()) {
        continue;
      }
      if (++lines > 12) {
        break;
      }
      if (t.startsWith("From:") || t.startsWith("Sent:") || t.startsWith("Subject:")) {
        seen++;
      }
    }
    return seen >= 2;
  }

  private static final Pattern QUOTED_ADDRESS =
      Pattern.compile("<(?:mailto:)?([^<>@\\s]+@[^<>\\s]+)>");
  private static final Pattern BARE_ADDRESS = Pattern.compile("([^\\s<>\"'()]+@[^\\s<>\"'()]+)");

  /**
   * The original message inside a forwarded copy: the innermost "From: … Subject: …" header block
   * and the text below it. Null when no such block is found.
   */
  public static MailMessage unwrapForward(MailMessage mail) {
    String[] lines = mail.text().split("\n", -1);
    int fromLine = -1;
    int subjectLine = -1;
    for (int i = 0; i < lines.length; i++) {
      if (!lines[i].trim().startsWith("From:")) {
        continue;
      }
      for (int k = i + 1; k < Math.min(lines.length, i + 8); k++) {
        if (lines[k].trim().startsWith("Subject:")) {
          fromLine = i;
          subjectLine = k;
          break;
        }
      }
    }
    if (fromLine < 0) {
      return null;
    }
    String from = lines[fromLine].trim().substring("From:".length());
    Matcher quoted = QUOTED_ADDRESS.matcher(from);
    Matcher bare = BARE_ADDRESS.matcher(from);
    String address = quoted.find() ? quoted.group(1) : bare.find() ? bare.group(1) : null;
    if (address == null) {
      return null;
    }
    String subject = lines[subjectLine].trim().substring("Subject:".length()).trim();
    String body =
        String.join("\n", java.util.Arrays.copyOfRange(lines, subjectLine + 1, lines.length));
    return new MailMessage(
        mail.messageId(), address.toLowerCase(Locale.ROOT), subject, mail.sentAt(), body);
  }

  /** The value after {@code label} and its separator on a line of its own; null if absent. */
  static String label(String text, String label, String separator) {
    Pattern p =
        Pattern.compile(
            "(?mi)^[ \\t]*"
                + Pattern.quote(label)
                + "[ \\t]*"
                + Pattern.quote(separator)
                + "[ \\t]*(.*?)[ \\t]*$");
    Matcher m = p.matcher(text);
    return m.find() ? clean(m.group(1)) : null;
  }

  /** Removes link targets and surrounding noise; a blank value is null. */
  static String clean(String value) {
    if (value == null) {
      return null;
    }
    String v = value.replaceAll("<(?:mailto|https?|tel):[^>]*>", "").trim();
    return v.isEmpty() ? null : v;
  }

  private static String[] splitName(String name) {
    if (name == null) {
      return new String[] {null, null};
    }
    String n = name.trim().replaceAll("\\s+", " ");
    int space = n.indexOf(' ');
    return space < 0
        ? new String[] {n, null}
        : new String[] {n.substring(0, space), n.substring(space + 1)};
  }

  private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

  private static String cleanName(String value) {
    String v = clean(value);
    return v == null || v.length() > 80 ? null : v;
  }

  private static String cleanEmail(String value) {
    String v = clean(value);
    if (v == null) {
      return null;
    }
    v = v.toLowerCase(Locale.ROOT);
    return EMAIL.matcher(v).matches() && v.length() <= 160 ? v : null;
  }

  private static String cleanPhone(String value) {
    String v = clean(value);
    if (v == null) {
      return null;
    }
    String digits = v.replaceAll("[^0-9+]", "");
    String bare = digits.replace("+", "");
    return bare.length() >= 7 && bare.length() <= 15 ? digits : null;
  }

  private static String cleanVrm(String value) {
    String v = clean(value);
    if (v == null) {
      return null;
    }
    String vrm = v.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    return vrm.length() >= 2 && vrm.length() <= 10 ? vrm : null;
  }

  private static final int MAX_MESSAGE = 20_000;

  /** The email as text for the lead's timeline, with link targets removed (INT-R-37). */
  public static String messageText(String text) {
    List<String> kept = new ArrayList<>();
    for (String line : text.split("\n")) {
      String t =
          line.replaceAll("<https?://[^>]*>", "")
              .replaceAll("\\[https?://[^]]*]", "")
              .stripTrailing();
      if (!t.isBlank() || (!kept.isEmpty() && !kept.get(kept.size() - 1).isBlank())) {
        kept.add(t);
      }
    }
    String joined = String.join("\n", kept).trim();
    return joined.length() > MAX_MESSAGE ? joined.substring(0, MAX_MESSAGE) : joined;
  }
}
