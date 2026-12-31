package com.cargem.integration.internal.email;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Per-source parsers for the marketplace lead emails (LEAD_EMAIL_FORMATS_2026-12-15, INT-R-33/34).
 *
 * <p>The source is decided by the sender address alone, never by the body. Each sender has one or
 * more formats, recognised by subject. Since 2026-12-16 (live mail, client 14:36) a known sender's
 * message is also read by a labelled-field reader when its format parser finds nothing or no format
 * matches: a name, email or phone found next to its label ("Name:", "Email", "Telephone =", a value
 * on the next line…) makes it a lead; a message with none of them still goes to review. An unknown
 * sender always goes to review. Extraction is best-effort: what is confidently found is returned,
 * the rest is left null (INT-R-23).
 *
 * <p>Anyone can write a text that ends up here, by quoting a known sender, so no text may take long
 * (ADR-167). A pattern here never starts again inside a run it has been through: runs are taken
 * whole ({@code *+}, {@code ++}), and what a tag or link holds is found with {@code indexOf}.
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
      String businessRef,
      String postcode) {

    public boolean identifies() {
      return email != null || phone != null || firstName != null || vrm != null;
    }
  }

  /** The outcome: a parsed enquiry, or a reason to send the message to review. */
  public sealed interface Result permits Parsed, Review {}

  public record Parsed(ParsedEnquiry enquiry) implements Result {}

  public record Review(String reason, String parserSource, String formatKey) implements Result {}

  /**
   * ADR-136: a paid reservation an email reports: the amount in pounds (two places) and when it was
   * made; {@code reservedAt} is null when the email gives no readable date.
   */
  public record Reservation(BigDecimal amount, Instant reservedAt) {}

  /** The formats whose emails report a paid reservation (ADR-136). */
  private static final Set<String> RESERVATION_FORMATS = Set.of("CLICKDEALER_RESERVATION");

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
          messageText(LeadEmailText.withoutBoilerplate(source.code(), mail.text())),
          clean(ref),
          null);
    }

    /** As {@link #enquiry}, with the parser's own message text and the customer's postcode. */
    ParsedEnquiry enquiry(
        String first,
        String last,
        String email,
        String phone,
        String vrm,
        String message,
        String postcode) {
      ParsedEnquiry e = enquiry(first, last, email, phone, vrm, null);
      return new ParsedEnquiry(
          e.parserSource(),
          e.formatKey(),
          e.leadSourceCode(),
          e.firstName(),
          e.lastName(),
          e.email(),
          e.phone(),
          e.vrm(),
          message == null || message.isBlank() ? e.message() : message,
          null,
          cleanPostcode(postcode));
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
        Ctx ctx = new Ctx(mail, m, source, format);
        ParsedEnquiry enquiry = merge(format.parse().apply(ctx), labelled(ctx));
        if (enquiry == null) {
          return new Review(FORMAT_MISMATCH, source.code(), format.key());
        }
        if (!enquiry.identifies()) {
          return new Review(NOTHING_TO_IDENTIFY, source.code(), format.key());
        }
        return new Parsed(enquiry);
      }
    }
    // A layout this sender has not been seen to use (a reservation, a callback request…): read
    // the labelled fields; with nothing to identify the customer it stays in review.
    Format other = new Format(source.code() + "_OTHER", null, null);
    ParsedEnquiry enquiry = labelled(new Ctx(mail, null, source, other));
    if (enquiry == null || !enquiry.identifies()) {
      return new Review(FORMAT_MISMATCH, source.code(), null);
    }
    return new Parsed(enquiry);
  }

  /**
   * What a reviewer is offered to start Add as lead from (ADR-109): the parsed enquiry, or for any
   * other message whatever the labelled-field reader finds. Null when nothing is found. Never used
   * to make a lead by itself.
   */
  public static ParsedEnquiry suggest(MailMessage mail) {
    if (parse(mail) instanceof Parsed(var e)) {
      return e;
    }
    Source none = new Source("UNKNOWN", null, List.of());
    return labelled(new Ctx(mail, null, none, new Format("SUGGESTED", null, null)));
  }

  /**
   * ADR-136: the reservation a reservation email reports, or null. Only a reservation format counts
   * (the first format whose subject matches decides, as in {@link #parse}), and only with an amount
   * above zero; a request to reserve with nothing paid is an ordinary enquiry. The date is London
   * time.
   */
  public static Reservation reservation(MailMessage mail) {
    MailMessage original = mail;
    if (looksForwarded(mail)) {
      original = unwrapForward(mail);
      if (original == null) {
        return null;
      }
    }
    Source source = BY_SENDER.get(original.fromAddress() == null ? "" : original.fromAddress());
    if (source == null) {
      return null;
    }
    String subject = original.subject() == null ? "" : original.subject().trim();
    for (Format format : source.formats()) {
      if (format.subject().matcher(subject).find()) {
        return RESERVATION_FORMATS.contains(format.key()) ? readReservation(original) : null;
      }
    }
    return null;
  }

  private static final ZoneId LONDON = ZoneId.of("Europe/London");

  private static final Pattern MONEY_VALUE =
      Pattern.compile("^(?:\u00a3|GBP)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)(?![0-9])");

  /** "14/12/2026 17:22 pm": day, month, year, then an optional time; a stray am/pm is allowed. */
  private static final Pattern DATE_VALUE =
      Pattern.compile(
          "^([0-9]{1,2})/([0-9]{1,2})/([0-9]{4})"
              + "(?:\\s+([0-9]{1,2}):([0-9]{2})(?::[0-9]{2})?\\s*([AaPp][Mm])?)?(?![0-9])");

  private static Reservation readReservation(MailMessage mail) {
    String flat = flatten(mail.text());
    String amount = find(flat, "Reservation Amount", LeadEmailParsers::moneyValue);
    if (amount == null) {
      return null;
    }
    BigDecimal value = new BigDecimal(amount).setScale(2, RoundingMode.HALF_UP);
    if (value.signum() <= 0) {
      return null;
    }
    String date = find(flat, "Reservation Date", v -> DATE_VALUE.matcher(v).find() ? v : null);
    return new Reservation(value, date == null ? null : londonInstant(date));
  }

  /** The digits of an amount ("£99", "£1,250.00"), without the thousands commas; else null. */
  private static String moneyValue(String value) {
    Matcher m = MONEY_VALUE.matcher(value);
    return m.find() ? m.group(1).replace(",", "") : null;
  }

  /** A day/month/year date with an optional time, London time; null when it is not a real date. */
  static Instant londonInstant(String value) {
    Matcher m = DATE_VALUE.matcher(value);
    if (!m.find()) {
      return null;
    }
    try {
      int hour = m.group(4) == null ? 0 : Integer.parseInt(m.group(4));
      int minute = m.group(5) == null ? 0 : Integer.parseInt(m.group(5));
      String half = m.group(6);
      // "17:22 pm" is a 24-hour time with a stray suffix; "5:22 pm" is a 12-hour one.
      if (half != null && hour <= 12) {
        boolean pm = half.equalsIgnoreCase("pm");
        hour = pm ? (hour == 12 ? 12 : hour + 12) : (hour == 12 ? 0 : hour);
      }
      LocalDateTime at =
          LocalDateTime.of(
              Integer.parseInt(m.group(3)),
              Integer.parseInt(m.group(2)),
              Integer.parseInt(m.group(1)),
              hour,
              minute);
      return at.atZone(LONDON).toInstant();
    } catch (DateTimeException ex) {
      return null;
    }
  }

  /** The format parser's values, with any it left empty filled from the labelled-field reader. */
  private static ParsedEnquiry merge(ParsedEnquiry first, ParsedEnquiry second) {
    if (first == null || second == null) {
      return first != null ? first : second;
    }
    // The format parser's name is kept whole: never a first name from one and a surname from other.
    boolean name = first.firstName() != null;
    return new ParsedEnquiry(
        first.parserSource(),
        first.formatKey(),
        first.leadSourceCode(),
        name ? first.firstName() : second.firstName(),
        name ? first.lastName() : second.lastName(),
        first.email() != null ? first.email() : second.email(),
        first.phone() != null ? first.phone() : second.phone(),
        first.vrm() != null ? first.vrm() : second.vrm(),
        first.message(),
        first.businessRef() != null ? first.businessRef() : second.businessRef(),
        first.postcode() != null ? first.postcode() : second.postcode());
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
                    LeadEmailParsers::autotrader),
                new Format(
                    "AUTOTRADER_MESSAGE",
                    Pattern.compile("(?i)new message from an existing lead"),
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
                    LeadEmailParsers::cazoo),
                // Seen live 2026-12-16: "Part-Ex - Mitsubishi Outlander YK70XJG - Bob".
                new Format(
                    "CAZOO_PART_EX",
                    Pattern.compile("^Part-Ex - (.+?) ([A-Z0-9]{2,8}) - (.+)$"),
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
                    LeadEmailParsers::clickEngage),
                // Seen live from 14 Dec 2026 (client 21 Dec): the customer paid a reservation
                // online.
                // The customer is read by label; the amount and date by reservation() (ADR-136).
                new Format(
                    "CLICKDEALER_RESERVATION",
                    Pattern.compile("(?i)^A customer made a reservation"),
                    LeadEmailParsers::labelled)));
    Source clickWebsite =
        new Source(
            "CLICKDEALER",
            "WEBSITE",
            List.of(
                new Format(
                    "CLICKDEALER_WEBSITE",
                    Pattern.compile("(?i)^New Enquiry$"),
                    LeadEmailParsers::clickWebsite)));
    // Seen 2026-12-15 (client sample, 21 Dec): "Hiltop Motors, you've got a new lead".
    Source aaCars =
        new Source(
            "AACARS",
            "AACARS",
            List.of(
                new Format(
                    "AACARS_LEAD",
                    Pattern.compile("(?i)you(?:'|\u2019)?ve got a new lead"),
                    LeadEmailParsers::aaCars)));
    return Map.of(
        "noreply@theaacars.com", aaCars,
        "no-reply@autotrader.co.uk", autotrader,
        "dealer-leads@messages.cargurus.com", cargurus,
        "dealers@t.carwow.co.uk", carwow,
        "dealerleads@info.cazoo.co.uk", cazoo,
        "dealerleads@info.ebaymotorsgroup.co.uk", ebay,
        "noreply@clickdealer.co.uk", clickEngage,
        "enquiries@clickdealer.co.uk", clickWebsite);
  }

  // "has submitted an online lead", live also "an unreserved online lead" and "… online lead and
  // sent you a message"; on a follow-up "has sent you a message in relation to their online lead".
  private static final Pattern AUTOTRADER_SENTENCE =
      Pattern.compile(
          "(?md)^[^\\S\\n]*+(\\S++)(?: (\\S++))?\\s+has\\s+"
              + "(?:submitted\\s+an?\\s+(?:\\w+\\s+)?online\\s+lead"
              + "(?:\\s+and\\s+sent\\s+you\\s+a\\s+message)?"
              + "|sent\\s+you\\s+a\\s+message\\s+in\\s+relation\\s+to\\s+their\\s+online\\s+lead)"
              + "\\s+for\\s+your\\s+(.+?),\\s+registration\\s+([A-Z0-9]{2,8})\\.");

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

  private static final Pattern TEL = Pattern.compile("[<(]\\s*+tel:([^>)]{1,100}+)[>)]");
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

  private static final Pattern PRICE_LINE =
      Pattern.compile("^\u00a3\\s?[0-9][0-9,]*(?:\\.[0-9]{2})?$");
  private static final Pattern YEAR_LINE = Pattern.compile("^(?:19|20)[0-9]{2}$");
  private static final Pattern MILEAGE_LINE = Pattern.compile("(?i)^[0-9][0-9,]* miles$");
  private static final Pattern MESSAGE_LABEL = Pattern.compile("(?i)^Message\\s*:\\s*");
  private static final Pattern REG_LINE = Pattern.compile("(?i)^Reg\\s*:.*");

  /**
   * AA Cars (LEAD_EMAIL_FORMATS §2): labelled customer fields, the customer's message, then the
   * advert — title, price, year, mileage, fuel, gearbox and "Reg:". The lead's message keeps the
   * customer's words and the advert, not the AA's promotional footer; the raw email stays archived.
   */
  private static ParsedEnquiry aaCars(Ctx c) {
    String text = LeadEmailText.withoutBoilerplate("AACARS", c.text());
    String first = label(text, "First name", ":");
    String last = label(text, "Last name", ":");
    String phone = label(text, "Phone number", ":");
    String email = label(text, "Email", ":");
    if (first == null && phone == null && email == null) {
      return null;
    }
    List<String> lines = new ArrayList<>();
    String[] raw = text.split("\n");
    for (int r = 0; r < raw.length; r++) {
      String line = raw[r];
      // A long title wraps: "==  MG MG" then "HS 1.5 … 5dr  ==" (seen 21 Dec); join it first.
      String open = line.trim();
      if (open.startsWith("==") && !(open.length() > 4 && open.endsWith("=="))) {
        for (int k = r + 1; k < raw.length && k <= r + 3; k++) {
          if (raw[k].trim().endsWith("==")) {
            StringBuilder joined = new StringBuilder(open);
            for (int j = r + 1; j <= k; j++) {
              joined.append(' ').append(raw[j].trim());
            }
            line = joined.toString().replaceAll("\\s+", " ");
            r = k;
            break;
          }
        }
      }
      // The live plain-text part marks the title "== … ==" and the price "*£…*" (seen 15 Dec).
      String t = withoutLinks(line, '<', '>', ANY_LINK, "").replace('\u00a0', ' ').trim();
      t = unmarked(unmarked(t, "=="), "*");
      if (!t.isEmpty()) {
        lines.add(t);
      }
    }
    int start = -1;
    for (int i = 0; i < lines.size() && start < 0; i++) {
      if (MESSAGE_LABEL.matcher(lines.get(i)).find()) {
        start = i;
      }
    }
    // The advert is the first price line after the message; its title is the line above it.
    int price = -1;
    for (int i = Math.max(start, 0); i < lines.size() && price < 0; i++) {
      if (PRICE_LINE.matcher(lines.get(i)).matches()) {
        price = i;
      }
    }
    String title = null;
    int advert = price >= 0 ? price : lines.size();
    for (int i = price - 1; i > start && price >= 0; i--) {
      if (!lines.get(i).startsWith("[")) {
        title = lines.get(i);
        advert = i;
        break;
      }
    }
    List<String> said = new ArrayList<>();
    if (start >= 0) {
      String inline = MESSAGE_LABEL.matcher(lines.get(start)).replaceFirst("");
      if (!inline.isEmpty()) {
        said.add(inline);
      }
      for (int i = start + 1; i < advert; i++) {
        String t = lines.get(i);
        if (t.startsWith("[") || REG_LINE.matcher(t).matches()) {
          break;
        }
        said.add(t);
      }
    }
    String year = null;
    String mileage = null;
    List<String> details = new ArrayList<>();
    for (int i = price + 1; price >= 0 && i < lines.size() && i <= price + 6; i++) {
      String t = lines.get(i);
      if (REG_LINE.matcher(t).matches()) {
        break;
      }
      if (year == null && YEAR_LINE.matcher(t).matches()) {
        year = t;
      } else if (mileage == null && MILEAGE_LINE.matcher(t).matches()) {
        mileage = t;
      } else if (details.size() < 2 && t.length() <= 30) {
        details.add(t);
      }
    }
    String reg = label(text, "Reg", ":");
    String postcode = label(text, "Postcode", ":");
    StringBuilder m = new StringBuilder();
    if (!said.isEmpty()) {
      m.append(String.join("\n", said)).append("\n\n");
    }
    field(m, "Vehicle", title);
    field(m, "Price", price >= 0 ? lines.get(price) : null);
    field(m, "Year", year);
    field(m, "Mileage", mileage);
    field(m, "Fuel", details.size() > 0 ? details.get(0) : null);
    field(m, "Gearbox", details.size() > 1 ? details.get(1) : null);
    field(m, "Reg", reg);
    field(m, "Postcode", cleanPostcode(postcode) != null ? cleanPostcode(postcode) : postcode);
    return c.enquiry(first, last, email, phone, reg, m.toString().trim(), postcode);
  }

  /** The text between two marks ("== title =="); any other text as it is. */
  private static String unmarked(String t, String mark) {
    return t.length() >= 2 * mark.length() && t.startsWith(mark) && t.endsWith(mark)
        ? t.substring(mark.length(), t.length() - mark.length()).trim()
        : t;
  }

  private static void field(StringBuilder m, String label, String value) {
    if (value != null && !value.isBlank()) {
      m.append(label).append(": ").append(value).append('\n');
    }
  }

  private static final Pattern UK_POSTCODE =
      Pattern.compile("(?i)^([A-Z]{1,2}[0-9][A-Z0-9]?) ?([0-9][A-Z]{2})$");

  /** A UK postcode, upper-cased with one space; anything else is null. */
  static String cleanPostcode(String value) {
    String v = clean(value);
    if (v == null) {
      return null;
    }
    Matcher m = UK_POSTCODE.matcher(v.replaceAll("\\s+", " "));
    return m.matches() ? (m.group(1) + " " + m.group(2)).toUpperCase(Locale.ROOT) : null;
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

  // --- the labelled-field reader (2026-12-16) ---------------------------------------------------

  private static final String NAME_LABELS = "Your Name|Customer Name|Full Name|Name";
  private static final String FIRST_LABELS = "First Name|Forename";
  private static final String LAST_LABELS = "Last Name|Surname";
  private static final String EMAIL_LABELS = "Email Address|E-mail Address|E-mail|Email";
  private static final String PHONE_LABELS =
      "Telephone Number|Phone Number|Mobile Number|Contact Number|Telephone|Phone|Mobile|Tel";
  private static final String VRM_LABELS = "Vehicle Registration|Registration|Reg|VRM";

  /** Every label a value can run into; the value stops at the next one. */
  private static final String ANY_LABEL =
      String.join(
          "|",
          NAME_LABELS,
          FIRST_LABELS,
          LAST_LABELS,
          EMAIL_LABELS,
          PHONE_LABELS,
          VRM_LABELS,
          "Postcode|Address|Customer comments|Comments|Question|Message|Notes|Reservation Amount",
          "Reservation Date|Preferred[^:=]{0,30}|Eligibility Score|Acceptance|Illustrative APR",
          "Reg\\. date|Vehicle id|Location id|Make / Model|Make|Model|Edition|Title|Mileage",
          "Listing price|Stock number|Vehicle|Web price|Subject|Next Step|Seller[^:=]{0,20}",
          "Location|Customer|Approximate Valuation|Variant description|Gearbox|Body colour");

  private static final Pattern NEXT_LABEL =
      Pattern.compile("(?i)(?<!\\s)\\s++(?:" + ANY_LABEL + ")\\s*+[:=]");

  /** Business numbers (03, 08, 09) are a dealer's or a portal's, never a customer's. */
  private static final Pattern BUSINESS_PHONE = Pattern.compile("^(?:\\+?44|0)[389]");

  private static final Pattern NAME_VALUE =
      Pattern.compile("^[\\p{L}][\\p{L}'’.\\-]*(?: [\\p{L}][\\p{L}'’.\\-]*){0,3}$");

  private static final Pattern ANY_EMAIL =
      Pattern.compile(
          "(?:\\G|(?<![A-Za-z0-9._%+\\-]))[A-Za-z0-9._%+\\-]++@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}");

  /** Addresses of the portals and of the dealer itself, never the customer's. */
  private static final Pattern OWN_DOMAIN =
      Pattern.compile(
          "(?i)@(?:[\\w.-]+\\.)?(?:cargurus|autotrader|carwow|cazoo|ebay\\w*|clickdealer"
              + "|myclickdealer|cargem|hiltop\\w*)\\.");

  /**
   * Name, email, phone and registration found next to their labels anywhere in the text, the value
   * on the same line or the next ("Name:", "Email", "Telephone =", "Your Name: === … ==="), then
   * mailto:/tel: links for a missing email or phone. Null when none of them is found.
   */
  static ParsedEnquiry labelled(Ctx c) {
    String flat = flatten(c.text());
    String name = find(flat, NAME_LABELS, LeadEmailParsers::nameValue);
    String first = find(flat, FIRST_LABELS, LeadEmailParsers::nameValue);
    String last = find(flat, LAST_LABELS, LeadEmailParsers::nameValue);
    String email = find(flat, EMAIL_LABELS, LeadEmailParsers::customerEmail);
    String phone = find(flat, PHONE_LABELS, LeadEmailParsers::customerPhone);
    String vrm = find(flat, VRM_LABELS, LeadEmailParsers::vrmValue);
    if (email == null) {
      Matcher m = MAILTO.matcher(c.text());
      while (email == null && m.find()) {
        email = customerEmail(m.group(1));
      }
    }
    if (email == null) {
      Matcher m = ANY_EMAIL.matcher(flat);
      while (email == null && m.find()) {
        email = customerEmail(m.group());
      }
    }
    if (phone == null) {
      Matcher m = TEL.matcher(c.text());
      while (phone == null && m.find()) {
        phone = customerPhone(m.group(1).replace("%20", " ").trim());
      }
    }
    // The sender's own address is never the customer's (an unknown sender's signature, say).
    if (email != null && email.equalsIgnoreCase(c.mail().fromAddress())) {
      email = null;
    }
    if (first == null && name != null) {
      String[] parts = splitName(name);
      first = parts[0];
      last = parts[1];
    }
    if (first == null && email == null && phone == null) {
      return null;
    }
    return c.enquiry(first, last, email, phone, vrm, null);
  }

  /**
   * The text on one line: "===" rules, link targets, line breaks and no-break spaces become spaces.
   */
  private static String flatten(String text) {
    return withoutLinks((text == null ? "" : text).replace("===", " "), '<', '>', WEB_LINK, " ")
        .replace("\n", " ")
        .replace('\u00a0', ' ');
  }

  /** What is read after a label: no value is longer, and the label after it is seen as well. */
  private static final int MAX_VALUE = 200;

  private static final int VALUE_AND_NEXT_LABEL = 2 * MAX_VALUE;

  /** Far more than a real email has of one label. */
  private static final int MAX_LABELS = 300;

  /** The first value after one of {@code labels} that {@code accept} keeps (null to skip it). */
  private static String find(String flat, String labels, Function<String, String> accept) {
    Matcher m =
        Pattern.compile("(?i)(?<![\\p{L}.])(?:" + labels + ")(?![\\p{L}])\\s*[:=]?\\s*")
            .matcher(flat);
    for (int i = 0; i < MAX_LABELS && m.find(); i++) {
      String rest =
          flat.substring(m.end(), Math.min(flat.length(), m.end() + VALUE_AND_NEXT_LABEL));
      Matcher stop = NEXT_LABEL.matcher(rest);
      int end = stop.find() ? stop.start() : rest.length();
      int gap = rest.indexOf("   ");
      if (gap >= 0 && gap < end) {
        end = gap;
      }
      String value = accept.apply(rest.substring(0, Math.min(end, MAX_VALUE)).trim());
      if (value != null) {
        return value;
      }
    }
    return null;
  }

  private static String nameValue(String value) {
    String v = value.replaceAll("\\s+", " ").trim();
    return v.length() <= 60 && NAME_VALUE.matcher(v).matches() && !v.contains("*") ? v : null;
  }

  private static String customerEmail(String value) {
    Matcher m = ANY_EMAIL.matcher(value);
    String v = m.find() ? cleanEmail(m.group()) : null;
    return v != null && !OWN_DOMAIN.matcher(v).find() ? v : null;
  }

  private static String customerPhone(String value) {
    String v = value.length() > 24 ? null : cleanPhone(value);
    return v != null && !BUSINESS_PHONE.matcher(v).find() ? v : null;
  }

  private static String vrmValue(String value) {
    String v = value.split("\\s{2,}|\\s(?=[a-z])")[0].replace(" ", "");
    return v.matches("[A-Za-z0-9]{2,8}") && v.matches(".*\\d.*") && v.matches(".*[A-Za-z].*")
        ? v.toUpperCase(Locale.ROOT)
        : null;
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
  private static final Pattern BARE_ADDRESS =
      Pattern.compile("(?<![^\\s<>\"'()])([^\\s<>\"'()]+@[^\\s<>\"'()]+)");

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
            "(?mid)^[ \\t]*+"
                + Pattern.quote(label)
                + "[ \\t]*+"
                + Pattern.quote(separator)
                + "(.*)$");
    Matcher m = p.matcher(text);
    return m.find() ? clean(m.group(1)) : null;
  }

  /** Removes link targets and surrounding noise; a blank value is null. */
  static String clean(String value) {
    if (value == null) {
      return null;
    }
    String v = withoutLinks(value, '<', '>', ANY_LINK, "").trim();
    return v.isEmpty() ? null : v;
  }

  private static final List<String> WEB_LINK = List.of("http://", "https://");
  private static final List<String> ANY_LINK = List.of("http:", "https:", "mailto:", "tel:");

  /** The text with {@code instead} for each link in brackets that begins like one of these. */
  private static String withoutLinks(
      String text, char open, char close, List<String> beginnings, String instead) {
    StringBuilder out = new StringBuilder(text.length());
    int kept = 0;
    for (int at = text.indexOf(open); at >= 0; at = text.indexOf(open, Math.max(at + 1, kept))) {
      int link = at + 1;
      if (beginnings.stream().anyMatch(b -> text.startsWith(b, link))) {
        int end = text.indexOf(close, link);
        if (end < 0) {
          break;
        }
        out.append(text, kept, at).append(instead);
        kept = end + 1;
      }
    }
    return kept == 0 ? text : out.append(text, kept, text.length()).toString();
  }

  private static String[] splitName(String name) {
    if (name == null) {
      return new String[] {null, null};
    }
    String n = beforeNextLabel(name.trim().replaceAll("\\s+", " "));
    if (n == null) {
      return new String[] {null, null};
    }
    int space = n.indexOf(' ');
    return space < 0
        ? new String[] {n, null}
        : new String[] {n.substring(0, space), n.substring(space + 1)};
  }

  private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

  /**
   * A name cut where the next field starts, when an email puts several on one line ("Name: Email:
   * sam@example.com" with the name left blank). Null when nothing is left of it.
   */
  private static String beforeNextLabel(String value) {
    Matcher next = NEXT_LABEL.matcher(" " + value);
    String v = next.find() ? (" " + value).substring(0, next.start()).trim() : value;
    return v.isEmpty() ? null : v;
  }

  /** Never a label, an address or a link: a customer cannot be named "Email:" (ADR-142). */
  private static String cleanName(String value) {
    String v = clean(value);
    v = v == null ? null : beforeNextLabel(v);
    return v == null || v.length() > 80 || v.matches("(?i).*[:=@].*|.*https?.*") ? null : v;
  }

  private static String cleanEmail(String value) {
    String v = clean(value);
    if (v == null) {
      return null;
    }
    v = v.toLowerCase(Locale.ROOT);
    return v.length() <= 160 && EMAIL.matcher(v).matches() ? v : null;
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

  /**
   * The email as staff read it: without the text its lead source puts around every enquiry
   * (INT-R-50) and without link targets. A forwarded copy keeps the note and headers above the
   * original it quotes.
   */
  public static String readableText(MailMessage mail) {
    MailMessage inner = looksForwarded(mail) ? unwrapForward(mail) : null;
    MailMessage original = inner == null ? mail : inner;
    Source source = BY_SENDER.get(original.fromAddress() == null ? "" : original.fromAddress());
    if (source == null) {
      return messageText(mail.text());
    }
    // The original's text is always the end of the forwarded copy (unwrapForward).
    String above = mail.text().substring(0, mail.text().length() - original.text().length());
    return messageText(above + LeadEmailText.withoutBoilerplate(source.code(), original.text()));
  }

  /**
   * The texts this email was saved as on a lead before INT-R-50, each with its cleaned form: the
   * whole email (added by a reviewer, or received directly) and, for a forwarded copy, the original
   * it quotes. Texts with nothing to clean are left out.
   */
  public static Map<String, String> earlierTexts(MailMessage mail) {
    Map<String, String> texts = new LinkedHashMap<>();
    texts.put(messageText(mail.text()), readableText(mail));
    MailMessage inner = looksForwarded(mail) ? unwrapForward(mail) : null;
    if (inner != null) {
      texts.put(messageText(inner.text()), readableText(inner));
    }
    texts.entrySet().removeIf(t -> t.getKey().equals(t.getValue()));
    return texts;
  }

  /** The email as text for the lead's timeline, with link targets removed (INT-R-37). */
  public static String messageText(String text) {
    List<String> kept = new ArrayList<>();
    for (String line : text.split("\n")) {
      String t = withoutLinks(line, '<', '>', WEB_LINK, "");
      t = withoutLinks(t, '[', ']', WEB_LINK, "").stripTrailing();
      if (!t.isBlank() || (!kept.isEmpty() && !kept.get(kept.size() - 1).isBlank())) {
        kept.add(t);
      }
    }
    String joined = String.join("\n", kept).trim();
    return joined.length() > MAX_MESSAGE ? joined.substring(0, MAX_MESSAGE) : joined;
  }
}
