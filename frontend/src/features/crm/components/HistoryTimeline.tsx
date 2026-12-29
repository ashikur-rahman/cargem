import Icon, { type IconName } from "@/components/ui/Icon";
import { formatDayHeading, formatTime, londonDay } from "@/lib/format";

/**
 * One event in a lead's history. {@code kind} picks the icon and colour; a stage move carries the
 * stage it came from and went to, and a corrected deposit what it said and says, drawn as chips.
 */
export type HistoryEvent = {
  at: string;
  kind:
    "start" | "move" | "won" | "reopen" | "assign" | "customer" | "deposit";
  what: string;
  from?: string | undefined;
  to?: string | undefined;
  note?: string | null | undefined;
  /** Who did it: "by Name (Role) · at Site", or the system (ADR-151). Every event says it. */
  by: string;
};

const LOOK: Record<
  HistoryEvent["kind"],
  { icon: IconName; tone: string; label: string }
> = {
  start: { icon: "sprout", tone: "success", label: "Lead created" },
  move: { icon: "arrow-right", tone: "accent", label: "Stage changed" },
  won: { icon: "trophy", tone: "success", label: "Won" },
  reopen: { icon: "history", tone: "warning", label: "Reopened" },
  assign: { icon: "user-check", tone: "info", label: "Reassigned" },
  customer: { icon: "pencil", tone: "muted", label: "Customer details" },
  deposit: {
    icon: "badge-pound-sterling",
    tone: "warning",
    label: "Deposit corrected",
  },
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
    <div className="htl">
      {days.map((d) => (
        <section
          key={d.day}
          className="htl-day"
          aria-label={dayLabel(d.day, thisYear)}
        >
          <h3 className="htl-day-heading">{dayLabel(d.day, thisYear)}</h3>
          <ol className="htl-list">
            {d.events.map((e, i) => {
              const look = LOOK[e.kind];
              return (
                <li
                  key={`${e.at}-${i}`}
                  className={`htl-item tone-${look.tone}`}
                >
                  <span className="htl-dot" aria-hidden="true">
                    <Icon name={look.icon} size={14} />
                  </span>
                  <div className="htl-body">
                    <p className="htl-meta">
                      <span className="htl-kind">{look.label}</span>
                      <time dateTime={e.at}>{formatTime(e.at)}</time>
                    </p>
                    {e.from || e.to ? (
                      <p className="htl-move">
                        {e.from && (
                          <span className="htl-stage">{e.from}</span>
                        )}
                        {e.from && (
                          <span className="htl-arrow">
                            <span className="visually-hidden">to</span>
                            <Icon name="arrow-right" size={13} />
                          </span>
                        )}
                        <span className="htl-stage is-to">{e.to}</span>
                      </p>
                    ) : (
                      <p className="htl-what">{e.what}</p>
                    )}
                    {e.note && <p className="htl-note">{e.note}</p>}
                    <p className="htl-note">{e.by}</p>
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
