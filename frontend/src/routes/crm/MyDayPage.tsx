import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { type ActivityItem, activitiesApi, bookingLink } from "@/features/crm/activities";
import { crmApi } from "@/features/crm/api";
import LeadAlertsBell from "@/features/crm/components/LeadAlertsBell";
import QuietLeadsCard from "@/features/crm/components/QuietLeadsCard";
import { ReviewDueCard } from "@/features/crm/components/LeadReview";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";
import ForbiddenPage from "@/routes/errors/ForbiddenPage";
import { StatCard } from "@/features/crm/components/StatCard";
import CopyButton from "@/components/ui/CopyButton";

/**
 * My day (US-CRM-044, EP-LBC-016, ADR-106). Every number says what it counts (FR-CRM-068). Someone
 * who assigns leads can look at a salesperson's day; the choice lives in the URL (AGENTS §7).
 */
export default function MyDayPage() {
  const canAssign = useCan(P.crmAssignLead);
  const canAct = useCan(P.crmManageActivity);
  const [params, setParams] = useSearchParams();
  const userId = canAssign && params.get("user") ? Number(params.get("user")) : undefined;
  const queryClient = useQueryClient();
  const day = useQuery({
    queryKey: ["crm", "my-day", userId ?? "me"],
    queryFn: () => activitiesApi.myDay(userId),
    refetchInterval: 60_000,
  });
  const options = useQuery({
    queryKey: ["crm", "options"],
    queryFn: () => crmApi.options(),
    enabled: canAssign,
  });
  const done = useMutation({
    mutationFn: ({ id, noAnswer }: { id: number; noAnswer: boolean }) =>
      activitiesApi.complete(id, undefined, noAnswer),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });

  if (day.isLoading) return <TableSkeleton rows={6} columns={3} />;
  if (day.error instanceof ApiError && day.error.isForbidden) return <ForbiddenPage />;
  if (day.isError || !day.data) {
    return <ErrorState message="Could not load your day." onRetry={() => void day.refetch()} />;
  }
  const d = day.data;
  const largest = Math.max(1, ...d.byStage.map((s) => s.count));
  const mine = userId === undefined;

  return (
    <main className="page">
      <header className="page-header">
        <div>
          {/* The warnings as a bell beside the title (client 22 Dec). */}
          <div className="page-title-row">
            <h1>{mine ? "My day" : `${d.userName}'s day`}</h1>
            <LeadAlertsBell title="My day alerts" />
          </div>
          <p className="page-subtitle">
            {new Intl.DateTimeFormat("en-GB", {
              weekday: "long",
              day: "numeric",
              month: "long",
              timeZone: "Europe/London",
            }).format(new Date())}
          </p>
        </div>
        {canAssign && options.data?.assignees && (
          <div className="toolbar-field">
            <label htmlFor="day-user">Whose day</label>
            <select
              id="day-user"
              value={userId ?? ""}
              onChange={(e) => setParams(e.target.value ? { user: e.target.value } : {}, { replace: true })}
            >
              <option value="">Mine</option>
              {options.data.assignees.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.name}
                </option>
              ))}
            </select>
          </div>
        )}
      </header>


      <section className="stat-grid" aria-label="Today in numbers">
        <StatCard value={d.openLeads} label="Open leads" help="Assigned now, not won or lost" />
        <StatCard value={d.newToday} label="New today" help="Leads given to you today" />
        <StatCard value={d.overdue} label="Overdue" help="Follow-ups past their time" alert={d.overdue > 0} />
        <StatCard value={d.dueToday} label="Due today" help="Follow-ups from now to the end of today" />
      </section>

      <section className="card" aria-labelledby="today-title">
        <h2 id="today-title">Overdue and today</h2>
        <FollowUpTable items={d.overdueAndToday} empty="Nothing overdue or due today." onDone={canAct && mine ? (id, noAnswer) => done.mutate({ id, noAnswer }) : undefined} busy={done.isPending} />
      </section>

      {mine && <QuietLeadsCard />}
      <QuietLeadsCard team />
      <ReviewDueCard />

      <div className="lead-grid lead-grid-halves">
        <section className="card" aria-labelledby="stages-title">
          <h2 id="stages-title">Open leads by stage</h2>
          <p className="text-muted">The stage each lead is in now.</p>
          <ul className="stage-bars">
            {d.byStage.map((s) => (
              <li key={s.code} className="stage-bar">
                <span>{s.label}</span>
                <span className="stage-bar-track" aria-hidden="true">
                  <span className="stage-bar-fill" style={{ width: `${(s.count / largest) * 100}%`, display: "block" }} />
                </span>
                <strong>{s.count}</strong>
              </li>
            ))}
          </ul>
        </section>
        <section className="card" aria-labelledby="upcoming-title">
          <h2 id="upcoming-title">Next 7 days</h2>
          <FollowUpTable items={d.upcoming} empty="Nothing scheduled for the coming week." />
        </section>
      </div>
    </main>
  );
}

function FollowUpTable({
  items,
  empty,
  onDone,
  busy = false,
}: {
  items: ActivityItem[];
  empty: string;
  /** `noAnswer` for a call the customer did not answer (ADR-149). */
  onDone?: ((id: number, noAnswer: boolean) => void) | undefined;
  busy?: boolean;
}) {
  if (items.length === 0) return <p className="text-muted">{empty}</p>;
  return (
    <div className="table-wrap">
      <table className="data-table phone-rows day-table">
        <thead>
          <tr>
            <th scope="col">When</th>
            <th scope="col">What</th>
            <th scope="col">Lead</th>
            {onDone && <th scope="col">Action</th>}
          </tr>
        </thead>
        <tbody>
          {items.map((a) => (
            <tr key={a.id}>
              <td>
                {a.overdue ? <span className="badge badge-danger">Overdue</span> : null} {formatDate(a.dueAt)}
              </td>
              <td>
                <span className="chip">{a.typeLabel}</span> {a.subject}
              </td>
              <td>
                <Link to={bookingLink(a) ?? "/crm/my-day"}>{a.leadName}</Link>
                {a.vehicleRegistration && (
                  <>
                    {" "}
                    <span className="reg-plate-wrap">
                      <span className="reg-plate">{a.vehicleRegistration}</span>
                      <CopyButton text={a.vehicleRegistration} />
                    </span>
                  </>
                )}
              </td>
              {onDone && (
                <td>
                  <button type="button" className="button-secondary" disabled={busy} onClick={() => onDone(a.id, false)}>
                    Done
                  </button>
                  {a.typeCode === "CALL" && (
                    <button type="button" className="button-ghost" disabled={busy} onClick={() => onDone(a.id, true)}>
                      No answer
                    </button>
                  )}
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
