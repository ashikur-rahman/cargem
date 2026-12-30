import { describe, expect, it } from "vitest";
import { renderToStaticMarkup } from "react-dom/server";
import { type MarkupNode, markupToText, renderMarkup, toMarkup } from "./rich-text";

const text = (v: string): MarkupNode => ({ nodeType: 3, nodeName: "#text", textContent: v, childNodes: [] });
const el = (name: string, children: MarkupNode[], href?: string): MarkupNode => ({
  nodeType: 1,
  nodeName: name,
  textContent: children.map((c) => c.textContent ?? "").join(""),
  childNodes: children,
  getAttribute: (n) => (n === "href" ? (href ?? null) : null),
});

describe("toMarkup (editor to stored markup)", () => {
  it("writes formatting, lines and lists the way the browser editor builds them", () => {
    const root = el("DIV", [
      text("Hello "),
      el("B", [text("Rosa")]),
      el("DIV", [el("BR", [])]),
      el("DIV", [el("I", [text("Thanks")]), text(" and "), el("U", [text("see")])]),
      el("UL", [el("LI", [text("Two keys")]), el("LI", [text("Full history")])]),
      el("DIV", [el("A", [text("the car")], "https://cargem.co.uk/c")]),
    ]);
    expect(toMarkup(root)).toBe(
      "Hello **Rosa**\n\n*Thanks* and __see__\n- Two keys\n- Full history\n[the car](https://cargem.co.uk/c)",
    );
  });

  it("escapes what the user typed so it stays text", () => {
    const root = el("DIV", [text("2 * 3, john_smith [x]"), el("DIV", [text("- not a list")])]);
    expect(toMarkup(root)).toBe("2 \\* 3, john\\_smith \\[x\\]\n\\- not a list");
  });

  it("drops a link that is not http(s), keeping its text", () => {
    const root = el("DIV", [el("A", [text("click")], "javascript:alert(1)")]);
    expect(toMarkup(root)).toBe("click");
  });
});

describe("renderMarkup (stored markup to the screen)", () => {
  it("shows formatting and lists, and escapes typed HTML", () => {
    const html = renderToStaticMarkup(
      renderMarkup("Hi **Rosa** <b>x</b>\n\n- one\n- two\n\n[site](https://a.test/)"),
    );
    expect(html).toContain("Hi <strong>Rosa</strong> &lt;b&gt;x&lt;/b&gt;");
    expect(html).toContain("<ul><li>one</li><li>two</li></ul>");
    expect(html).toContain('<a href="https://a.test/" target="_blank" rel="noopener noreferrer">site</a>');
  });

  it("round-trips: markup written by the editor renders back to the same words", () => {
    const markup = toMarkup(el("DIV", [text("2 * 3 = "), el("B", [text("6")])]));
    expect(renderToStaticMarkup(renderMarkup(markup))).toBe("<p>2 * 3 = <strong>6</strong></p>");
  });
});

describe("markupToText (stored markup as plain words)", () => {
  it("keeps the words, the lines and the lists, and drops the formatting", () => {
    expect(
      markupToText(
        "Hi **Rosa**,\n\nSee *the* [car](https://a.test/)\n- two keys\n- full history\n\n1. Come\n2. Drive",
      ),
    ).toBe("Hi Rosa,\nSee the car\n- two keys\n- full history\n1. Come\n2. Drive");
  });

  it("shows what was typed, not its escapes", () => {
    expect(markupToText("2 \\* 3, john\\_smith \\[x\\]")).toBe("2 * 3, john_smith [x]");
  });
});
