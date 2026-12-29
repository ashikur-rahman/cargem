import { createElement, Fragment, type ReactNode } from "react";

/**
 * The email formatting of ADR-100, in the browser: turn what the editor shows into the stored
 * markup (`toMarkup`), and show stored markup again (`renderMarkup`). The server renders the same
 * markup into the email (`EmailMarkup.java`); the two must change together.
 *
 * `**bold**`, `*italic*`, `__underline__`, `[text](https://…)`; a line `- item` or `1. item` is a
 * list item; a backslash makes the next `\ * _ [ ] - .` literal. Rendering builds React elements,
 * never HTML strings, so nothing typed becomes markup.
 */

const ESCAPABLE = "\\*_[]-.";
const SAFE_URL = /^https?:\/\/[^\s()<>"']+$/;

type Inline =
  | { t: "text"; v: string }
  | { t: "b" | "i" | "u"; c: Inline[] }
  | { t: "a"; href: string; c: Inline[] };

type Frame = { kind: "b" | "i" | "u" | null; marker: string; c: Inline[] };

function pushText(into: Inline[], v: string) {
  const last = into[into.length - 1];
  if (last && last.t === "text") last.v += v;
  else into.push({ t: "text", v });
}

export function parseInline(s: string): Inline[] {
  const stack: Frame[] = [{ kind: null, marker: "", c: [] }];
  const top = () => stack[stack.length - 1]!;
  const toggle = (kind: "b" | "i" | "u", marker: string) => {
    if (top().kind === kind) {
      const done = stack.pop()!;
      top().c.push({ t: kind, c: done.c });
    } else if (stack.some((f) => f.kind === kind)) {
      pushText(top().c, marker);
    } else {
      stack.push({ kind, marker, c: [] });
    }
  };
  let i = 0;
  while (i < s.length) {
    const ch = s[i]!;
    if (ch === "\\" && i + 1 < s.length && ESCAPABLE.includes(s[i + 1]!)) {
      pushText(top().c, s[i + 1]!);
      i += 2;
    } else if (s.startsWith("**", i)) {
      toggle("b", "**");
      i += 2;
    } else if (s.startsWith("__", i)) {
      toggle("u", "__");
      i += 2;
    } else if (ch === "*") {
      toggle("i", "*");
      i += 1;
    } else if (ch === "[") {
      const end = parseLink(s, i, top().c);
      if (end < 0) {
        pushText(top().c, "[");
        i += 1;
      } else {
        i = end;
      }
    } else {
      pushText(top().c, ch);
      i += 1;
    }
  }
  while (stack.length > 1) {
    const open = stack.pop()!;
    pushText(top().c, open.marker);
    for (const child of open.c) {
      if (child.t === "text") pushText(top().c, child.v);
      else top().c.push(child);
    }
  }
  return top().c;
}

function parseLink(s: string, start: number, into: Inline[]): number {
  let close = -1;
  for (let j = start + 1; j < s.length; j++) {
    const ch = s[j];
    if (ch === "\\") j++;
    else if (ch === "[") return -1;
    else if (ch === "]") {
      close = j;
      break;
    }
  }
  if (close < 0 || !s.startsWith("](", close)) return -1;
  const end = s.indexOf(")", close + 2);
  if (end < 0) return -1;
  const href = s.slice(close + 2, end);
  if (!SAFE_URL.test(href)) return -1;
  into.push({ t: "a", href, c: parseInline(s.slice(start + 1, close)) });
  return end + 1;
}

type Block = { kind: "p" | "ul" | "ol"; lines: string[] };

export function blocks(markup: string): Block[] {
  const out: Block[] = [];
  let current: Block | null = null;
  for (const line of markup.replace(/\r\n?/g, "\n").split("\n")) {
    let kind: Block["kind"];
    let content: string;
    const numbered = /^(\d{1,3})\. (.*)$/.exec(line);
    if (line.startsWith("- ")) {
      kind = "ul";
      content = line.slice(2);
    } else if (numbered) {
      kind = "ol";
      content = numbered[2]!;
    } else if (line.trim() === "") {
      current = null;
      continue;
    } else {
      kind = "p";
      content = line;
    }
    if (!current || current.kind !== kind) {
      current = { kind, lines: [] };
      out.push(current);
    }
    current.lines.push(content);
  }
  return out;
}

function inlineNodes(inlines: Inline[]): ReactNode[] {
  return inlines.map((n, k) => {
    if (n.t === "text") return createElement(Fragment, { key: k }, n.v);
    if (n.t === "a") {
      return createElement(
        "a",
        { key: k, href: n.href, target: "_blank", rel: "noopener noreferrer" },
        ...inlineNodes(n.c),
      );
    }
    const tag = n.t === "b" ? "strong" : n.t === "i" ? "em" : "u";
    return createElement(tag, { key: k }, ...inlineNodes(n.c));
  });
}

/** Stored email markup as React elements, for the lead's conversation. */
export function renderMarkup(markup: string): ReactNode {
  return createElement(
    Fragment,
    null,
    ...blocks(markup).map((b, k) => {
      if (b.kind === "p") {
        return createElement(
          "p",
          { key: k },
          ...b.lines.flatMap((line, i) => [
            ...(i > 0 ? [createElement("br", { key: `br${i}` })] : []),
            createElement(Fragment, { key: `l${i}` }, ...inlineNodes(parseInline(line))),
          ]),
        );
      }
      return createElement(
        b.kind,
        { key: k },
        ...b.lines.map((line, i) => createElement("li", { key: i }, ...inlineNodes(parseInline(line)))),
      );
    }),
  );
}

function inlineText(inlines: Inline[]): string {
  return inlines.map((n) => (n.t === "text" ? n.v : inlineText(n.c))).join("");
}

/** Stored email markup as plain words, one line per line, for a short extract. */
export function markupToText(markup: string): string {
  return blocks(markup)
    .flatMap((b) =>
      b.lines.map((line, i) => {
        const words = inlineText(parseInline(line));
        if (b.kind === "p") return words;
        return b.kind === "ul" ? `- ${words}` : `${i + 1}. ${words}`;
      }),
    )
    .join("\n");
}

/* ---------- editor DOM → markup ---------- */

/** The parts of a DOM node the serialiser reads, so it can be tested without a browser. */
export interface MarkupNode {
  nodeType: number;
  nodeName: string;
  textContent: string | null;
  childNodes: ArrayLike<MarkupNode>;
  getAttribute?: (name: string) => string | null;
}

const MARKER: Record<string, string> = { B: "**", STRONG: "**", I: "*", EM: "*", U: "__" };

class Builder {
  lines: string[] = [""];
  private open: { marker: string; written: boolean }[] = [];

  private get line() {
    return this.lines[this.lines.length - 1]!;
  }
  private append(s: string) {
    this.lines[this.lines.length - 1] = this.line + s;
  }
  raw(s: string) {
    this.append(s);
  }
  text(s: string, listItem: boolean) {
    if (!s) return;
    let escaped = s.replace(/\u00a0/g, " ").replace(/[\\*_[\]]/g, "\\$&");
    if (this.line === "" && !listItem) {
      // A typed "- " or "1. " at the start of a line is text, not a list item.
      escaped = escaped.replace(/^- /, "\\- ").replace(/^(\d{1,3})\. /, "$1\\. ");
    }
    for (const o of this.open) {
      if (!o.written) {
        this.append(o.marker);
        o.written = true;
      }
    }
    this.append(escaped);
  }
  openMarker(marker: string) {
    this.open.push({ marker, written: false });
  }
  closeMarker() {
    const o = this.open.pop();
    if (o?.written) this.append(o.marker);
  }
  newline() {
    for (const o of [...this.open].reverse()) {
      if (o.written) this.append(o.marker);
      o.written = false;
    }
    this.lines.push("");
  }
  ensureLineStart() {
    if (this.line !== "") this.newline();
  }
}

function walk(node: MarkupNode, b: Builder, listItem: boolean) {
  if (node.nodeType === 3) {
    b.text(node.textContent ?? "", listItem);
    return;
  }
  if (node.nodeType !== 1) return;
  const name = node.nodeName.toUpperCase();
  const children = () => {
    for (let i = 0; i < node.childNodes.length; i++) walk(node.childNodes[i]!, b, listItem);
  };
  if (name === "BR") {
    b.newline();
  } else if (MARKER[name]) {
    b.openMarker(MARKER[name]!);
    children();
    b.closeMarker();
  } else if (name === "A") {
    const href = node.getAttribute?.("href") ?? "";
    const label = (node.textContent ?? "").replace(/\s+/g, " ").trim();
    if (SAFE_URL.test(href) && label) {
      b.text("", listItem);
      b.raw(`[${label.replace(/[\\*_[\]]/g, "\\$&")}](${href})`);
    } else {
      children();
    }
  } else if (name === "UL" || name === "OL") {
    b.ensureLineStart();
    let n = 0;
    for (let i = 0; i < node.childNodes.length; i++) {
      const li = node.childNodes[i]!;
      if (li.nodeName.toUpperCase() !== "LI") continue;
      n += 1;
      b.ensureLineStart();
      b.raw(name === "UL" ? "- " : `${n}. `);
      for (let j = 0; j < li.childNodes.length; j++) walk(li.childNodes[j]!, b, true);
    }
    b.ensureLineStart();
  } else if (name === "DIV" || name === "P") {
    b.ensureLineStart();
    children();
    b.ensureLineStart();
  } else {
    children();
  }
}

/** What the editor shows, as the stored markup. */
export function toMarkup(root: MarkupNode): string {
  const b = new Builder();
  for (let i = 0; i < root.childNodes.length; i++) walk(root.childNodes[i]!, b, false);
  return b.lines
    .map((l) => l.replace(/\s+$/, ""))
    .join("\n")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}
