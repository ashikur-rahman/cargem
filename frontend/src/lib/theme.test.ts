import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { afterEach, describe, expect, it, vi } from "vitest";
import { MODE_KEY, PALETTE_KEY, PALETTES, readTheme } from "./theme";

function store(values: Record<string, string>) {
  vi.stubGlobal("window", { localStorage: { getItem: (key: string) => values[key] ?? null } });
}

afterEach(() => vi.unstubAllGlobals());

describe("readTheme", () => {
  it("is light teal until something is chosen", () => {
    store({});
    expect(readTheme()).toEqual({ palette: "ocean", mode: "light" });
  });

  it("reads back a stored choice", () => {
    store({ [PALETTE_KEY]: "lilac", [MODE_KEY]: "dark" });
    expect(readTheme()).toEqual({ palette: "lilac", mode: "dark" });
  });

  it("ignores a value it does not know, which would leave the page without colours", () => {
    store({ [PALETTE_KEY]: "neon", [MODE_KEY]: "dim" });
    expect(readTheme()).toEqual({ palette: "ocean", mode: "light" });
  });

  it("still works when the browser refuses storage", () => {
    vi.stubGlobal("window", {
      localStorage: {
        getItem: () => {
          throw new Error("denied");
        },
      },
    });
    expect(readTheme()).toEqual({ palette: "ocean", mode: "light" });
  });
});

describe("the script in index.html that runs before the first paint", () => {
  it("knows the same keys and palettes", () => {
    const html = readFileSync(join(dirname(fileURLToPath(import.meta.url)), "../../index.html"), "utf8");
    for (const word of [PALETTE_KEY, MODE_KEY, ...PALETTES.map((p) => p.id)]) {
      expect(html, word).toContain(`"${word}"`);
    }
  });
});
