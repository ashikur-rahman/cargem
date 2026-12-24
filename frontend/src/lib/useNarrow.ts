import { useSyncExternalStore } from "react";

/** Phone width; the media queries in phone.css use the same limit. */
const NARROW_QUERY = "(max-width: 767px)";

function subscribe(onChange: () => void) {
  if (typeof window.matchMedia !== "function") return () => {};
  const mql = window.matchMedia(NARROW_QUERY);
  mql.addEventListener("change", onChange);
  return () => mql.removeEventListener("change", onChange);
}

function isNarrow(): boolean {
  return typeof window.matchMedia === "function" && window.matchMedia(NARROW_QUERY).matches;
}

/**
 * True on a phone-width screen (ADR-141). Use it only where a phone shows different controls, such
 * as the tab bar; anything that is only laid out differently belongs in phone.css.
 */
export function useNarrow(): boolean {
  return useSyncExternalStore(subscribe, isNarrow, () => false);
}
