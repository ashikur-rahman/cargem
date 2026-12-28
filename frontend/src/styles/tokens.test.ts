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
 * Ocean Teal is the primary palette (client decision 2026-12-08, SKILL.md authoritative).
 * Three of the skill's own light-mode foregrounds measured below WCAG AA and are corrected in tokens.css —
 * this test is what proves the correction holds.
 *
 * Test files are excluded from the production `tsc -b` build (tsconfig.json `exclude`) because they read the
 * filesystem; Vitest transpiles and runs them directly.
 */

const here = dirname(fileURLToPath(import.meta.url));
const css = readFileSync(join(here, "tokens.css"), "utf8");

/** Extract the declarations of one `html[data-palette="ocean"][data-theme="…"]` block. */
function palette(theme: "light" | "dark"): Record<string, string> {
  const marker = `html[data-palette="ocean"][data-theme="${theme}"]`;
  const start = css.indexOf(marker);
  if (start === -1) throw new Error(`palette block not found: ${theme}`);

  const open = css.indexOf("{", start);
  const close = css.indexOf("}", open);
  const body = css.slice(open + 1, close);

  const vars: Record<string, string> = {};
  for (const m of body.matchAll(/--([a-z0-9-]+)\s*:\s*([^;]+);/g)) {
    const name = m[1];
    const value = m[2];
    if (name && value) vars[name] = value.trim();
  }
  return vars;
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

describe.each(["light", "dark"] as const)("Ocean Teal palette (%s)", (theme) => {
  const vars = palette(theme);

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
    ] as const) {
      expect(contrast(resolve(vars, fg), resolve(vars, bg)), `${fg} on ${bg}`).toBeGreaterThanOrEqual(4.5);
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
  it("every token defined in light is also defined in dark", () => {
    /*
     * One-directional on purpose. A token present in light but missing in dark would silently keep its
     * light value when the theme switches — the classic "white card on a dark page". The reverse is
     * legitimate: dark defines its own shadows, because elevation reads differently on a dark canvas.
     */
    const light = Object.keys(palette("light"));
    const dark = new Set(Object.keys(palette("dark")));
    const missing = light.filter((token) => !dark.has(token));
    expect(missing, `missing from the dark palette: ${missing.join(", ")}`).toEqual([]);
  });
});
