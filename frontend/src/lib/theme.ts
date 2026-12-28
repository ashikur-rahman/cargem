import { useSyncExternalStore } from "react";

/**
 * The colour scheme and light or dark mode (ADR-147), kept in this browser. The colours themselves are
 * in tokens.css, chosen by two attributes on <html>. index.html sets the same attributes before the
 * first paint, so its keys and lists must match these.
 */
export const PALETTES = [
  { id: "lime", label: "Lime" },
  { id: "lilac", label: "Lilac" },
  { id: "peach", label: "Peach" },
  { id: "ocean", label: "Teal" },
] as const;

export type Palette = (typeof PALETTES)[number]["id"];
export type Mode = "light" | "dark";
export type Theme = { palette: Palette; mode: Mode };

export const PALETTE_KEY = "cargem.palette";
export const MODE_KEY = "cargem.theme";

const listeners = new Set<() => void>();

/** The stored choice; anything missing or unknown falls back to light teal. */
export function readTheme(): Theme {
  try {
    const palette = window.localStorage.getItem(PALETTE_KEY);
    return {
      palette: PALETTES.find((p) => p.id === palette)?.id ?? "ocean",
      mode: window.localStorage.getItem(MODE_KEY) === "dark" ? "dark" : "light",
    };
  } catch {
    return { palette: "ocean", mode: "light" };
  }
}

let current: Theme | null = null;

function snapshot(): Theme {
  return (current ??= readTheme());
}

function apply(theme: Theme) {
  current = theme;
  const root = document.documentElement;
  root.setAttribute("data-palette", theme.palette);
  root.setAttribute("data-theme", theme.mode);
  // The bar around the page on a phone takes the canvas colour.
  const canvas = getComputedStyle(root).getPropertyValue("--color-canvas").trim();
  if (canvas) document.querySelector('meta[name="theme-color"]')?.setAttribute("content", canvas);
  listeners.forEach((l) => l());
}

/** Applies the stored choice, and follows a change made in another tab. */
export function startTheme() {
  apply(readTheme());
  window.addEventListener("storage", (e) => {
    // A null key means the whole storage was cleared.
    if (e.key === null || e.key === PALETTE_KEY || e.key === MODE_KEY) apply(readTheme());
  });
}

export function setTheme(change: Partial<Theme>) {
  const next = { ...snapshot(), ...change };
  try {
    window.localStorage.setItem(PALETTE_KEY, next.palette);
    window.localStorage.setItem(MODE_KEY, next.mode);
  } catch {
    // Storage unavailable (private mode, quota): the choice lasts until the page is reloaded.
  }
  apply(next);
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export function useTheme(): Theme {
  return useSyncExternalStore(subscribe, snapshot, snapshot);
}
