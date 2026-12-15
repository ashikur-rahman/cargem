import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { crmApi } from "@/features/crm/api";
import { EmptyState, ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { useCan, P } from "@/lib/permissions";

/**
 * Open leads (EP-LEAD-001), as one list. The kanban board is milestone M1 phase 5; this page exists so
 * captured leads can be found and opened. A salesperson sees their own leads; crm.assign_lead sees all.
 */
export default function LeadsPage() {
  const canCreate = useCan(P.crmViewLead);
  const board = useQuery({ queryKey: ["crm", "board"], queryFn: () => crmApi.board() });
  const leads = (board.data?.columns ?? []).flatMap((column) => column.leads);

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Leads</h1>
          <p className="page-subtitle">
            {board.data ? `${board.data.totalOpen} open` : "Open enquiries"}
          </p>
        </div>
        {canCreate && (
          <Link to="/crm/leads/new" className="button-primary">
            New enquiry
          </Link>
        )}
      </header>

      {board.isLoading && <TableSkeleton rows={5} columns={5} />}
      {board.isError && (
        <ErrorState
          message="Could not load leads."
          requestId={board.error instanceof ApiError ? board.error.problem.requestId : undefined}
          onRetry={() => void board.refetch()}
        />
      )}
      {board.data && leads.length === 0 && (
        <EmptyState
          title="No open leads"
          description="Capture an enquiry to create the first lead."
        />
      )}
      {leads.length > 0 && (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Name</th>
                <th scope="col">Phone</th>
                <th scope="col">Source</th>
                <th scope="col">Stage</th>
                <th scope="col">Days in stage</th>
              </tr>
            </thead>
            <tbody>
              {leads.map((lead) => (
                <tr key={lead.publicId}>
                  <td>
                    <Link className="row-link" to={`/crm/leads/${lead.publicId}`}>
                      {lead.customerName}
                    </Link>
                  </td>
                  <td>{lead.customerPhone ?? <span className="text-subtle">None</span>}</td>
                  <td>{lead.sourceCode}</td>
                  <td>{lead.stageLabel}</td>
                  <td>{lead.daysInStage}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </main>
  );
}
