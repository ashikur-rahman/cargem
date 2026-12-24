import { useEffect, useRef, useState } from "react";

/**
 * Draws a long list a step at a time (client 24 Dec, "lazy loading"): the first `step` rows, then
 * another step whenever the element given `endRef` scrolls near the viewport, or on `showMore` from
 * a button. The data is already loaded, so filters, counts and sorting still cover every row; only
 * drawing is deferred. Pass a `resetKey` that changes with the sort or filters to start again.
 */
export function useStepLimit<T extends HTMLElement>(
  total: number,
  step: number,
  resetKey = "",
) {
  const [state, setState] = useState({ key: resetKey, limit: step });
  const limit = state.key === resetKey ? state.limit : step;
  const endRef = useRef<T>(null);
  const more = total > limit;
  const showMore = () => setState({ key: resetKey, limit: limit + step });
  useEffect(() => {
    const el = endRef.current;
    if (!more || !el || typeof IntersectionObserver === "undefined") return;
    const seen = new IntersectionObserver(
      (entries) => {
        if (entries.some((e) => e.isIntersecting))
          setState({ key: resetKey, limit: limit + step });
      },
      { rootMargin: "400px" },
    );
    seen.observe(el);
    return () => seen.disconnect();
  }, [more, limit, step, resetKey]);
  return { limit, more, endRef, showMore, left: Math.max(0, total - limit) };
}
