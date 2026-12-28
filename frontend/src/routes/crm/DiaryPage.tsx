import EditBookingDialog from "@/features/crm/components/EditBookingDialog";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import {
  EmptyState,
  ErrorState,
  TableSkeleton,
} from "@/components/feedback/States";
import Icon, { type IconName } from "@/components/ui/Icon";
import {
  type ActivityItem,
  activitiesApi,
  ownTitle,
} from "@/features/crm/activities";
import ScheduleButton from "@/features/crm/components/ScheduleButton";
import { ApiError } from "@/lib/api-client";
import { formatDayHeading, formatTime, londonDay } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";
import { useNarrow } from "@/lib/useNarrow";
import ForbiddenPage from "@/routes/errors/ForbiddenPage";
import CopyButton from "@/components/ui/CopyButton";

/** The diary's type filters; each is a filter over one list, not a screen (M-BOOKING §1). */
const TYPES: { code: string; label: string; icon: IconName }[] = [
  { code: "MEETING", label: "Meetings", icon: "users" },
  { code: "TEST_DRIVE", label: "Test Drives / Viewings", icon: "car" },
  { code: "HANDOVER", label: "Handovers", icon: "key-round" },
  { code: "CALL", label: "Follow-up calls", icon: "phone" },
  { code: "TASK", label: "Tasks", icon: "calendar-check" },
];

const ICON: Record<string, IconName> = Object.fromEntries(
  TYPES.map((t) => [t.code, t.icon]),
);

/** yyyy-mm-dd plus n days. */
function shift(day: string, n: number): string {
  const d = new Date(`${day}T12:00:00Z`);
  d.setUTCDate(d.getUTCDate() + n);
  return d.toISOString().slice(0, 10);
}

/** The Monday of the week holding the day. */
function monday(day: string): string {
  const weekday = new Date(`${day}T12:00:00Z`).getUTCDay(); // 0 Sunday
  return shift(day, weekday === 0 ? -6 : 1 - weekday);
}

function shortDay(day: string): string {
  return new Intl.DateTimeFormat("en-GB", {
    weekday: "short",
    day: "numeric",
    month: "short",
    timeZone: "UTC",
  }).format(new Date(`${day}T12:00:00Z`));
}

/**
 * The shared diary (ADR-137, EP-ACT-006): every booking of the dealership — meetings, test drives,
 * handovers, follow-up calls and tasks — by day or week, filtered by type, for reception and the
 * managers. Reception marks a customer arrived here, which alerts the person the booking is with,
 * and opens the customer's profile to fill in what is missing. View, day and type are in the URL.
 */
export default function DiaryPage() {
  const queryClient = useQueryClient();
  const [params, setParams] = useSearchParams();
  const today = londonDay(new Date());
  // A phone opens on the day, with the week as a strip of days above it (ADR-141); Week still lists
  // all seven.
  const narrow = useNarrow();
  const viewParam = params.get("view");
  const view =
    viewParam === "day" || (narrow && viewParam !== "week") ? "day" : "week";
  const day = /^\d{4}-\d{2}-\d{2}$/.test(params.get("date") ?? "")
    ? params.get("date")!
    : today;
  const type = params.get("type") ?? "";
  const showCancelled = params.get("cancelled") === "1";

  function set(next: Record<string, string>) {
    const p = new URLSearchParams(params);
    for (const [k, v] of Object.entries(next)) {
      if (v) p.set(k, v);
      else p.delete(k);
    }
    setParams(p, { replace: true });
  }

  const days = useMemo(() => {
    if (view === "day") return [day];
    const first = monday(day);
    return Array.from({ length: 7 }, (_, i) => shift(first, i));
  }, [view, day]);
  const from = new Date(`${days[0]}T00:00`).toISOString();
  const to = new Date(
    `${shift(days[days.length - 1]!, 1)}T00:00`,
  ).toISOString();

  const diary = useQuery({
    queryKey: ["crm", "diary", from, to, type],
    queryFn: () => activitiesApi.diary(from, to, type || undefined),
    refetchInterval: 60_000,
  });
  const arrived = useMutation({
    mutationFn: (id: number) => activitiesApi.arrived(id),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });

  if (diary.error instanceof ApiError && diary.error.isForbidden)
    return <ForbiddenPage />;

  const items = (diary.data ?? []).filter(
    (a) => showCancelled || a.status !== "CANCELLED",
  );
  const byDay = new Map<string, ActivityItem[]>(days.map((d) => [d, []]));
  for (const a of items) byDay.get(londonDay(a.dueAt))?.push(a);

  const step = view === "day" ? 1 : 7;
  const heading =
    view === "day"
      ? formatDayHeading(day)
      : `${shortDay(days[0]!)} – ${shortDay(days[6]!)}`;

  return (
    <main className="page page-wide">
      <header className="page-header">
        <div>
          <h1>Diary</h1>
          <p className="page-subtitle">
            Everyone's meetings, test drives, viewings, handovers, calls and
            tasks. Mark a customer arrived to tell the person they came for.
          </p>
        </div>
        <div className="header-actions">
          <ScheduleButton
            label="New booking"
            className="button-primary"
            initialDate={day}
          />
        </div>
      </header>

      <div className="diary-toolbar" role="toolbar" aria-label="Diary view">
        <div className="view-switch" role="group" aria-label="Range">
          <button
            type="button"
            aria-pressed={view === "day"}
            className={
              view === "day" ? "view-switch-item active" : "view-switch-item"
            }
            onClick={() => set({ view: "day" })}
          >
            Day
          </button>
          <button
            type="button"
            aria-pressed={view === "week"}
            className={
              view === "week" ? "view-switch-item active" : "view-switch-item"
            }
            onClick={() => set({ view: "week" })}
          >
            Week
          </button>
        </div>
        <div className="diary-nav">
          <button
            type="button"
            className="button-ghost"
            aria-label={view === "day" ? "Previous day" : "Previous week"}
            onClick={() => set({ date: shift(day, -step) })}
          >
            <Icon name="arrow-left" size={15} />
          </button>
          <button
            type="button"
            className="button-secondary"
            onClick={() => set({ date: "" })}
          >
            Today
          </button>
          <button
            type="button"
            className="button-ghost"
            aria-label={view === "day" ? "Next day" : "Next week"}
            onClick={() => set({ date: shift(day, step) })}
          >
            <Icon name="arrow-right" size={15} />
          </button>
          <strong className="diary-heading">{heading}</strong>
        </div>
        {narrow && view === "day" && (
          <div className="day-strip" role="group" aria-label="Day">
            {Array.from({ length: 7 }, (_, i) => shift(monday(day), i)).map(
              (d) => (
                <button
                  key={d}
                  type="button"
                  className={d === today ? "day-strip-day is-today" : "day-strip-day"}
                  aria-pressed={d === day}
                  aria-label={shortDay(d)}
                  onClick={() => set({ view: "day", date: d })}
                >
                  <span>{shortDay(d).slice(0, 3)}</span>
                  <strong>{Number(d.slice(8))}</strong>
                </button>
              ),
            )}
          </div>
        )}
        <div className="diary-filters" role="group" aria-label="Type">
          <button
            type="button"
            className={type ? "chip" : "chip is-active"}
            aria-pressed={!type}
            onClick={() => set({ type: "" })}
          >
            All
          </button>
          {TYPES.map((t) => (
            <button
              key={t.code}
              type="button"
              className={type === t.code ? "chip is-active" : "chip"}
              aria-pressed={type === t.code}
              onClick={() => set({ type: type === t.code ? "" : t.code })}
            >
              <Icon name={t.icon} size={13} /> {t.label}
            </button>
          ))}
          <label className="checkbox-inline">
            <input
              type="checkbox"
              checked={showCancelled}
              onChange={(e) => set({ cancelled: e.target.checked ? "1" : "" })}
            />
            Show cancelled
          </label>
        </div>
      </div>

      {arrived.isError && (
        <p className="form-error" role="alert">
          {arrived.error instanceof Error
            ? arrived.error.message
            : "Not recorded."}
        </p>
      )}

      {diary.isLoading && <TableSkeleton rows={6} columns={3} />}
      {diary.isError &&
        !(diary.error instanceof ApiError && diary.error.isForbidden) && (
          <ErrorState
            message="Could not load the diary."
            onRetry={() => void diary.refetch()}
          />
        )}
      {diary.isSuccess && items.length === 0 && (
        <EmptyState
          title="Nothing booked"
          description={
            view === "day"
              ? "There are no bookings on this day."
              : "There are no bookings this week."
          }
        />
      )}
      {diary.isSuccess && items.length > 0 && (
        <div
          className={
            view === "day" ? "diary-grid diary-grid-day" : "diary-grid"
          }
        >
          {days.map((d) => (
            <section
              key={d}
              className={d === today ? "diary-day is-today" : "diary-day"}
              aria-labelledby={`diary-${d}`}
            >
              <h2 id={`diary-${d}`} className="diary-day-heading">
                {view === "week" ? (
                  <button
                    type="button"
                    className="button-ghost"
                    onClick={() => set({ view: "day", date: d })}
                  >
                    {shortDay(d)}
                  </button>
                ) : (
                  formatDayHeading(d)
                )}
              </h2>
              {(byDay.get(d) ?? []).length === 0 ? (
                <p className="text-subtle diary-none">Nothing booked</p>
              ) : (
                <ul className="diary-list">
                  {(byDay.get(d) ?? []).map((a) => (
                    <DiaryEntry
                      key={a.id}
                      item={a}
                      busy={arrived.isPending && arrived.variables === a.id}
                      onArrived={() => arrived.mutate(a.id)}
                    />
                  ))}
                </ul>
              )}
            </section>
          ))}
        </div>
      )}
    </main>
  );
}

function DiaryEntry({
  item: a,
  busy,
  onArrived,
}: {
  item: ActivityItem;
  busy: boolean;
  onArrived: () => void;
}) {
  // Logistics and Workshop see who is coming, not the customer's profile (ADR-138).
  const canOpenCustomer = useCan(P.customersView);
  const classes = ["diary-entry", `diary-${a.typeCode.toLowerCase()}`];
  if (a.status !== "OPEN") classes.push("is-closed");
  if (a.arrivedAt) classes.push("is-arrived");
  const canArrive = a.onPremises && a.status === "OPEN" && !a.arrivedAt;
  // A handover is edited with a reason, and every edit is kept (ADR-139, client 24 Dec).
  const canEdit = a.typeCode === "HANDOVER" && a.status === "OPEN";
  const [editing, setEditing] = useState(false);
  return (
    <li className={classes.join(" ")}>
      {/* Side by side at the top of the card (client 24 Dec, 11:24). */}
      {(canArrive || canEdit) && (
        <div className="diary-entry-actions">
          {canArrive && (
            <button
              type="button"
              className="button-secondary diary-arrived"
              disabled={busy}
              onClick={onArrived}
            >
              <Icon name="user-check" size={14} /> Customer arrived
            </button>
          )}
          {canEdit && (
            <button
              type="button"
              className="button-ghost diary-edit"
              aria-label="Edit handover"
              title="Edit"
              onClick={() => setEditing(true)}
            >
              <Icon name="pencil" size={12} />
            </button>
          )}
        </div>
      )}
      <div className="diary-entry-time">
        {formatTime(a.dueAt)}
        {a.endsAt ? `–${formatTime(a.endsAt)}` : ""}
      </div>
      <div className="diary-entry-what">
        <Icon name={ICON[a.typeCode] ?? "calendar-check"} size={14} />{" "}
        <span>
          {a.typeLabel}
          {ownTitle(a) && (
            <span className="text-muted"> · {ownTitle(a)}</span>
          )}
        </span>
      </div>
      <div className="diary-entry-who">
        {a.customerPublicId && canOpenCustomer ? (
          <Link to={`/crm/customers/${a.customerPublicId}`}>{a.leadName}</Link>
        ) : (
          <span>{a.leadName}</span>
        )}
        {a.vehicleRegistration &&
          a.typeCode !== "CALL" &&
          a.typeCode !== "TASK" && (
            <span className="reg-plate-wrap">
              <span className="reg-plate">{a.vehicleRegistration}</span>
              <CopyButton text={a.vehicleRegistration} />
            </span>
          )}
      </div>
      <div className="text-muted diary-entry-with">
        With {a.responsibleName}
      </div>
      {a.description && (
        <p className="diary-entry-description">{a.description}</p>
      )}
      {a.status === "CANCELLED" && (
        <span className="badge badge-muted">Cancelled</span>
      )}
      {a.status === "COMPLETED" && (
        <span className="badge badge-muted">Done</span>
      )}
      {a.arrivedAt && (
        <span className="badge badge-success">
          Arrived {formatTime(a.arrivedAt)}
          {a.arrivedByName ? ` · ${a.arrivedByName}` : ""}
        </span>
      )}
      {editing && (
        <EditBookingDialog item={a} onClose={() => setEditing(false)} />
      )}
    </li>
  );
}
