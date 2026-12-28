import { type KeyboardEvent, useEffect, useId, useRef, useState } from "react";
import Icon from "@/components/ui/Icon";
import { addDays, addMonths, monthWeeks, weekday } from "@/lib/calendar";

const WEEKDAYS = [
  "Monday",
  "Tuesday",
  "Wednesday",
  "Thursday",
  "Friday",
  "Saturday",
  "Sunday",
];

function written(day: string, options: Intl.DateTimeFormatOptions): string {
  return new Intl.DateTimeFormat("en-GB", { ...options, timeZone: "UTC" }).format(
    new Date(`${day}T12:00:00Z`),
  );
}

/**
 * One month to choose a day from, Monday first (ADR-145). A day is `yyyy-mm-dd`, and "" is none
 * chosen. The arrow keys move by a day or a week, Home and End to the ends of the week, Page Up and
 * Page Down by a month; Enter or Space chooses. Earlier days are muted but can still be chosen, as
 * in Schedule: a visit may be written down after it happened.
 */
export default function Calendar({
  label,
  value,
  today,
  onChange,
}: {
  label: string;
  value: string;
  today: string;
  onChange: (day: string) => void;
}) {
  // The day the keyboard is on; its month is the one drawn.
  const [at, setAt] = useState(value || today);
  const grid = useRef<HTMLTableElement>(null);
  const follow = useRef(false);
  const monthId = useId();

  useEffect(() => {
    if (!follow.current) return;
    follow.current = false;
    grid.current
      ?.querySelector<HTMLButtonElement>(`[data-day="${at}"]`)
      ?.focus();
  }, [at]);

  function onKeyDown(e: KeyboardEvent) {
    const to: Record<string, string> = {
      ArrowLeft: addDays(at, -1),
      ArrowRight: addDays(at, 1),
      ArrowUp: addDays(at, -7),
      ArrowDown: addDays(at, 7),
      Home: addDays(at, -weekday(at)),
      End: addDays(at, 6 - weekday(at)),
      PageUp: addMonths(at, -1),
      PageDown: addMonths(at, 1),
    };
    const next = to[e.key];
    if (!next) return;
    e.preventDefault();
    follow.current = true;
    setAt(next);
  }

  return (
    <div className="cal" role="group" aria-label={label}>
      <div className="cal-head">
        <button
          type="button"
          className="cal-turn"
          aria-label="Previous month"
          onClick={() => setAt(addMonths(at, -1))}
        >
          <Icon name="chevron-left" size={18} />
        </button>
        <span id={monthId} className="cal-month" aria-live="polite">
          {written(at, { month: "long", year: "numeric" })}
        </span>
        <button
          type="button"
          className="cal-turn"
          aria-label="Next month"
          onClick={() => setAt(addMonths(at, 1))}
        >
          <Icon name="chevron-right" size={18} />
        </button>
      </div>
      <table ref={grid} role="grid" className="cal-grid" aria-labelledby={monthId}>
        <thead>
          <tr>
            {WEEKDAYS.map((d) => (
              <th key={d} scope="col" abbr={d}>
                {d.slice(0, 2)}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {monthWeeks(at).map((week, w) => (
            <tr key={w}>
              {week.map((day, i) =>
                day ? (
                  <td key={day} role="gridcell" aria-selected={day === value}>
                    <button
                      type="button"
                      data-day={day}
                      className={`cal-day${day === value ? " is-selected" : ""}${day < today ? " is-past" : ""}`}
                      tabIndex={day === at ? 0 : -1}
                      aria-current={day === today ? "date" : undefined}
                      aria-label={written(day, {
                        weekday: "long",
                        day: "numeric",
                        month: "long",
                        year: "numeric",
                      })}
                      onKeyDown={onKeyDown}
                      onClick={() => {
                        setAt(day);
                        onChange(day);
                      }}
                    >
                      {Number(day.slice(8))}
                    </button>
                  </td>
                ) : (
                  <td key={i} />
                ),
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
