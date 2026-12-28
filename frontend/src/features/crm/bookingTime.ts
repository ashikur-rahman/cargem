/** The times a booking can have, shared by Schedule (ADR-137) and the stage pop-ups (ADR-145). */

const pad = (n: number) => String(n).padStart(2, "0");

/** Quarter-hour slots through the working day. */
export const SLOTS: string[] = (() => {
  const out: string[] = [];
  for (let h = 7; h <= 21; h++) {
    for (const m of [0, 15, 30, 45]) {
      if (h === 21 && m > 0) break;
      out.push(`${pad(h)}:${pad(m)}`);
    }
  }
  return out;
})();

export function addMinutes(time: string, minutes: number): string {
  const [h = 0, m = 0] = time.split(":").map(Number);
  const total = Math.min(h * 60 + m + minutes, 23 * 60 + 45);
  return `${pad(Math.floor(total / 60))}:${pad(total % 60)}`;
}

export function today(): string {
  const d = new Date();
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

/** A date and a time on the staff member's clock (London) as an instant. */
export function toIso(date: string, time: string): string {
  return new Date(`${date}T${time}`).toISOString();
}
