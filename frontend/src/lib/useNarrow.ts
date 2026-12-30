import { useMedia } from "@/lib/useMedia";

/** Phone width; the media queries in phone.css use the same limit. */
const NARROW_QUERY = "(max-width: 767px)";

/**
 * True on a phone-width screen (ADR-141). Use it only where a phone shows different controls, such
 * as the tab bar; anything that is only laid out differently belongs in phone.css.
 */
export function useNarrow(): boolean {
  return useMedia(NARROW_QUERY);
}
