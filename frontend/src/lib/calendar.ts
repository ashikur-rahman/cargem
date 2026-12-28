/**
 * Calendar days as `yyyy-mm-dd`, the form a date field uses. They are worked out in UTC, so a clock
 * change can never move or skip a day.
 */

function iso(year: number, month: number, day: number): string {
  return new Date(Date.UTC(year, month, day)).toISOString().slice(0, 10);
}

function parts(day: string): [number, number, number] {
  const [y = 1970, m = 1, d = 1] = day.split("-").map(Number);
  return [y, m - 1, d];
}

export function addDays(day: string, n: number): string {
  const [y, m, d] = parts(day);
  return iso(y, m, d + n);
}

/** The same day `n` months on, or that month's last day when it has no such day. */
export function addMonths(day: string, n: number): string {
  const [y, m, d] = parts(day);
  const last = new Date(Date.UTC(y, m + n + 1, 0)).getUTCDate();
  return iso(y, m + n, Math.min(d, last));
}

/** Monday is 0 and Sunday is 6. */
export function weekday(day: string): number {
  return (new Date(`${day}T00:00:00Z`).getUTCDay() + 6) % 7;
}

/** The weeks of a day's month, Monday first; null where the week runs into another month. */
export function monthWeeks(day: string): (string | null)[][] {
  const [y, m] = parts(day);
  const first = iso(y, m, 1);
  const days = new Date(Date.UTC(y, m + 1, 0)).getUTCDate();
  const cells: (string | null)[] = [
    ...Array<null>(weekday(first)).fill(null),
    ...Array.from({ length: days }, (_, i) => iso(y, m, i + 1)),
  ];
  while (cells.length % 7) cells.push(null);
  return Array.from({ length: cells.length / 7 }, (_, w) =>
    cells.slice(w * 7, w * 7 + 7),
  );
}
