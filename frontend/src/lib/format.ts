/**
 * Display formatting. Every date and number the user sees goes through here.
 *
 * AGENTS.md §7: formatting lives in `src/lib/format.ts`, not in page components. This was moved out of
 * `UsersPage` because a module that exports both a component and a helper breaks React Fast Refresh,
 * and because a second page had started importing the formatter from a route file.
 *
 * Dates are `en-GB` in `Europe/London` with an absolute date and time, per AGENTS.md §6.3 and §7:
 * store UTC, render London, never a raw ISO string in the UI.
 */

/** `08 Dec 2026, 10:42` — absolute, never relative, never raw ISO. */
export function formatDate(iso: string): string {
  return new Intl.DateTimeFormat("en-GB", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    timeZone: "Europe/London",
  }).format(new Date(iso));
}
