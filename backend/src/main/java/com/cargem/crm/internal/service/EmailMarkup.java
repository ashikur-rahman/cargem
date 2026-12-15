package com.cargem.crm.internal.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The formatting a salesperson can put in a lead email (ADR-100), and its two renderings: the HTML
 * part and the plain-text part of the message. The stored body is this small markup, never HTML, so
 * nothing a user types can reach a mail client as markup: every character of text is escaped when
 * the HTML is built, and a link must be {@code http(s)}.
 *
 * <ul>
 *   <li>A line {@code - item} is a bullet; {@code 1. item} a numbered item; a blank line ends a
 *       paragraph; other line breaks are kept.
 *   <li>{@code **bold**}, {@code *italic*}, {@code __underline__}, {@code [text](https://…)}.
 *   <li>A backslash makes the next {@code \ * _ [ ] - .} literal.
 * </ul>
 *
 * The browser editor writes this format (frontend {@code lib/rich-text.ts}, which also renders it
 * on the lead page); the two must change together.
 */
public final class EmailMarkup {

  private static final String ESCAPABLE = "\\*_[]-.";
  private static final Pattern NUMBERED = Pattern.compile("^(\\d{1,3})\\. (.*)$");
  private static final Pattern SAFE_URL = Pattern.compile("^https?://[^\\s()<>\"']+$");

  private EmailMarkup() {}

  sealed interface Inline permits Text, Span, Link {}

  record Text(String value) implements Inline {}

  record Span(String kind, List<Inline> children) implements Inline {}

  record Link(String url, List<Inline> children) implements Inline {}

  private record Block(String kind, List<String> lines) {}

  /** The HTML part of the email. */
  public static String toHtml(String markup) {
    StringBuilder html =
        new StringBuilder("<div style=\"font-family:Arial,Helvetica,sans-serif;font-size:14px;")
            .append("line-height:1.5\">");
    for (Block block : blocks(markup)) {
      switch (block.kind()) {
        case "p" -> {
          html.append("<p style=\"margin:0 0 12px\">");
          for (int i = 0; i < block.lines().size(); i++) {
            if (i > 0) {
              html.append("<br>");
            }
            html.append(inlineHtml(parseInline(block.lines().get(i))));
          }
          html.append("</p>");
        }
        default -> {
          html.append('<')
              .append(block.kind())
              .append(" style=\"margin:0 0 12px;padding-left:24px\">");
          for (String item : block.lines()) {
            html.append("<li>").append(inlineHtml(parseInline(item))).append("</li>");
          }
          html.append("</").append(block.kind()).append('>');
        }
      }
    }
    return html.append("</div>").toString();
  }

  /** The plain-text part of the email: the same words without markers. */
  public static String toPlain(String markup) {
    List<String> out = new ArrayList<>();
    for (Block block : blocks(markup)) {
      if (!out.isEmpty()) {
        out.add("");
      }
      for (int i = 0; i < block.lines().size(); i++) {
        String text = inlinePlain(parseInline(block.lines().get(i)));
        out.add(
            switch (block.kind()) {
              case "ul" -> "• " + text;
              case "ol" -> (i + 1) + ". " + text;
              default -> text;
            });
      }
    }
    return String.join("\n", out);
  }

  private static List<Block> blocks(String markup) {
    List<Block> blocks = new ArrayList<>();
    Block current = null;
    for (String line : markup.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1)) {
      Matcher numbered = NUMBERED.matcher(line);
      String kind;
      String content;
      if (line.startsWith("- ")) {
        kind = "ul";
        content = line.substring(2);
      } else if (numbered.matches()) {
        kind = "ol";
        content = numbered.group(2);
      } else if (line.isBlank()) {
        current = null;
        continue;
      } else {
        kind = "p";
        content = line;
      }
      if (current == null || !current.kind().equals(kind)) {
        current = new Block(kind, new ArrayList<>());
        blocks.add(current);
      }
      current.lines().add(content);
    }
    return blocks;
  }

  private static final class Frame {
    final String kind;
    final String marker;
    final List<Inline> children = new ArrayList<>();

    Frame(String kind, String marker) {
      this.kind = kind;
      this.marker = marker;
    }
  }

  static List<Inline> parseInline(String s) {
    Deque<Frame> stack = new ArrayDeque<>();
    stack.push(new Frame(null, ""));
    int i = 0;
    while (i < s.length()) {
      char c = s.charAt(i);
      if (c == '\\' && i + 1 < s.length() && ESCAPABLE.indexOf(s.charAt(i + 1)) >= 0) {
        text(stack.peek(), String.valueOf(s.charAt(i + 1)));
        i += 2;
      } else if (s.startsWith("**", i)) {
        toggle(stack, "b", "**");
        i += 2;
      } else if (s.startsWith("__", i)) {
        toggle(stack, "u", "__");
        i += 2;
      } else if (c == '*') {
        toggle(stack, "i", "*");
        i += 1;
      } else if (c == '[') {
        int end = link(s, i, stack.peek());
        if (end < 0) {
          text(stack.peek(), "[");
          i += 1;
        } else {
          i = end;
        }
      } else {
        text(stack.peek(), String.valueOf(c));
        i += 1;
      }
    }
    // An opener never closed is literal text, not formatting.
    while (stack.size() > 1) {
      Frame open = stack.pop();
      text(stack.peek(), open.marker);
      for (Inline child : open.children) {
        if (child instanceof Text t) {
          text(stack.peek(), t.value());
        } else {
          stack.peek().children.add(child);
        }
      }
    }
    return stack.peek().children;
  }

  /** Parses {@code [text](url)} at {@code start}; returns the index after it, or -1. */
  private static int link(String s, int start, Frame into) {
    int close = -1;
    for (int j = start + 1; j < s.length(); j++) {
      char c = s.charAt(j);
      if (c == '\\') {
        j++;
      } else if (c == '[') {
        return -1;
      } else if (c == ']') {
        close = j;
        break;
      }
    }
    if (close < 0 || !s.startsWith("](", close)) {
      return -1;
    }
    int end = s.indexOf(')', close + 2);
    if (end < 0) {
      return -1;
    }
    String url = s.substring(close + 2, end);
    if (!SAFE_URL.matcher(url).matches()) {
      return -1;
    }
    into.children.add(new Link(url, parseInline(s.substring(start + 1, close))));
    return end + 1;
  }

  private static void toggle(Deque<Frame> stack, String kind, String marker) {
    if (kind.equals(stack.peek().kind)) {
      Frame done = stack.pop();
      stack.peek().children.add(new Span(kind, done.children));
    } else if (stack.stream().anyMatch(f -> kind.equals(f.kind))) {
      text(stack.peek(), marker); // crossing markers: keep the text, drop the formatting
    } else {
      stack.push(new Frame(kind, marker));
    }
  }

  private static void text(Frame frame, String value) {
    List<Inline> children = frame.children;
    if (!children.isEmpty() && children.get(children.size() - 1) instanceof Text last) {
      children.set(children.size() - 1, new Text(last.value() + value));
    } else {
      children.add(new Text(value));
    }
  }

  private static String inlineHtml(List<Inline> inlines) {
    StringBuilder html = new StringBuilder();
    for (Inline inline : inlines) {
      switch (inline) {
        case Text t -> html.append(escape(t.value()));
        case Span sp -> {
          String tag =
              switch (sp.kind()) {
                case "b" -> "strong";
                case "i" -> "em";
                default -> "u";
              };
          html.append('<')
              .append(tag)
              .append('>')
              .append(inlineHtml(sp.children()))
              .append("</")
              .append(tag)
              .append('>');
        }
        case Link l ->
            html.append("<a href=\"")
                .append(escape(l.url()))
                .append("\">")
                .append(inlineHtml(l.children()))
                .append("</a>");
      }
    }
    return html.toString();
  }

  private static String inlinePlain(List<Inline> inlines) {
    StringBuilder text = new StringBuilder();
    for (Inline inline : inlines) {
      switch (inline) {
        case Text t -> text.append(t.value());
        case Span sp -> text.append(inlinePlain(sp.children()));
        case Link l -> {
          String label = inlinePlain(l.children());
          text.append(label.equals(l.url()) ? label : label + " (" + l.url() + ")");
        }
      }
    }
    return text.toString();
  }

  private static String escape(String s) {
    StringBuilder out = new StringBuilder(s.length());
    for (char c : s.toCharArray()) {
      switch (c) {
        case '&' -> out.append("&amp;");
        case '<' -> out.append("&lt;");
        case '>' -> out.append("&gt;");
        case '"' -> out.append("&quot;");
        case '\'' -> out.append("&#39;");
        default -> out.append(c);
      }
    }
    return out.toString();
  }
}
