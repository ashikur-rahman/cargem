import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";

/*
 * Guards the design decision, not the implementation.
 *
 * The palette is a pastel accent on a light surface, which is exactly the combination that quietly fails
 * contrast. A screenshot does not catch it and a code review reads the hex, not the ratio. So the ratios are
 * asserted here, against the real token file.
 *
 * Ocean Teal is the default palette (client decision 2026-12-08, SKILL.md authoritative); lime, lilac and
 * peach are a person's own choice (ADR-147).
 * Three of the skill's own light-mode foregrounds measured below WCAG AA and are corrected in tokens.css —
 * this test is what proves the correction holds.
 *
 * Test files are excluded from the production `tsc -b` build (tsconfig.json `exclude`) because they read the
 * filesystem; Vitest transpiles and runs them directly.
 */

const here = dirname(fileURLToPath(import.meta.url));
const css = readFileSync(join(here, "tokens.css"), "utf8");

const PALETTES = ["ocean", "lime", "lilac", "peach"] as const;
type PaletteId = (typeof PALETTES)[number];

/** The declarations of the block with exactly this selector. */
function block(selector: string): Record<string, string> {
  const start = css.search(new RegExp(`^ *${selector.replace(/[[\]]/g, "\\$&")} \\{`, "m"));
  if (start === -1) throw new Error(`block not found: ${selector}`);
  const open = css.indexOf("{", start);
  const vars: Record<string, string> = {};
  for (const m of css.slice(open + 1, css.indexOf("}", open)).matchAll(/--([a-z0-9-]+)\s*:\s*([^;]+);/g)) {
    if (m[1] && m[2]) vars[m[1]] = m[2].trim();
  }
  return vars;
}

/** What a page gets for this choice, in cascade order: dark is laid over light. */
function palette(id: PaletteId, theme: "light" | "dark"): Record<string, string> {
  const light = { ...block("html"), ...block(`html[data-palette="${id}"]`) };
  if (theme === "light") return light;
  return {
    ...light,
    ...block('html[data-theme="dark"]'),
    ...block(`html[data-palette="${id}"][data-theme="dark"]`),
  };
}

/** Relative luminance per WCAG 2.1. */
function luminance(hex: string): number {
  const h = hex.replace("#", "");
  const full = h.length === 3 ? h.split("").map((c) => c + c).join("") : h;
  const channels = [0, 2, 4].map((i) => parseInt(full.slice(i, i + 2), 16) / 255);
  const lin = (c: number) => (c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4);
  const [r, g, b] = channels.map(lin) as [number, number, number];
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function contrast(a: string, b: string): number {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x) as [number, number];
  return (hi + 0.05) / (lo + 0.05);
}

/** Straight-line distance between two colours, in 0-255 RGB. */
function distance(a: string, b: string): number {
  const rgb = (hex: string) => [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16));
  const other = rgb(b);
  return Math.hypot(...rgb(a).map((v, i) => v - (other[i] ?? 0)));
}

/** Resolve a token that may be a hex literal or a `var(--other)` reference. */
function resolve(vars: Record<string, string>, name: string): string {
  const value = vars[name];
  if (!value) throw new Error(`token --${name} missing`);
  const ref = value.match(/var\(--([a-z0-9-]+)\)/);
  const resolved = ref?.[1] ? vars[ref[1]] : value;
  if (!resolved) throw new Error(`token --${name} does not resolve`);
  if (!/^#[0-9a-f]{3,8}$/i.test(resolved)) {
    throw new Error(`token --${name} is not a plain hex value: ${resolved}`);
  }
  return resolved;
}

const CHOICES = PALETTES.flatMap((id) => (["light", "dark"] as const).map((theme) => ({ id, theme })));

describe.each(CHOICES)("palette $id, $theme", ({ id, theme }) => {
  const vars = palette(id, theme);

  it("defines the core surface and text tokens", () => {
    for (const token of ["color-canvas", "color-surface", "color-text", "color-accent", "color-on-accent"]) {
      expect(vars[token], `--${token}`).toBeDefined();
    }
  });

  it("body text on the page surface meets WCAG AA (4.5:1)", () => {
    const ratio = contrast(resolve(vars, "color-text"), resolve(vars, "color-surface"));
    expect(ratio).toBeGreaterThanOrEqual(4.5);
  });

  it("secondary text meets AA on BOTH the surface and the tinted canvas", () => {
    // Muted text sits on either, so the darker of the two decides. The skill's #8A928E failed both.
    const onSurface = contrast(resolve(vars, "color-text-muted"), resolve(vars, "color-surface"));
    const onCanvas = contrast(resolve(vars, "color-text-muted"), resolve(vars, "color-canvas"));
    expect(onSurface).toBeGreaterThanOrEqual(4.5);
    expect(onCanvas).toBeGreaterThanOrEqual(4.5);
  });

  it("secondary text meets AA on the board's stage bars", () => {
    const ratio = contrast(resolve(vars, "color-text-muted"), resolve(vars, "color-segment"));
    expect(ratio).toBeGreaterThanOrEqual(4.5);
  });

  it("text sitting on the accent fill meets AA — the pastel trap", () => {
    // This is the pair that would ship broken if the accent were used as a background with white text.
    const ratio = contrast(resolve(vars, "color-on-accent"), resolve(vars, "color-accent"));
    expect(ratio).toBeGreaterThanOrEqual(4.5);
  });

  it("accent-coloured text on the surface meets AA", () => {
    const ratio = contrast(resolve(vars, "color-accent-text"), resolve(vars, "color-surface"));
    expect(ratio).toBeGreaterThanOrEqual(4.5);
  });

  it("a chosen menu item and a danger button meet AA", () => {
    for (const [fg, bg] of [
      ["color-accent-text", "color-accent-soft"],
      ["color-on-danger", "color-danger"],
      ["on-dot", "dot"],
    ] as const) {
      expect(contrast(resolve(vars, fg), resolve(vars, bg)), `${fg} on ${bg}`).toBeGreaterThanOrEqual(4.5);
    }
  });

  it("secondary text meets AA on muted surfaces and a chosen row", () => {
    for (const bg of ["color-surface-muted", "color-accent-soft"]) {
      expect(contrast(resolve(vars, "color-text-muted"), resolve(vars, bg)), bg).toBeGreaterThanOrEqual(4.5);
    }
  });

  it("the accent is not mistaken for the overdue or due-soon colour", () => {
    for (const status of ["color-danger", "color-warning"]) {
      expect(distance(resolve(vars, "color-accent"), resolve(vars, status)), status).toBeGreaterThan(40);
    }
  });

  it("semantic text meets AA on its soft background", () => {
    for (const [fg, bg] of [
      ["color-danger", "color-danger-soft"],
      ["color-warning", "color-warning-soft"],
      ["color-success", "color-success-soft"],
      ["color-info", "color-info-soft"],
    ] as const) {
      expect(contrast(resolve(vars, fg), resolve(vars, bg)), `${fg} on ${bg}`).toBeGreaterThanOrEqual(4.5);
    }
  });
});

describe("theme contract", () => {
  it("every palette sets the same colours, in light and in dark", () => {
    /*
     * A colour missing from one dark palette would silently keep its light value: the classic "white
     * card on a dark page".
     */
    const names = (id: PaletteId, dark: string) => Object.keys(block(`html[data-palette="${id}"]${dark}`)).sort();
    for (const id of PALETTES) {
      expect(names(id, ""), id).toEqual(names("ocean", ""));
      expect(names(id, '[data-theme="dark"]'), `${id} dark`).toEqual(names("ocean", '[data-theme="dark"]'));
    }
  });

  it("every colour defined in light is also defined in dark", () => {
    const light = Object.keys(palette("ocean", "light"));
    const dark = { ...block('html[data-theme="dark"]'), ...block('html[data-palette="ocean"][data-theme="dark"]') };
    expect(light.filter((token) => !(token in dark))).toEqual([]);
  });

  it("hot, warm and cold are readable, and the same in every theme", () => {
    const root = block(":root");
    for (const level of ["hot", "warm", "cold"]) {
      expect(contrast(resolve(root, `color-on-${level}`), resolve(root, `color-${level}`)), level).toBeGreaterThanOrEqual(4.5);
      for (const { id, theme } of CHOICES) expect(palette(id, theme)).not.toHaveProperty(`color-${level}`);
    }
  });

  it("a registration plate is readable, and the same in every theme", () => {
    const root = block(":root");
    expect(contrast(resolve(root, "plate-fg"), resolve(root, "plate-bg"))).toBeGreaterThanOrEqual(7);
    for (const { id, theme } of CHOICES) {
      expect(Object.keys(palette(id, theme)).filter((t) => t.startsWith("plate-"))).toEqual([]);
    }
  });
});
