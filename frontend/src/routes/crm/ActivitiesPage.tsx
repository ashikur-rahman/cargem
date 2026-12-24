import { useQuery } from "@tanstack/react-query";
import { useMemo } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { EmptyState, ErrorState } from "@/components/feedback/States";
import Icon, { type IconName } from "@/components/ui/Icon";
import { type ActivityItem, activitiesApi, bookingLink } from "@/features/crm/activities";
import { ApiError } from "@/lib/api-client";
import { formatDayHeading, formatTime, londonDay } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";
import CopyButton from "@/components/ui/CopyButton";

const DAY = 86_400_000;

/** Due-date windows; each is [days before today, days after today]. */
const RANGES = {
  week: { label: "This week and next", back: 7, ahead: 7 },
  past7: { label: "Last 7 days", back: 7, ahead: 0 },
  next7: { label: "Next 7 days", back: 0, ahead: 7 },
  past30: { label: "Last 30 days", back: 30, ahead: 0 },
} as const;
type RangeKey = keyof typeof RANGES;

const TYPE_ICON: Record<string, IconName> = {
  CALL: "phone",
  MEETING: "users",
  EMAIL: "mail",
  TASK: "calendar-check",
  TEST_DRIVE: "car",
  HANDOVER: "key-round",
};

/**
 * Activities (EP-ACT-001, client 17 Dec, after the "Activities" reference): calls, meetings, emails
 * and tasks on a timeline grouped by day, with range, status, type and person filters in the URL.
 * A salesperson sees their own; anyone who may assign sees the team (the API decides). Actions stay
 * on My day and the lead page; this page reads.
 */
export default function ActivitiesPage() {
  const canAssign = useCan(P.crmAssignLead);
  const [params, setParams] = useSearchParams();
  const rangeParam = params.get("range") ?? "week";
  const range: RangeKey =
    rangeParam in RANGES ? (rangeParam as RangeKey) : "week";
  const status = params.get("status") ?? "";
  const type = params.get("type") ?? "";
  const person = Number(params.get("person") ?? "") || undefined;

  function set(key: string, value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    setParams(next, { replace: true });
  }

  const [from, to] = useMemo(() => {
    const start = new Date();
    start.setHours(0, 0, 0, 0);
    const r = RANGES[range];
    return [
      new Date(start.getTime() - r.back * DAY).toISOString(),
      new Date(start.getTime() + (r.ahead + 1) * DAY).toISOString(),
    ];
  }, [range]);

  const options = useQuery({
    queryKey: ["crm", "activity-options"],
    queryFn: activitiesApi.options,
  });
  const list = useQuery({
    queryKey: ["crm", "activities", from, to, status, person],
    queryFn: () => activitiesApi.between(from, to, status, person),
  });

  const days = useMemo(() => {
    const rows = (list.data ?? []).filter((a) => !type || a.typeCode === type);
    const byDay = new Map<string, ActivityItem[]>();
    for (const a of rows) {
      const d = londonDay(a.dueAt);
      byDay.set(d, [...(byDay.get(d) ?? []), a]);
    }
    // Newest day first, like a feed; within a day, by time.
    return [...byDay.entries()].sort(([a], [b]) => b.localeCompare(a));
  }, [list.data, type]);

  const total = days.reduce((n, [, items]) => n + items.length, 0);

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Activities</h1>
          <p className="page-subtitle">
            {list.data
              ? `${total} ${total === 1 ? "activity" : "activities"}, ${RANGES[range].label.toLowerCase()}`
              : "Calls, meetings, emails and tasks by day"}
          </p>
        </div>
        <div className="page-actions">
          <Link className="button-secondary" to="/crm/my-day">
            Open My day
          </Link>
        </div>
      </header>

      <div className="toolbar activity-toolbar">
        <div className="toolbar-field">
          <label htmlFor="act-range">When</label>
          <select
            id="act-range"
            value={range}
            onChange={(e) =>
              set("range", e.target.value === "week" ? "" : e.target.value)
            }
          >
            {Object.entries(RANGES).map(([k, r]) => (
              <option key={k} value={k}>
                {r.label}
              </option>
            ))}
          </select>
        </div>
        <div className="toolbar-field">
          <label htmlFor="act-status">Status</label>
          <select
            id="act-status"
            value={status}
            onChange={(e) => set("status", e.target.value)}
          >
            <option value="">Any</option>
            <option value="OPEN">Open</option>
            <option value="COMPLETED">Done</option>
            <option value="CANCELLED">Cancelled</option>
          </select>
        </div>
        <div className="toolbar-field">
          <label htmlFor="act-type">Type</label>
          <select
            id="act-type"
            value={type}
            onChange={(e) => set("type", e.target.value)}
          >
            <option value="">Any</option>
            {options.data?.types.map((t) => (
              <option key={t.code} value={t.code}>
                {t.label}
              </option>
            ))}
          </select>
        </div>
        {canAssign && options.data && options.data.responsible.length > 1 && (
          <div className="toolbar-field">
            <label htmlFor="act-person">Person</label>
            <select
              id="act-person"
              value={person ?? ""}
              onChange={(e) => set("person", e.target.value)}
            >
              <option value="">Everyone</option>
              {options.data.responsible.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.name}
                </option>
              ))}
            </select>
          </div>
        )}
      </div>

      {list.isLoading && (
        <div
          className="card skeleton-block activity-skeleton"
          aria-busy="true"
        />
      )}
      {list.isError && (
        <ErrorState
          message="Could not load the activities."
          requestId={
            list.error instanceof ApiError
              ? list.error.problem.requestId
              : undefined
          }
          onRetry={() => void list.refetch()}
        />
      )}
      {list.data && total === 0 && (
        <EmptyState
          title="No activities"
          description="Nothing matches these filters. Follow-ups are booked from a lead or from My day."
        />
      )}
      {days.map(([day, items]) => (
        <section
          key={day}
          className="card activity-day"
          aria-labelledby={`day-${day}`}
        >
          <h2 id={`day-${day}`} className="activity-day-title">
            {formatDayHeading(day)}
            <span className="activity-day-count">{items.length}</span>
          </h2>
          <ol className="activity-timeline">
            {items.map((a) => (
              <ActivityRow key={a.id} a={a} />
            ))}
          </ol>
        </section>
      ))}
    </main>
  );
}

function ActivityRow({ a }: { a: ActivityItem }) {
  const state =
    a.status === "COMPLETED"
      ? { label: "Done", cls: "badge badge-success" }
      : a.status === "CANCELLED"
        ? { label: "Cancelled", cls: "badge" }
        : a.overdue
          ? { label: "Overdue", cls: "badge badge-danger" }
          : { label: "Open", cls: "badge badge-info" };
  return (
    <li className={`activity-item activity-${a.status.toLowerCase()}`}>
      <span className="activity-icon" aria-hidden="true">
        <Icon name={TYPE_ICON[a.typeCode] ?? "calendar-check"} size={16} />
      </span>
      <div className="activity-body">
        <p className="activity-line">
          <time dateTime={a.dueAt} className="activity-time">
            {formatTime(a.dueAt)}
          </time>
          <span className="activity-type">{a.typeLabel}</span>
          <span className="activity-subject">{a.subject}</span>
          <span className={state.cls}>{state.label}</span>
        </p>
        <p className="activity-meta">
          <Link to={bookingLink(a) ?? "/crm/my-day"}>{a.leadName}</Link>
          {a.vehicleRegistration && (
            <span className="reg-plate-wrap">
              <span className="reg-plate inbox-plate">
                {a.vehicleRegistration}
              </span>
              <CopyButton text={a.vehicleRegistration} />
            </span>
          )}
          <span>{a.responsibleName}</span>
        </p>
        {a.status === "COMPLETED" && a.outcome && (
          <p className="activity-outcome">Outcome: {a.outcome}</p>
        )}
        {a.status === "CANCELLED" && a.cancelReason && (
          <p className="activity-outcome">Cancelled: {a.cancelReason}</p>
        )}
      </div>
    </li>
  );
}
