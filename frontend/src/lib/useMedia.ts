import { useCallback, useSyncExternalStore } from "react";

const supported = () => typeof window.matchMedia === "function";

/**
 * Whether a CSS media query matches, followed as the window is resized or turned. Use it only where a
 * screen size shows different controls; anything that is only laid out differently belongs in CSS.
 */
export function useMedia(query: string): boolean {
  const subscribe = useCallback(
    (onChange: () => void) => {
      if (!supported()) return () => {};
      const mql = window.matchMedia(query);
      mql.addEventListener("change", onChange);
      return () => mql.removeEventListener("change", onChange);
    },
    [query],
  );
  return useSyncExternalStore(
    subscribe,
    () => supported() && window.matchMedia(query).matches,
    () => false,
  );
}
