import Icon, { type IconName } from "@/components/ui/Icon";
import { formatDayHeading, formatTime, londonDay } from "@/lib/format";

/**
 * One event in a lead's history. {@code kind} picks the icon and colour; a stage move carries the
 * stage it came from and went to so both can be drawn as chips.
 */
export type HistoryEvent = {
  at: string;
  kind: "start" | "forward" | "back" | "won" | "reopen" | "assign" | "customer";
  what: string;
  from?: string | undefined;
  to?: string | undefined;
  note?: string | null | undefined;
};

const LOOK: Record<
  HistoryEvent["kind"],
  { icon: IconName; tone: string; label: string }
> = {
  start: { icon: "sprout", tone: "success", label: "Lead created" },
  forward: { icon: "arrow-right", tone: "accent", label: "Moved on" },
  back: { icon: "arrow-left", tone: "warning", label: "Moved back" },
  won: { icon: "trophy", tone: "success", label: "Won" },
  reopen: { icon: "history", tone: "warning", label: "Reopened" },
  assign: { icon: "user-check", tone: "info", label: "Reassigned" },
  customer: { icon: "pencil", tone: "muted", label: "Customer details" },
};

/**
 * A lead's history as a timeline (user 28 Dec 12:36): grouped by day, newest first, each event
 * with its time, an icon and colour for its kind, and stage moves drawn as "from → to" chips.
 */
export default function HistoryTimeline({
  events,
}: {
  events: HistoryEvent[];
}) {
  if (events.length === 0) {
    return (
      <p className="page-subtitle">Nothing has happened on this lead yet.</p>
    );
  }
  const days: { day: string; events: HistoryEvent[] }[] = [];
  for (const e of events) {
    const day = londonDay(e.at);
    const last = days[days.length - 1];
    if (last && last.day === day) last.events.push(e);
    else days.push({ day, events: [e] });
  }
  const thisYear = londonDay(new Date()).slice(0, 4);
  return (
    <div className="timeline">
      {days.map((d) => (
        <section
          key={d.day}
          className="timeline-day"
          aria-label={dayLabel(d.day, thisYear)}
        >
          <h3 className="timeline-day-heading">{dayLabel(d.day, thisYear)}</h3>
          <ol className="timeline-list">
            {d.events.map((e, i) => {
              const look = LOOK[e.kind];
              return (
                <li
                  key={`${e.at}-${i}`}
                  className={`timeline-item tone-${look.tone}`}
                >
                  <span className="timeline-dot" aria-hidden="true">
                    <Icon name={look.icon} size={14} />
                  </span>
                  <div className="timeline-body">
                    <p className="timeline-meta">
                      <span className="timeline-kind">{look.label}</span>
                      <time dateTime={e.at}>{formatTime(e.at)}</time>
                    </p>
                    {e.from || e.to ? (
                      <p className="timeline-move">
                        {e.from && (
                          <span className="timeline-stage">{e.from}</span>
                        )}
                        {e.from && (
                          <span className="timeline-arrow" aria-label="to">
                            <Icon name="arrow-right" size={13} />
                          </span>
                        )}
                        <span className="timeline-stage is-to">{e.to}</span>
                      </p>
                    ) : (
                      <p className="timeline-what">{e.what}</p>
                    )}
                    {e.note && <p className="timeline-note">{e.note}</p>}
                  </div>
                </li>
              );
            })}
          </ol>
        </section>
      ))}
    </div>
  );
}

function dayLabel(day: string, thisYear: string) {
  const text = formatDayHeading(day);
  return day.slice(0, 4) === thisYear ||
    text === "Today" ||
    text === "Yesterday"
    ? text
    : `${text} ${day.slice(0, 4)}`;
}
