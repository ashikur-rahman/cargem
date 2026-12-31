import { useQuery } from "@tanstack/react-query";
import { Link, Navigate, useLocation, useSearchParams } from "react-router-dom";
import { crmApi } from "@/features/crm/api";
import { boardQuery } from "@/features/crm/boardQuery";
import TemperatureMark from "@/features/crm/components/TemperatureMark";
import AgeingBadge from "@/features/crm/components/AgeingBadge";
import LeadCounts from "@/features/crm/components/LeadCounts";
import LeadViewSwitch from "@/features/crm/components/LeadViewSwitch";
import NewEnquiryButton from "@/features/crm/components/NewEnquiryButton";
import ReceivedFilter from "@/features/crm/components/ReceivedFilter";
import { QuietSourcesWarning } from "@/features/crm/components/QuietSources";
import BoardSelectionBar from "@/features/crm/components/BoardSelectionBar";
import { useBoardSelection } from "@/features/crm/boardSelection";
import { trailState } from "@/features/crm/leadTrail";
import { useLeadPreferences } from "@/features/crm/preferences";
import {
  EmptyState,
  ErrorState,
  TableSkeleton,
} from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate, londonDay, receivedRange } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";
import PhoneFilters from "@/components/ui/PhoneFilters";
import { useStepLimit } from "@/lib/useStepLimit";

const UNASSIGNED = "none";

/**
 * Opening Leads (menu, back link) goes to the person's default view (ADR-105). Choosing List on the
 * switch, or a link with filters, stays on the list. The list is drawn only once that is known, so a
 * person whose default is the board does not wait for a list that is replaced at once.
 */
export default function LeadsPage() {
  const [params] = useSearchParams();
  const location = useLocation();
  const canBoard = useCan(P.crmMoveLead);
  const chosen =
    (location.state as { chosen?: boolean } | null)?.chosen === true;
  const byDefault = canBoard && !chosen && params.size === 0;
  const prefs = useLeadPreferences();
  const deciding = byDefault && prefs.isLoading;
  // Read meanwhile: both views need it.
  useQuery({ ...boardQuery(), enabled: deciding });

  if (deciding)
    return (
      <main className="page">
        <header className="page-header">
          <div>
            <h1>Leads</h1>
            <p className="page-subtitle">Enquiries</p>
          </div>
        </header>
        <TableSkeleton rows={5} columns={7} />
      </main>
    );
  if (byDefault && prefs.data?.leadView === "BOARD")
    return <Navigate to="/crm/leads/board" replace />;
  return <LeadList />;
}

/**
 * Leads on the board (EP-LBC-001) as one list, newest first. Someone who sees every lead
 * (crm.assign_lead) filters by source, stage and salesperson, includes hidden ones, and hides or
 * shows several at once (ADR-142). Filters live in the URL (AGENTS §7).
 */
function LeadList() {
  const canCreate = useCan(P.crmViewLead);
  const canFilter = useCan(P.crmAssignLead);
  const selection = useBoardSelection();
  const [params, setParams] = useSearchParams();
  const source = params.get("source") ?? "";
  const stage = params.get("stage") ?? "";
  const assignee = params.get("assignee") ?? "";
  // Open, won or lost (client 21 Dec); lost leads come from their own list (EP-LBC-025).
  const status = params.get("status") ?? "";
  // Received date (client 17 Dec): a quick choice, or two dates for "range".
  const received = params.get("received") ?? "";
  const fromDay = params.get("from") ?? "";
  const toDay = params.get("to") ?? "";
  const [first, last] = receivedRange(received, fromDay, toDay);
  const includeHidden = canFilter && params.get("hidden") === "1";
  const location = useLocation();
  const board = useQuery(boardQuery(includeHidden));

  const lost = useQuery({
    queryKey: ["crm", "lost"],
    queryFn: crmApi.lost,
    enabled: status === "lost",
  });
  const onBoard = (board.data?.columns ?? []).flatMap((column) => column.leads);
  const all = (status === "lost" ? (lost.data?.leads ?? []) : onBoard)
    .filter(
      (l) =>
        (status !== "won" || !l.open) && (status !== "open" || l.open),
    )
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt));
  // The other filters first, so each Received choice can show its own count (client 17 Dec).
  const matching = all.filter(
    (l) =>
      (!source || l.sourceCode === source) &&
      (!stage || l.stageCode === stage) &&
      (!assignee ||
        (assignee === UNASSIGNED
          ? l.assignedUserId == null
          : String(l.assignedUserId) === assignee)),
  );
  const inRange = (iso: string, [a, z]: [string | null, string | null]) => {
    if (!a && !z) return true;
    const day = londonDay(iso);
    return (!a || day >= a) && (!z || day <= z);
  };
  const countFor = (choice: string) => {
    const range = receivedRange(choice, fromDay, toDay);
    return matching.filter((l) => inRange(l.createdAt, range)).length;
  };
  const leads = matching.filter((l) =>
    inRange(l.createdAt, [first, last]),
  );
  const sources = [...new Set(all.map((l) => l.sourceCode))].sort();
  const people = [
    ...new Map(
      all
        .filter((l) => l.assignedUserId != null)
        .map((l) => [
          String(l.assignedUserId),
          l.assignedUserName ?? `User ${l.assignedUserId}`,
        ]),
    ),
  ].sort((a, b) => a[1].localeCompare(b[1]));
  const filtered = Boolean(
    source || stage || assignee || status || first || last,
  );
  // A lost lead is not on the board, so there is nothing to hide.
  const selecting = selection.on && status !== "lost";
  // Rows drawn a step at a time as the list scrolls (client 24 Dec); every lead is already loaded.
  const rows = useStepLimit<HTMLDivElement>(leads.length, 50, params.toString());
  // An opened lead goes to the next one of this list, and back to it with its filters (ADR-158).
  const trail = trailState(leads, `${location.pathname}${location.search}`);

  function setFilter(key: string, value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    setParams(next, { replace: true });
  }

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Leads</h1>
          {board.data ? (
            <LeadCounts
              totalOpen={board.data.totalOpen}
              columns={board.data.columns}
              extra={filtered ? `${leads.length} shown` : undefined}
            />
          ) : (
            <p className="page-subtitle">Enquiries</p>
          )}
        </div>
        <div className="page-actions">
          <LeadViewSwitch />
          {canFilter && !selection.on && (
            <button
              type="button"
              className="button-secondary"
              onClick={selection.start}
            >
              Select leads
            </button>
          )}
          {canCreate && <NewEnquiryButton />}
        </div>
      </header>

      <QuietSourcesWarning />

      {board.data && (
        <div className="toolbar">
          <PhoneFilters
            active={
              [source, stage, assignee, status, first || last].filter(Boolean)
                .length + (includeHidden ? 1 : 0)
            }
          >
          <div className="field toolbar-field">
            <label htmlFor="lead-status">Status</label>
            <select
              id="lead-status"
              value={status}
              onChange={(e) => setFilter("status", e.target.value)}
            >
              <option value="">Open and won</option>
              <option value="open">Open</option>
              <option value="won">Won</option>
              <option value="lost">Lost</option>
            </select>
          </div>
          <ReceivedFilter
            idPrefix="lead"
            received={received}
            fromDay={fromDay}
            toDay={toDay}
            countFor={countFor}
            onChange={setFilter}
          />
          {(first || last) && (
            <p className="received-count" role="status">
              <strong>{leads.length}</strong>{" "}
              {leads.length === 1 ? "lead" : "leads"} received
            </p>
          )}
          {/* Everyone filters by stage: a stage title on the board opens this list for that stage
              (user 28 Dec 12:36). */}
          <div className="field toolbar-field">
            <label htmlFor="lead-stage-filter">Stage</label>
            <select
              id="lead-stage-filter"
              value={stage}
              onChange={(e) => setFilter("stage", e.target.value)}
            >
              <option value="">All stages</option>
              {board.data.columns.map((c) => (
                <option key={c.code} value={c.code}>
                  {c.label}
                </option>
              ))}
            </select>
          </div>
          {canFilter && (
            <>
              <div className="field toolbar-field">
                <label htmlFor="lead-source">Source</label>
                <select
                  id="lead-source"
                  value={source}
                  onChange={(e) => setFilter("source", e.target.value)}
                >
                  <option value="">All sources</option>
                  {sources.map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </select>
              </div>
              <div className="field toolbar-field">
                <label htmlFor="lead-assignee-filter">Assigned to</label>
                <select
                  id="lead-assignee-filter"
                  value={assignee}
                  onChange={(e) => setFilter("assignee", e.target.value)}
                >
                  <option value="">Everyone</option>
                  <option value={UNASSIGNED}>Unassigned</option>
                  {people.map(([id, name]) => (
                    <option key={id} value={id}>
                      {name}
                    </option>
                  ))}
                </select>
              </div>
              <label className="toolbar-check">
                <input
                  type="checkbox"
                  checked={includeHidden}
                  onChange={(e) =>
                    setFilter("hidden", e.target.checked ? "1" : "")
                  }
                />
                Show hidden leads
              </label>
            </>
          )}
          </PhoneFilters>
          {filtered && (
            <button
              type="button"
              className="button-ghost"
              onClick={() => {
                const next = new URLSearchParams(params);
                [
                  "source",
                  "stage",
                  "assignee",
                  "status",
                  "received",
                  "from",
                  "to",
                ].forEach((k) => next.delete(k));
                setParams(next, { replace: true });
              }}
            >
              Clear filters
            </button>
          )}
        </div>
      )}

      {(board.isLoading || lost.isLoading) && (
        <TableSkeleton rows={5} columns={7} />
      )}
      {board.isError && (
        <ErrorState
          message="Could not load leads."
          requestId={
            board.error instanceof ApiError
              ? board.error.problem.requestId
              : undefined
          }
          onRetry={() => void board.refetch()}
        />
      )}
      {lost.isError && (
        <ErrorState
          message="Could not load lost leads."
          onRetry={() => void lost.refetch()}
        />
      )}
      {board.data && !lost.isLoading && leads.length === 0 && (
        <EmptyState
          title={filtered ? "No leads match these filters" : "No leads"}
          description={
            filtered
              ? "Try another source, stage or salesperson, or clear the filters."
              : "Capture an enquiry to create the first lead."
          }
        />
      )}
      {leads.length > 0 && (
        <div className="table-wrap">
          <table className="data-table phone-rows leads-table">
            <thead>
              <tr>
                {selecting && (
                  <th scope="col">
                    <input
                      type="checkbox"
                      aria-label={`Choose all ${leads.length} leads listed`}
                      checked={leads.every((l) =>
                        selection.chosen.has(l.publicId),
                      )}
                      onChange={() =>
                        selection.toggle(leads.map((l) => l.publicId))
                      }
                    />
                  </th>
                )}
                <th scope="col">Name</th>
                <th scope="col">Phone</th>
                <th scope="col">Source</th>
                <th scope="col">Stage</th>
                <th scope="col">Time in stage</th>
                <th scope="col">Assigned to</th>
                <th scope="col">Received</th>
              </tr>
            </thead>
            <tbody>
              {leads.slice(0, rows.limit).map((lead) => (
                <tr key={lead.publicId}>
                  {selecting && (
                    <td className="select-cell">
                      <input
                        type="checkbox"
                        aria-label={`Choose ${lead.customerName}`}
                        checked={selection.chosen.has(lead.publicId)}
                        onChange={() => selection.toggle([lead.publicId])}
                      />
                    </td>
                  )}
                  <td>
                    <TemperatureMark lead={lead} />
                    <Link
                      className="row-link"
                      to={`/crm/leads/${lead.publicId}`}
                      state={trail}
                    >
                      {lead.customerName}
                    </Link>
                    {lead.hidden && (
                      <span className="badge badge-muted badge-tiny">
                        Hidden
                      </span>
                    )}
                  </td>
                  <td>
                    {lead.customerPhone ?? (
                      <span className="text-subtle">None</span>
                    )}
                  </td>
                  <td>{lead.sourceCode}</td>
                  <td>{lead.stageLabel}</td>
                  <td>
                    {lead.open ? (
                      <AgeingBadge
                        ageing={lead.ageing}
                        days={lead.daysInStage}
                      />
                    ) : status === "lost" ? (
                      <span className="badge badge-danger">Lost</span>
                    ) : (
                      <span className="badge badge-success">Won</span>
                    )}
                  </td>
                  <td>
                    {lead.assignedUserName ?? (
                      <span className="text-subtle">Unassigned</span>
                    )}
                  </td>
                  <td>{formatDate(lead.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          {rows.more && (
            <div ref={rows.endRef} className="board-more">
              <button
                type="button"
                className="button-ghost"
                onClick={rows.showMore}
              >
                Show {Math.min(50, rows.left)} more of {rows.left}
              </button>
            </div>
          )}
        </div>
      )}
      {selection.on && (
        <BoardSelectionBar selection={selection} canShow={includeHidden} />
      )}
    </main>
  );
}
