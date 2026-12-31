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

// Made once: building a formatter costs far more than using it, and the lead board formats a date for
// every card several times over.
const DATE_TIME = new Intl.DateTimeFormat("en-GB", {
  day: "2-digit",
  month: "short",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  timeZone: "Europe/London",
});
const DATE_ONLY = new Intl.DateTimeFormat("en-GB", {
  day: "2-digit",
  month: "short",
  year: "numeric",
  timeZone: "Europe/London",
});
const SHORT = new Intl.DateTimeFormat("en-GB", {
  day: "2-digit",
  month: "short",
  hour: "2-digit",
  minute: "2-digit",
  timeZone: "Europe/London",
});
const TIME = new Intl.DateTimeFormat("en-GB", {
  hour: "2-digit",
  minute: "2-digit",
  timeZone: "Europe/London",
});
const DAY = new Intl.DateTimeFormat("en-GB", {
  weekday: "long",
  day: "numeric",
  month: "long",
  timeZone: "UTC",
});
const LONDON_DAY = new Intl.DateTimeFormat("en-CA", {
  timeZone: "Europe/London",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
});

/** `08 Dec 2026, 10:42` — absolute, never relative, never raw ISO. */
export function formatDate(iso: string): string {
  return DATE_TIME.format(new Date(iso));
}

/** `08 Dec 2026` — the London date alone, where the time would only be noise. */
export function formatDateOnly(iso: string): string {
  return DATE_ONLY.format(new Date(iso));
}

/** `18 Dec, 10:00` — a short absolute time for cards; the year is left out. */
export function formatShort(iso: string): string {
  return SHORT.format(new Date(iso));
}

/** `10:00` — the London time of day. */
export function formatTime(iso: string): string {
  return TIME.format(new Date(iso));
}

/** A yyyy-mm-dd day in full, `Wednesday 18 December`. */
export function formatDay(day: string): string {
  return DAY.format(new Date(`${day}T12:00:00Z`));
}

/** A yyyy-mm-dd London day as `Today`, `Tomorrow`, `Yesterday` or `Wednesday 18 December`. */
export function formatDayHeading(day: string, now: Date = new Date()): string {
  const today = londonDay(now);
  const shift = (n: number) =>
    londonDay(new Date(now.getTime() + n * 86_400_000));
  if (day === today) return "Today";
  if (day === shift(1)) return "Tomorrow";
  if (day === shift(-1)) return "Yesterday";
  return formatDay(day);
}

/** The London calendar day of an instant, as yyyy-mm-dd (for date filters). */
export function londonDay(iso: string | Date): string {
  return LONDON_DAY.format(typeof iso === "string" ? new Date(iso) : iso);
}

/** A received-date choice as a first and last London day, both inclusive; null is no limit. */
/**
 * A follow-up as days from today on the London calendar (client 24 Dec): "today", "tomorrow",
 * "in 3 days", "yesterday", "5 days" (overdue). The exact date stays with the caller for hover.
 */
export function relativeDays(iso: string, now: Date = new Date()): string {
  const days = Math.round(
    (Date.parse(londonDay(iso)) - Date.parse(londonDay(now))) / 86_400_000,
  );
  if (days === 0) return "today";
  if (days === 1) return "tomorrow";
  if (days > 1) return `in ${days} days`;
  if (days === -1) return "1 day";
  return `${-days} days`;
}

export function receivedRange(
  choice: string,
  from: string,
  to: string,
  now: Date = new Date(),
): [string | null, string | null] {
  const today = londonDay(now);
  const daysAgo = (n: number) =>
    londonDay(new Date(now.getTime() - n * 86_400_000));
  switch (choice) {
    case "today":
      return [today, today];
    case "yesterday":
      return [daysAgo(1), daysAgo(1)];
    case "7d":
      return [daysAgo(6), today];
    case "month":
      return [`${today.slice(0, 8)}01`, today];
    case "day":
      return [from || null, from || null];
    case "range":
      return [from || null, to || null];
    default:
      return [null, null];
  }
}

/**
 * `£99`, `£1,250`, `£99.50`: a money string from the API ("99.00", two places, AGENTS §6.3) in
 * pounds; whole pounds drop the pence. Formatted from the digits, never through a float.
 */
export function formatMoney(amount: string): string {
  const negative = amount.startsWith("-");
  const [whole = "0", pence = ""] = amount.replace(/^[-+]/, "").split(".");
  const pounds = (whole.replace(/^0+(?=\d)/, "") || "0").replace(
    /\B(?=(\d{3})+(?!\d))/g,
    ",",
  );
  const p = pence.padEnd(2, "0").slice(0, 2);
  return `${negative ? "-" : ""}£${pounds}${p === "00" ? "" : `.${p}`}`;
}
