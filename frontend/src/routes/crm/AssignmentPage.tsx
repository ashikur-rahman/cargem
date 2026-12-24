import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import TableScroll from "@/components/ui/TableScroll";
import { SourceHealthTable } from "@/features/crm/components/QuietSources";
import { useEffect, useState } from "react";
import { assignmentApi, type AssignmentStatus } from "@/features/crm/assignment";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";

const KEY = ["crm", "assignment"];

const WAITING_TEXT: Record<string, string> = {
  NOBODY_ELIGIBLE:
    "Nobody can receive leads: automatic assignment gives leads only to salespeople (a role that works leads but does not assign them).",
  ALL_FULL: "Every salesperson has reached the open-lead limit or is on leave. Raise the limit or close some leads.",
  ALL_ON_LEAVE: "Every salesperson is on leave today, so new leads wait until someone is back.",
};

/**
 * Automatic lead assignment (EP-LBC-011…013, ADR-103): on or off, the open-lead limit, the leads
 * waiting and the salespeople who can receive them. Changing the switch needs crm.configure; the
 * server refuses it otherwise, whatever this page shows.
 */
export default function AssignmentPage() {
  const queryClient = useQueryClient();
  const status = useQuery({ queryKey: KEY, queryFn: () => assignmentApi.status(), refetchInterval: 60_000 });
  const [limit, setLimit] = useState("");

  useEffect(() => {
    if (status.data) setLimit(String(status.data.maxOpenLeads));
  }, [status.data?.maxOpenLeads]); // eslint-disable-line react-hooks/exhaustive-deps

  const done = (s: AssignmentStatus) => {
    queryClient.setQueryData(KEY, s);
    void queryClient.invalidateQueries({ queryKey: ["crm"] });
  };
  const save = useMutation({
    mutationFn: (v: { mode: "MANUAL" | "AUTO"; max: number }) =>
      assignmentApi.update(v.mode, v.max, status.data?.version ?? 0),
    onSuccess: done,
  });
  const run = useMutation({ mutationFn: () => assignmentApi.run(), onSuccess: done });
  const error = save.error ?? run.error;

  if (status.isLoading) return <main className="page"><TableSkeleton rows={4} columns={3} /></main>;
  if (status.isError || !status.data) {
    return (
      <main className="page">
        <ErrorState
          message="Could not load automatic assignment."
          requestId={status.error instanceof ApiError ? status.error.problem.requestId : undefined}
          onRetry={() => void status.refetch()}
        />
      </main>
    );
  }
  const s = status.data;
  const auto = s.mode === "AUTO";
  const limitNumber = Number(limit);
  const limitValid = Number.isInteger(limitNumber) && limitNumber >= 1 && limitNumber <= 200;

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Lead assignment</h1>
          <p className="page-subtitle">
            When automatic assignment is on, new leads are shared among salespeople every {s.checkEveryMinutes} minutes:
            leads from higher-weight sources first, and salespeople take turns.
          </p>
        </div>
        <span className={`badge ${auto ? "badge-success" : "badge-info"}`}>{auto ? "Automatic" : "Manual"}</span>
      </header>

      <section className="card" aria-labelledby="mode-title">
        <h2 id="mode-title">Automatic assignment</h2>
        <dl className="detail-list">
          <div>
            <dt>Status</dt>
            <dd>{auto ? "On: leads are assigned automatically" : "Off: managers assign leads by hand"}</dd>
          </div>
          <div>
            <dt>Open-lead limit</dt>
            <dd>{s.maxOpenLeads} per salesperson</dd>
          </div>
          <div>
            <dt>Waiting for a salesperson</dt>
            <dd>{s.waiting === 1 ? "1 lead" : `${s.waiting} leads`}</dd>
          </div>
          <div>
            <dt>Last run</dt>
            <dd>
              {s.lastRunAt
                ? `${formatDate(s.lastRunAt)}, ${s.lastRunAssigned ?? 0} assigned`
                : "Not yet"}
            </dd>
          </div>
        </dl>
        {s.waitingReason && (
          <p className="form-error" role="alert">
            {WAITING_TEXT[s.waitingReason]}
          </p>
        )}

        {s.canConfigure && (
          <div className="toolbar">
            <div className="toolbar-field">
              <label htmlFor="limit">Open-lead limit</label>
              <input
                id="limit"
                type="number"
                min={1}
                max={200}
                value={limit}
                onChange={(e) => setLimit(e.target.value)}
                aria-invalid={!limitValid}
              />
            </div>
            <button
              type="button"
              className="button-secondary"
              disabled={!limitValid || save.isPending || limitNumber === s.maxOpenLeads}
              onClick={() => save.mutate({ mode: s.mode, max: limitNumber })}
            >
              Save limit
            </button>
          </div>
        )}
        <div className="detail-actions">
          {s.canConfigure && (
            <button
              type="button"
              className="button-primary"
              disabled={!limitValid || save.isPending}
              onClick={() => save.mutate({ mode: auto ? "MANUAL" : "AUTO", max: limitNumber })}
            >
              {save.isPending ? "Saving…" : auto ? "Switch off" : "Switch on"}
            </button>
          )}
          {auto && (
            <button type="button" className="button-secondary" disabled={run.isPending} onClick={() => run.mutate()}>
              {run.isPending ? "Assigning…" : "Assign now"}
            </button>
          )}
        </div>
        {error && (
          <p className="form-error" role="alert">
            {error instanceof Error ? error.message : "That did not work."}
          </p>
        )}
      </section>

      <section className="card" aria-labelledby="staff-title">
        <h2 id="staff-title">Salespeople who can receive leads</h2>
        {s.staff.length === 0 ? (
          <p className="text-muted">
            Nobody. Leads go only to staff whose role works leads but does not assign them, for example Sales
            Executive.
          </p>
        ) : (
          <TableScroll label="Salespeople who can receive leads">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Name</th>
                  <th scope="col">Open leads</th>
                  <th scope="col">Receives new leads</th>
                </tr>
              </thead>
              <tbody>
                {s.staff.map((p) => (
                  <tr key={p.userId}>
                    <td>{p.name}</td>
                    <td>{p.openLeads}</td>
                    <td>
                      {p.onLeave ? (
                        <span className="badge badge-muted">No, on leave today</span>
                      ) : (
                        <span className={`badge ${p.full ? "badge-warning" : "badge-success"}`}>
                          {p.full ? "No, at the limit" : "Yes"}
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </TableScroll>
        )}
      </section>
      <SourceHealthTable />
    </main>
  );
}
