package com.cargem.documents.internal.service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A small A4 PDF writer for the signed copy of a customer document (ADR-130): headings, wrapped
 * paragraphs with bold runs, bullets, label and value rows, and the customer's signature drawn from
 * its strokes. It uses the PDF standard fonts (Helvetica, Helvetica-Bold, Courier) with WinAnsi
 * encoding, so nothing is embedded and no library is needed; a character outside that encoding is
 * written as {@code ?}. Pure computation: it reads and writes nothing else.
 */
final class SimplePdf {

  /** A run of text in one weight. */
  record Run(String text, boolean bold) {}

  static final float PAGE_W = 595.28f;
  static final float PAGE_H = 841.89f;
  private static final float MARGIN = 56f;
  private static final float BOTTOM = 52f;
  private static final float WIDTH = PAGE_W - 2 * MARGIN;

  private final List<StringBuilder> pages = new ArrayList<>();
  private final String footer;
  private StringBuilder page;
  private float y;

  SimplePdf(String footer) {
    this.footer = footer;
    newPage();
  }

  // ---------------------------------------------------------------- layout

  void title(String text) {
    para(List.of(new Run(text, true)), 18, 22, 0);
    space(4);
  }

  void heading(List<Run> runs) {
    space(6);
    para(runs.stream().map(r -> new Run(r.text(), true)).toList(), 13, 17, 0);
    space(2);
  }

  void paragraph(List<Run> runs) {
    para(runs, 10.5f, 14.5f, 0);
  }

  void small(String text) {
    para(List.of(new Run(text, false)), 9, 12, 0);
  }

  void bullet(List<Run> runs) {
    ensure(14.5f);
    text(MARGIN + 4, baseline(y - 14.5f, 10.5f, 14.5f), "\u2022", false, 10.5f);
    para(runs, 10.5f, 14.5f, 14);
  }

  /** A label above its value, as the evidence list on screen. */
  void field(String label, String value, boolean mono) {
    ensure(26);
    para(List.of(new Run(label.toUpperCase(Locale.UK), true)), 8, 11, 0);
    if (mono) {
      for (String line : chunk(value == null ? "" : value, 74)) {
        ensure(13);
        y -= 13;
        page.append(String.format(Locale.ROOT, "BT /F3 9 Tf %.2f %.2f Td ", MARGIN, y + 3))
            .append(literal(line))
            .append(" Tj ET\n");
      }
    } else {
      para(
          List.of(new Run(value == null || value.isBlank() ? "Not recorded" : value, false)),
          10,
          13.5f,
          0);
    }
    space(5);
  }

  void label(String label) {
    ensure(40);
    para(List.of(new Run(label.toUpperCase(Locale.UK), true)), 8, 11, 0);
  }

  void space(float points) {
    y -= points;
  }

  void rule() {
    ensure(10);
    y -= 5;
    page.append(
        String.format(
            Locale.ROOT,
            "0.75 G 0.5 w %.2f %.2f m %.2f %.2f l S 0 G\n",
            MARGIN,
            y,
            PAGE_W - MARGIN,
            y));
    y -= 8;
  }

  /**
   * Draws the signature strokes ({@code [x, y]} points in a {@code padW x padH} box, y downwards)
   * scaled into a framed box the width of {@code boxW} points.
   */
  void signature(List<List<List<Integer>>> strokes, int padW, int padH, float boxW) {
    float scale = boxW / padW;
    float boxH = padH * scale;
    ensure(boxH + 8);
    float left = MARGIN;
    float top = y - 4;
    float bottom = top - boxH;
    StringBuilder s = page;
    s.append(
        String.format(
            Locale.ROOT, "0.8 G 0.5 w %.2f %.2f %.2f %.2f re S 0 G\n", left, bottom, boxW, boxH));
    s.append("1.2 w 1 J 1 j\n");
    for (List<List<Integer>> stroke : strokes) {
      if (stroke == null || stroke.isEmpty()) {
        continue;
      }
      for (int i = 0; i < stroke.size(); i++) {
        List<Integer> p = stroke.get(i);
        float px = left + p.get(0) * scale;
        float py = top - p.get(1) * scale;
        s.append(String.format(Locale.ROOT, "%.2f %.2f %s\n", px, py, i == 0 ? "m" : "l"));
        if (stroke.size() == 1) {
          s.append(String.format(Locale.ROOT, "%.2f %.2f l\n", px + 0.6f, py));
        }
      }
      s.append("S\n");
    }
    s.append("0.5 w 0 J 0 j\n");
    y = bottom - 8;
  }

  // ---------------------------------------------------------------- output

  byte[] toBytes(String title) {
    int total = pages.size();
    for (int i = 0; i < total; i++) {
      String text = footer + "  \u00b7  Page " + (i + 1) + " of " + total;
      pages
          .get(i)
          .append("0.4 g ")
          .append(String.format(Locale.ROOT, "BT /F1 8 Tf %.2f %.2f Td ", MARGIN, 32f))
          .append(literal(text))
          .append(" Tj ET 0 g\n");
    }
    List<byte[]> objects = new ArrayList<>();
    objects.add(ascii("<< /Type /Catalog /Pages 2 0 R >>"));
    StringBuilder kids = new StringBuilder();
    for (int i = 0; i < total; i++) {
      kids.append(6 + i * 2).append(" 0 R ");
    }
    objects.add(ascii("<< /Type /Pages /Count " + total + " /Kids [" + kids + "] >>"));
    objects.add(font("Helvetica"));
    objects.add(font("Helvetica-Bold"));
    objects.add(font("Courier"));
    for (int i = 0; i < total; i++) {
      int contents = 7 + i * 2;
      objects.add(
          ascii(
              String.format(
                  Locale.ROOT,
                  "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %.2f %.2f] /Resources << /Font <<"
                      + " /F1 3 0 R /F2 4 0 R /F3 5 0 R >> >> /Contents %d 0 R >>",
                  PAGE_W,
                  PAGE_H,
                  contents)));
      byte[] stream = winAnsi(pages.get(i).toString());
      ByteArrayOutputStream o = new ByteArrayOutputStream();
      o.writeBytes(ascii("<< /Length " + stream.length + " >>\nstream\n"));
      o.writeBytes(stream);
      o.writeBytes(ascii("\nendstream"));
      objects.add(o.toByteArray());
    }
    int info = objects.size() + 1;
    ByteArrayOutputStream infoObj = new ByteArrayOutputStream();
    infoObj.writeBytes(ascii("<< /Title "));
    infoObj.writeBytes(winAnsi(literal(title)));
    infoObj.writeBytes(ascii(" /Producer (Cargem) >>"));
    objects.add(infoObj.toByteArray());

    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.writeBytes(ascii("%PDF-1.4\n"));
    out.writeBytes(new byte[] {'%', (byte) 0xE2, (byte) 0xE3, (byte) 0xCF, (byte) 0xD3, '\n'});
    long[] offsets = new long[objects.size()];
    for (int i = 0; i < objects.size(); i++) {
      offsets[i] = out.size();
      out.writeBytes(ascii((i + 1) + " 0 obj\n"));
      out.writeBytes(objects.get(i));
      out.writeBytes(ascii("\nendobj\n"));
    }
    long xref = out.size();
    StringBuilder x = new StringBuilder();
    x.append("xref\n0 ").append(objects.size() + 1).append("\n0000000000 65535 f \n");
    for (long off : offsets) {
      x.append(String.format(Locale.ROOT, "%010d 00000 n \n", off));
    }
    x.append("trailer\n<< /Size ")
        .append(objects.size() + 1)
        .append(" /Root 1 0 R /Info ")
        .append(info)
        .append(" 0 R >>\nstartxref\n")
        .append(xref)
        .append("\n%%EOF\n");
    out.writeBytes(ascii(x.toString()));
    return out.toByteArray();
  }

  // ---------------------------------------------------------------- internals

  private void newPage() {
    page = new StringBuilder();
    pages.add(page);
    y = PAGE_H - MARGIN;
  }

  private void ensure(float needed) {
    if (y - needed < BOTTOM) {
      newPage();
    }
  }

  /** A word in one weight; {@code space} is true when a space came before it. */
  private record Word(String text, boolean bold, boolean space) {}

  private void para(List<Run> runs, float size, float leading, float indent) {
    List<Word> words = new ArrayList<>();
    boolean pendingSpace = false;
    for (Run r : runs) {
      String t = r.text() == null ? "" : r.text().replace('\t', ' ').replace('\n', ' ');
      int i = 0;
      while (i < t.length()) {
        if (t.charAt(i) == ' ') {
          pendingSpace = true;
          i++;
          continue;
        }
        int j = t.indexOf(' ', i);
        if (j < 0) {
          j = t.length();
        }
        words.add(new Word(t.substring(i, j), r.bold(), pendingSpace && !words.isEmpty()));
        pendingSpace = false;
        i = j;
      }
    }
    float max = WIDTH - indent;
    List<List<Word>> lines = new ArrayList<>();
    List<Word> line = new ArrayList<>();
    float used = 0;
    for (Word w : words) {
      for (Word piece : split(w, size, max)) {
        float gap = line.isEmpty() || !piece.space() ? 0 : width(" ", piece.bold(), size);
        float ww = width(piece.text(), piece.bold(), size);
        if (!line.isEmpty() && used + gap + ww > max) {
          lines.add(line);
          line = new ArrayList<>();
          used = 0;
          gap = 0;
        }
        line.add(piece);
        used += gap + ww;
      }
    }
    if (!line.isEmpty() || lines.isEmpty()) {
      lines.add(line);
    }
    for (List<Word> l : lines) {
      ensure(leading);
      y -= leading;
      float x = MARGIN + indent;
      StringBuilder run = new StringBuilder();
      boolean bold = false;
      for (int k = 0; k < l.size(); k++) {
        Word w = l.get(k);
        if (k > 0 && w.bold() != bold) {
          text(x, baseline(y, size, leading), run.toString(), bold, size);
          x += width(run.toString(), bold, size);
          run.setLength(0);
        }
        bold = w.bold();
        run.append(w.space() && k > 0 ? " " : "").append(w.text());
      }
      if (run.length() > 0) {
        text(x, baseline(y, size, leading), run.toString(), bold, size);
      }
    }
  }

  private static float baseline(float lineBottom, float size, float leading) {
    return lineBottom + (leading - size) / 2 + size * 0.22f;
  }

  /** Breaks a word longer than the line into pieces that fit. */
  private List<Word> split(Word w, float size, float max) {
    if (width(w.text(), w.bold(), size) <= max) {
      return List.of(w);
    }
    List<Word> out = new ArrayList<>();
    StringBuilder cur = new StringBuilder();
    boolean space = w.space();
    for (char c : w.text().toCharArray()) {
      if (cur.length() > 0 && width(cur.toString() + c, w.bold(), size) > max) {
        out.add(new Word(cur.toString(), w.bold(), space));
        space = false;
        cur.setLength(0);
      }
      cur.append(c);
    }
    out.add(new Word(cur.toString(), w.bold(), space));
    return out;
  }

  private void text(float x, float baseline, String t, boolean bold, float size) {
    page.append(
            String.format(
                Locale.ROOT, "BT /%s %.2f Tf %.2f %.2f Td ", bold ? "F2" : "F1", size, x, baseline))
        .append(literal(t))
        .append(" Tj ET\n");
  }

  private static List<String> chunk(String s, int n) {
    List<String> out = new ArrayList<>();
    for (int i = 0; i < s.length(); i += n) {
      out.add(s.substring(i, Math.min(s.length(), i + n)));
    }
    return out.isEmpty() ? List.of("") : out;
  }

  static float width(String s, boolean bold, float size) {
    float units = 0;
    for (int i = 0; i < s.length(); i++) {
      units += glyph(s.charAt(i), bold);
    }
    return units * size / 1000f;
  }

  // Helvetica and Helvetica-Bold advance widths (Adobe AFM), for space (32) to tilde (126).
  private static final short[] REGULAR = {
    278, 278, 355, 556, 556, 889, 667, 191, 333, 333, 389, 584, 278, 333, 278, 278, 556, 556, 556,
    556, 556, 556, 556, 556, 556, 556, 278, 278, 584, 584, 584, 556, 1015, 667, 667, 722, 722, 667,
    611, 778, 722, 278, 500, 667, 556, 833, 722, 778, 667, 778, 722, 667, 611, 722, 667, 944, 667,
    667, 611, 278, 278, 278, 469, 556, 333, 556, 556, 500, 556, 556, 278, 556, 556, 222, 222, 500,
    222, 833, 556, 556, 556, 556, 333, 500, 278, 556, 500, 722, 500, 500, 500, 334, 260, 334, 584
  };
  private static final short[] BOLD = {
    278, 333, 474, 556, 556, 889, 722, 238, 333, 333, 389, 584, 278, 333, 278, 278, 556, 556, 556,
    556, 556, 556, 556, 556, 556, 556, 333, 333, 584, 584, 584, 611, 975, 722, 722, 722, 722, 667,
    611, 778, 722, 278, 556, 722, 611, 833, 722, 778, 667, 778, 722, 667, 611, 722, 667, 944, 667,
    667, 611, 333, 278, 333, 584, 556, 333, 556, 611, 556, 611, 556, 333, 611, 611, 278, 278, 556,
    278, 889, 611, 611, 611, 611, 389, 556, 333, 611, 556, 778, 556, 556, 500, 389, 280, 389, 584
  };

  private static int glyph(char c, boolean bold) {
    if (c >= 32 && c <= 126) {
      return (bold ? BOLD : REGULAR)[c - 32];
    }
    return switch (c) {
      case '\u2018', '\u2019', '\u201a' -> bold ? 278 : 222;
      case '\u201c', '\u201d', '\u201e' -> bold ? 500 : 333;
      case '\u2022' -> 350;
      case '\u2013' -> 556;
      case '\u2014', '\u2026', '\u2030' -> 1000;
      case '\u00b7' -> 278;
      case '\u00a0' -> 278;
      default -> 556;
    };
  }

  /** A PDF string literal, its characters already limited to WinAnsi. */
  static String literal(String s) {
    StringBuilder b = new StringBuilder("(");
    for (int i = 0; i < s.length(); i++) {
      char c = toWinAnsiChar(s.charAt(i));
      if (c == '(' || c == ')' || c == '\\') {
        b.append('\\');
      }
      b.append(c);
    }
    return b.append(')').toString();
  }

  /**
   * Keeps a character the WinAnsi encoding can show; anything else becomes {@code ?}. The
   * characters above 255 that WinAnsi places in 128\u2013159 are kept as they are and mapped to
   * their byte in {@link #winAnsi}.
   */
  private static char toWinAnsiChar(char c) {
    if (c == '\u00a0') {
      return ' ';
    }
    if ((c >= 32 && c <= 126) || (c >= 160 && c <= 255) || winAnsiHigh(c) >= 0) {
      return c;
    }
    return '?';
  }

  private static int winAnsiHigh(char c) {
    return switch (c) {
      case '\u20ac' -> 0x80;
      case '\u201a' -> 0x82;
      case '\u201e' -> 0x84;
      case '\u2026' -> 0x85;
      case '\u2030' -> 0x89;
      case '\u2018' -> 0x91;
      case '\u2019' -> 0x92;
      case '\u201c' -> 0x93;
      case '\u201d' -> 0x94;
      case '\u2022' -> 0x95;
      case '\u2013' -> 0x96;
      case '\u2014' -> 0x97;
      case '\u2122' -> 0x99;
      default -> -1;
    };
  }

  private static byte[] winAnsi(String s) {
    byte[] out = new byte[s.length()];
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      int high = winAnsiHigh(c);
      out[i] = (byte) (high >= 0 ? high : (c <= 255 ? c : '?'));
    }
    return out;
  }

  private static byte[] font(String name) {
    return ascii(
        "<< /Type /Font /Subtype /Type1 /BaseFont /" + name + " /Encoding /WinAnsiEncoding >>");
  }

  private static byte[] ascii(String s) {
    return s.getBytes(StandardCharsets.US_ASCII);
  }
}
