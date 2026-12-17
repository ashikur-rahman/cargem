package com.cargem.documents.internal.service;

import com.cargem.documents.api.TemplateDtos.Block;
import com.cargem.documents.api.TemplateDtos.Field;
import com.cargem.documents.api.TemplateDtos.FieldType;
import com.cargem.documents.api.TemplateDtos.Problem;
import com.cargem.documents.api.TemplateDtos.Span;
import com.cargem.documents.api.TemplateDtos.SystemField;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The logic-less template renderer and field validator (ADR-121, TPL-R-2…5).
 *
 * <p>A body is plain text with {@code {{key}}} placeholders and four formatting marks: a blank line
 * between paragraphs, {@code # } for a heading, {@code - } for a bullet and {@code **bold**}. There
 * are no conditions, loops or raw HTML, so a template author cannot put markup into a customer
 * page, and every value is escaped where it lands. Pure functions: no database, no Spring.
 */
public final class TemplateEngine {

  private TemplateEngine() {}

  /** The fields the platform fills (§4.3). Authors use them; they cannot invent new ones. */
  public static final List<SystemField> SYSTEM_FIELDS =
      List.of(
          new SystemField("customer.firstName", "Customer first name", "Sam"),
          new SystemField("customer.fullName", "Customer full name", "Sam Taylor"),
          new SystemField("customer.email", "Customer email", "sam.taylor@example.com"),
          new SystemField("dealership.name", "Dealership name", "Cargem"),
          new SystemField("dealership.phone", "Dealership phone", "020 0000 0000"),
          new SystemField("site.name", "Site", "Rainham"),
          new SystemField("salesperson.name", "Salesperson name", "Jordan Smith"),
          new SystemField("salesperson.email", "Salesperson email", "jordan@example.com"),
          new SystemField(
              "document.link", "Secure document link", "https://cargem.example/d/sample-link"),
          new SystemField("document.reference", "Document reference", "IDD-000123"),
          new SystemField("today", "Today's date", "17 December 2026"),
          new SystemField("vehicle.description", "Vehicle", "2019 Ford Focus 1.0 EcoBoost"),
          new SystemField("vehicle.registration", "Registration", "AB19 CDE"));

  public static final Set<String> SYSTEM_KEYS = systemKeys();

  private static final Pattern PLACEHOLDER =
      Pattern.compile("\\{\\{\\s*([A-Za-z][A-Za-z0-9.]*)\\s*}}");
  private static final Pattern BOLD = Pattern.compile("\\*\\*(.+?)\\*\\*");
  private static final Pattern MONEY = Pattern.compile("^\\d{1,9}(\\.\\d{1,2})?$");
  private static final Pattern INTEGER = Pattern.compile("^-?\\d{1,9}$");
  private static final Pattern PERCENT = Pattern.compile("^\\d{1,3}(\\.\\d{1,2})?$");
  private static final DateTimeFormatter LONG_DATE =
      DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.UK);
  // Private-use characters mark a placeholder's position while the literal text is escaped and
  // formatted, so a value can never be read as formatting.
  private static final char OPEN = '';
  private static final char CLOSE = '';

  private static Set<String> systemKeys() {
    Set<String> keys = new LinkedHashSet<>();
    SYSTEM_FIELDS.forEach(f -> keys.add(f.key()));
    return Set.copyOf(keys);
  }

  /** Every distinct placeholder key in the text, in order of first use. */
  public static Set<String> placeholders(String text) {
    Set<String> keys = new LinkedHashSet<>();
    if (text == null) {
      return keys;
    }
    Matcher m = PLACEHOLDER.matcher(text);
    while (m.find()) {
      keys.add(m.group(1));
    }
    return keys;
  }

  // ---------------------------------------------------------------- template validation (TPL-R-4)

  /**
   * Problems that stop a template version being saved: unknown placeholders, duplicate or reserved
   * field keys, a choice field with no choices, or a required field the text never uses.
   */
  public static List<String> validateDefinition(
      String kind,
      String subject,
      String body,
      String consentText,
      List<Field> fields,
      boolean acknowledgementRequired,
      boolean signatureRequired,
      Integer linkValidDays) {
    List<String> problems = new ArrayList<>();
    Set<String> declared = new HashSet<>();
    for (Field f : fields) {
      if (!declared.add(f.key())) {
        problems.add("The field key \"" + f.key() + "\" is used twice.");
      }
      if (SYSTEM_KEYS.contains(f.key())) {
        problems.add("\"" + f.key() + "\" is a system field and cannot be redefined.");
      }
      if (f.type() == FieldType.CHOICE && (f.choices() == null || f.choices().isEmpty())) {
        problems.add("The choice field \"" + f.label() + "\" needs at least one option.");
      }
      if (f.min() != null && f.max() != null && f.min() > f.max()) {
        problems.add("The field \"" + f.label() + "\" has a minimum above its maximum.");
      }
    }
    Set<String> used = new LinkedHashSet<>();
    used.addAll(placeholders(subject));
    used.addAll(placeholders(body));
    used.addAll(placeholders(consentText));
    for (String key : used) {
      if (!declared.contains(key) && !SYSTEM_KEYS.contains(key)) {
        problems.add("The placeholder {{" + key + "}} matches no field.");
      }
    }
    for (Field f : fields) {
      if (f.required() && !used.contains(f.key())) {
        problems.add("The required field \"" + f.label() + "\" is not used in the text.");
      }
    }
    if ("MESSAGE".equals(kind)) {
      if (subject == null || subject.isBlank()) {
        problems.add("A message needs a subject line.");
      }
      if (acknowledgementRequired || signatureRequired) {
        problems.add("A message cannot ask for an acknowledgement or a signature.");
      }
    } else {
      if (linkValidDays == null) {
        problems.add("A document needs a link validity, in days.");
      }
      if (acknowledgementRequired && signatureRequired) {
        problems.add("Choose an acknowledgement or a signature, not both.");
      }
      if ((acknowledgementRequired || signatureRequired)
          && (consentText == null || consentText.isBlank())) {
        problems.add("Write the consent sentence the customer ticks.");
      }
    }
    return problems;
  }

  // ---------------------------------------------------------------- staff values (TPL-R-5)

  /** The outcome of checking staff values: the problems, and each value in canonical form. */
  public record Checked(List<Problem> problems, Map<String, String> values) {
    public boolean complete() {
      return problems.isEmpty();
    }
  }

  /** Checks every staff field against its type. A blank optional field is simply absent. */
  public static Checked check(List<Field> fields, Map<String, String> raw) {
    Map<String, String> input = raw == null ? Map.of() : raw;
    List<Problem> problems = new ArrayList<>();
    Map<String, String> values = new LinkedHashMap<>();
    for (Field f : fields) {
      String v = input.get(f.key());
      v = v == null ? "" : v.strip();
      if (v.isEmpty()) {
        if (f.required()) {
          problems.add(new Problem(f.key(), "Enter " + lowerFirst(f.label()) + "."));
        }
        continue;
      }
      String error = null;
      String canonical = v;
      switch (f.type()) {
        case TEXT -> error = v.length() > 500 ? "Use 500 characters or fewer." : null;
        case MULTILINE -> error = v.length() > 2000 ? "Use 2,000 characters or fewer." : null;
        case MONEY -> {
          String n = v.replace(",", "").replace("£", "").strip();
          if (!MONEY.matcher(n).matches()) {
            error = "Enter an amount in pounds, like 122 or 122.50.";
          } else {
            canonical = new BigDecimal(n).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
            error = range(f, new BigDecimal(n));
          }
        }
        case INTEGER -> {
          if (!INTEGER.matcher(v).matches()) {
            error = "Enter a whole number.";
          } else {
            error = range(f, new BigDecimal(v));
          }
        }
        case PERCENT -> {
          String n = v.replace("%", "").strip();
          if (!PERCENT.matcher(n).matches()
              || new BigDecimal(n).compareTo(BigDecimal.valueOf(100)) > 0) {
            error = "Enter a percentage between 0 and 100, like 0.9.";
          } else {
            canonical = new BigDecimal(n).stripTrailingZeros().toPlainString();
          }
        }
        case DATE -> {
          try {
            canonical = LocalDate.parse(v).toString();
          } catch (DateTimeParseException ex) {
            error = "Enter a date.";
          }
        }
        case CHOICE ->
            error =
                f.choices() != null && f.choices().contains(v)
                    ? null
                    : "Choose one of the options.";
      }
      if (error != null) {
        problems.add(new Problem(f.key(), f.label() + ": " + error));
      } else {
        values.put(f.key(), canonical);
      }
    }
    return new Checked(problems, values);
  }

  private static String range(Field f, BigDecimal n) {
    if (f.min() != null && n.compareTo(BigDecimal.valueOf(f.min())) < 0) {
      return "The smallest allowed is " + f.min() + ".";
    }
    if (f.max() != null && n.compareTo(BigDecimal.valueOf(f.max())) > 0) {
      return "The largest allowed is " + f.max() + ".";
    }
    return null;
  }

  private static String lowerFirst(String s) {
    return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
  }

  /** A canonical value as the customer reads it: £1,234.00, 0.9%, 17 December 2026. */
  public static String display(Field f, String canonical) {
    return switch (f.type()) {
      case MONEY -> {
        DecimalFormat df =
            new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.UK));
        yield "£" + df.format(new BigDecimal(canonical));
      }
      case PERCENT -> canonical + "%";
      case DATE -> LocalDate.parse(canonical).format(LONG_DATE);
      default -> canonical;
    };
  }

  // ---------------------------------------------------------------- rendering (TPL-R-2, TPL-R-3)

  /**
   * Resolves each placeholder to the text to show, or null when it has no value (the preview then
   * shows the field's label in brackets).
   */
  public record Resolved(Function<String, String> value, Function<String, String> label) {}

  /**
   * Builds the resolver from the system values, the checked staff values and the field labels. With
   * {@code showGaps} a missing value is shown as its label in brackets (the preview); without it a
   * missing optional value is simply left out (the text a customer receives).
   */
  public static Resolved resolver(
      Map<String, String> system, List<Field> fields, Map<String, String> staff, boolean showGaps) {
    Map<String, Field> byKey = new LinkedHashMap<>();
    fields.forEach(f -> byKey.put(f.key(), f));
    Map<String, String> sysLabels = new LinkedHashMap<>();
    SYSTEM_FIELDS.forEach(s -> sysLabels.put(s.key(), s.label()));
    return new Resolved(
        key -> {
          Field f = byKey.get(key);
          if (f != null) {
            String v = staff.get(key);
            return v == null ? null : display(f, v);
          }
          String v = system.get(key);
          return v == null || v.isEmpty() ? null : v;
        },
        key -> {
          if (!showGaps) {
            return null;
          }
          Field f = byKey.get(key);
          return f != null ? f.label() : sysLabels.getOrDefault(key, key);
        });
  }

  /** One line of text (a subject, a consent sentence): placeholders only, no formatting. */
  public static String renderLine(String text, Resolved r) {
    if (text == null) {
      return null;
    }
    Matcher m = PLACEHOLDER.matcher(text);
    StringBuilder out = new StringBuilder();
    while (m.find()) {
      String v = r.value().apply(m.group(1));
      String label = r.label().apply(m.group(1));
      String shown = v != null ? v : label == null ? "" : "[" + label + "]";
      m.appendReplacement(out, Matcher.quoteReplacement(shown));
    }
    m.appendTail(out);
    return out.toString().replaceAll("[\\r\\n]+", " ");
  }

  /** The body as plain text, for the text part of an email and for the frozen copy's hash. */
  public static String renderText(String body, Resolved r) {
    StringBuilder out = new StringBuilder();
    for (String line : body.replace("\r\n", "\n").split("\n", -1)) {
      String t = line.startsWith("# ") ? line.substring(2) : line;
      t = renderLine(t.replace("**", ""), r);
      out.append(line.startsWith("# ") ? t.toUpperCase(Locale.UK) : t).append('\n');
    }
    return out.toString().strip() + "\n";
  }

  /** The body as safe HTML: every literal and every value escaped, then the four marks applied. */
  public static String renderHtml(String body, Resolved r) {
    List<String> lines = List.of(body.replace("\r\n", "\n").split("\n", -1));
    StringBuilder html = new StringBuilder();
    List<String> paragraph = new ArrayList<>();
    List<String> bullets = new ArrayList<>();
    Runnable[] flush = new Runnable[1];
    flush[0] =
        () -> {
          if (!paragraph.isEmpty()) {
            html.append("<p>").append(String.join("<br>", paragraph)).append("</p>\n");
            paragraph.clear();
          }
          if (!bullets.isEmpty()) {
            html.append("<ul>");
            bullets.forEach(b -> html.append("<li>").append(b).append("</li>"));
            html.append("</ul>\n");
            bullets.clear();
          }
        };
    for (String line : lines) {
      if (line.isBlank()) {
        flush[0].run();
      } else if (line.startsWith("# ")) {
        flush[0].run();
        html.append("<h2>").append(inline(line.substring(2), r)).append("</h2>\n");
      } else if (line.startsWith("- ")) {
        if (!paragraph.isEmpty()) {
          flush[0].run();
        }
        bullets.add(inline(line.substring(2), r));
      } else {
        if (!bullets.isEmpty()) {
          flush[0].run();
        }
        paragraph.add(inline(line, r));
      }
    }
    flush[0].run();
    return html.toString();
  }

  /**
   * The body as structured blocks, for screens to draw as elements (no HTML reaches the browser,
   * AGENTS §6.7). Same grammar as {@link #renderHtml}.
   */
  public static List<Block> renderBlocks(String body, Resolved r) {
    List<Block> blocks = new ArrayList<>();
    List<List<Span>> paragraph = new ArrayList<>();
    List<List<Span>> bullets = new ArrayList<>();
    Runnable flush =
        () -> {
          if (!paragraph.isEmpty()) {
            blocks.add(new Block("PARAGRAPH", List.copyOf(paragraph)));
            paragraph.clear();
          }
          if (!bullets.isEmpty()) {
            blocks.add(new Block("BULLETS", List.copyOf(bullets)));
            bullets.clear();
          }
        };
    for (String line : body.replace("\r\n", "\n").split("\n", -1)) {
      if (line.isBlank()) {
        flush.run();
      } else if (line.startsWith("# ")) {
        flush.run();
        blocks.add(new Block("HEADING", List.of(spans(line.substring(2), r))));
      } else if (line.startsWith("- ")) {
        if (!paragraph.isEmpty()) {
          flush.run();
        }
        bullets.add(spans(line.substring(2), r));
      } else {
        if (!bullets.isEmpty()) {
          flush.run();
        }
        paragraph.add(spans(line, r));
      }
    }
    flush.run();
    return blocks;
  }

  private static List<Span> spans(String line, Resolved r) {
    List<String> keys = new ArrayList<>();
    String clean = line.replace(String.valueOf(OPEN), "").replace(String.valueOf(CLOSE), "");
    Matcher m = PLACEHOLDER.matcher(clean);
    StringBuilder marked = new StringBuilder();
    while (m.find()) {
      keys.add(m.group(1));
      m.appendReplacement(
          marked, Matcher.quoteReplacement(OPEN + String.valueOf(keys.size() - 1) + CLOSE));
    }
    m.appendTail(marked);
    List<Span> out = new ArrayList<>();
    String text = marked.toString();
    Matcher b = BOLD.matcher(text);
    int at = 0;
    while (b.find()) {
      split(text.substring(at, b.start()), false, keys, r, out);
      split(b.group(1), true, keys, r, out);
      at = b.end();
    }
    split(text.substring(at), false, keys, r, out);
    return out;
  }

  private static void split(String s, boolean bold, List<String> keys, Resolved r, List<Span> out) {
    int i = 0;
    while (i < s.length()) {
      int open = s.indexOf(OPEN, i);
      if (open < 0) {
        out.add(new Span(s.substring(i), bold, false));
        return;
      }
      if (open > i) {
        out.add(new Span(s.substring(i, open), bold, false));
      }
      int close = s.indexOf(CLOSE, open);
      String key = keys.get(Integer.parseInt(s.substring(open + 1, close)));
      String v = r.value().apply(key);
      if (v != null) {
        out.add(new Span(v, bold, false));
      } else if (r.label().apply(key) != null) {
        out.add(new Span("[" + r.label().apply(key) + "]", bold, true));
      }
      i = close + 1;
    }
  }

  private static String inline(String line, Resolved r) {
    List<String> keys = new ArrayList<>();
    Matcher m =
        PLACEHOLDER.matcher(
            line.replace(String.valueOf(OPEN), "").replace(String.valueOf(CLOSE), ""));
    StringBuilder marked = new StringBuilder();
    while (m.find()) {
      keys.add(m.group(1));
      m.appendReplacement(
          marked, Matcher.quoteReplacement(OPEN + String.valueOf(keys.size() - 1) + CLOSE));
    }
    m.appendTail(marked);
    String html = BOLD.matcher(escape(marked.toString())).replaceAll("<strong>$1</strong>");
    StringBuilder out = new StringBuilder();
    int i = 0;
    while (i < html.length()) {
      char c = html.charAt(i);
      if (c == OPEN) {
        int end = html.indexOf(CLOSE, i);
        String key = keys.get(Integer.parseInt(html.substring(i + 1, end)));
        String v = r.value().apply(key);
        if (v != null) {
          out.append(escape(v).replace("\n", "<br>"));
        } else if (r.label().apply(key) != null) {
          out.append("<mark class=\"tpl-missing\">[")
              .append(escape(r.label().apply(key)))
              .append("]</mark>");
        }
        i = end + 1;
      } else {
        out.append(c);
        i++;
      }
    }
    return out.toString();
  }

  /** HTML-escapes text, including quotes, so it is safe in element content and attributes. */
  public static String escape(String s) {
    StringBuilder b = new StringBuilder(s.length() + 16);
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case '&' -> b.append("&amp;");
        case '<' -> b.append("&lt;");
        case '>' -> b.append("&gt;");
        case '"' -> b.append("&quot;");
        case '\'' -> b.append("&#39;");
        default -> b.append(c);
      }
    }
    return b.toString();
  }

  /** The sample values of the system fields, for previews in Settings. */
  public static Map<String, String> sampleSystemValues() {
    Map<String, String> m = new LinkedHashMap<>();
    SYSTEM_FIELDS.forEach(s -> m.put(s.key(), s.sample()));
    return m;
  }
}
