import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router-dom";
import Dialog from "@/components/ui/Dialog";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { formatDate } from "@/lib/format";
import { ACTION_LABELS, type Drill, elapsedText, type ReportLead, reportsApi } from "@/features/crm/reports";

/**
 * The leads behind a figure, in a table. `mode` decides the last columns: the slowest-moving list
 * shows how long each lead has waited, a drill-down shows when it was won or lost.
 */
export function LeadTable({ leads, mode }: { leads: ReportLead[]; mode: "slow" | "drill" }) {
  return (
    <div className="table-wrap">
      <table className="data-table report-table">
        <thead>
          <tr>
            <th scope="col">Lead</th>
            <th scope="col">Contact</th>
            <th scope="col">Vehicle</th>
            <th scope="col">Source</th>
            <th scope="col">Stage</th>
            <th scope="col">Salesperson</th>
            <th scope="col">Last action</th>
            {mode === "slow" ? (
              <>
                <th scope="col">Without action</th>
                <th scope="col">Lead age</th>
              </>
            ) : (
              <th scope="col" className="report-outcome">
                Outcome
              </th>
            )}
          </tr>
        </thead>
        <tbody>
          {leads.map((l) => (
            <tr key={l.publicId}>
              <td>
                <Link to={`/crm/leads/${l.publicId}`}>{l.customerName}</Link>
              </td>
              <td>
                {l.phone || l.email ? (
                  <>
                    {l.phone && <span className="nowrap">{l.phone}</span>}
                    {l.phone && l.email && <br />}
                    {l.email && <span className="text-muted">{l.email}</span>}
                  </>
                ) : (
                  <span className="text-muted">None</span>
                )}
              </td>
              <td>{l.vehicleVrm ? <span className="reg-plate">{l.vehicleVrm}</span> : <span className="text-muted">None</span>}</td>
              <td>{l.sourceLabel}</td>
              <td>{l.stageLabel}</td>
              <td>{l.assignedUserName ?? <span className="text-muted">Unassigned</span>}</td>
              <td>
                {l.lastActionAt ? (
                  <>
                    {ACTION_LABELS[l.lastActionKind ?? ""] ?? l.lastActionKind}
                    <br />
                    <span className="text-muted nowrap">{formatDate(l.lastActionAt)}</span>
                  </>
                ) : (
                  <span className="badge badge-warning">Never contacted</span>
                )}
              </td>
              {mode === "slow" ? (
                <>
                  <td className="nowrap">
                    <strong>{elapsedText(l.lastActionAt ?? l.createdAt)}</strong>
                  </td>
                  <td className="nowrap">{elapsedText(l.createdAt)}</td>
                </>
              ) : (
                <td className="report-outcome">
                  {l.wonAt ? (
                    <>
                      <span className="badge badge-success outcome-pill">Sold</span>
                      <span className="outcome-when">{formatDate(l.wonAt)}</span>
                    </>
                  ) : l.lostAt ? (
                    <>
                      <span className="badge badge-danger outcome-pill">Lost</span>
                      <span className="outcome-when">{formatDate(l.lostAt)}</span>
                    </>
                  ) : (
                    <span className="badge badge-warning outcome-pill">Open</span>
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

/** Previous and next, with where you are. */
export function Pager({
  page,
  totalPages,
  total,
  onPage,
}: {
  page: number;
  totalPages: number;
  total: number;
  onPage: (page: number) => void;
}) {
  if (totalPages <= 1) return null;
  return (
    <nav className="pager no-print" aria-label="Pages">
      <button type="button" className="button-secondary" disabled={page === 0} onClick={() => onPage(page - 1)}>
        Previous
      </button>
      <span className="text-muted">
        Page {page + 1} of {totalPages} · {total} leads
      </span>
      <button type="button" className="button-secondary" disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)}>
        Next
      </button>
    </nav>
  );
}

/** The drill-down (MET-R-2, MET-R-17): the same definition as the figure, a page at a time. */
export function DrillDialog({ drill, onClose }: { drill: Drill | null; onClose: () => void }) {
  return (
    <Dialog open={drill !== null} title={drill?.title ?? ""} onClose={onClose} wide>
      {drill && <DrillBody key={JSON.stringify(drill)} drill={drill} />}
    </Dialog>
  );
}

function DrillBody({ drill }: { drill: Drill }) {
  const [page, setPage] = useState(0);
  const leads = useQuery({
    queryKey: ["crm", "reports", "leads", drill, page],
    queryFn: () => reportsApi.leads(drill, page),
  });
  if (leads.isLoading) return <TableSkeleton rows={5} columns={5} />;
  if (leads.isError || !leads.data) {
    return <ErrorState message="Could not load these leads." onRetry={() => void leads.refetch()} />;
  }
  const d = leads.data;
  return (
    <div className="drill">
      <p className="text-muted">
        {d.total} lead{d.total === 1 ? "" : "s"}
      </p>
      {d.total === 0 ? <p>No leads match this figure.</p> : <LeadTable leads={d.data} mode="drill" />}
      <Pager page={d.page} totalPages={d.totalPages} total={d.total} onPage={setPage} />
    </div>
  );
}
