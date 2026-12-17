import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type DragEvent, useState } from "react";
import { Link } from "react-router-dom";
import { crmApi } from "@/features/crm/api";
import AgeingBadge from "@/features/crm/components/AgeingBadge";
import LeadCounts from "@/features/crm/components/LeadCounts";
import LeadViewSwitch from "@/features/crm/components/LeadViewSwitch";
import NewEnquiryButton from "@/features/crm/components/NewEnquiryButton";
import MarkLostDialog from "@/features/crm/components/MarkLostDialog";
import type { BoardColumn, LeadCard } from "@/features/crm/types";
import { EmptyState, ErrorState } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { useCan, P } from "@/lib/permissions";
import Icon from "@/components/ui/Icon";
import { stageIcon } from "@/features/crm/stageIcons";

/**
 * The lead board (EP-LBC-001, UI_UX §11.1 `/crm/leads/board`): leads in stage columns, newest
 * first; won leads stay in the Won column until a manager hides them (EP-LBC-008). Clicking anywhere
 * on a card opens the lead. An open card moves by its "Move to" list or by dragging it to another
 * column; both call the same stage command (EP-LBC-004), and the server decides.
 */
export default function LeadBoardPage() {
  const queryClient = useQueryClient();
  const canCreate = useCan(P.crmViewLead);
  const canMove = useCan(P.crmMoveLead);
  const [dragging, setDragging] = useState<string | null>(null);
  const [dropTarget, setDropTarget] = useState<string | null>(null);
  const [losing, setLosing] = useState<LeadCard | null>(null);

  const board = useQuery({
    queryKey: ["crm", "board"],
    queryFn: () => crmApi.board(),
  });
  const move = useMutation({
    mutationFn: ({ lead, stage }: { lead: string; stage: string }) =>
      crmApi.moveStage(lead, stage),
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });

  const columns = board.data?.columns ?? [];

  function onDrop(e: DragEvent, column: BoardColumn) {
    if (!canMove) return;
    e.preventDefault();
    const lead = e.dataTransfer.getData("text/plain");
    setDropTarget(null);
    setDragging(null);
    const from = columns.find((c) => c.leads.some((l) => l.publicId === lead));
    if (lead && from && from.code !== column.code)
      move.mutate({ lead, stage: column.code });
  }

  return (
    <main className="page page-wide">
      <header className="page-header">
        <div>
          <h1>Leads</h1>
          {board.data ? (
            <LeadCounts
              totalOpen={board.data.totalOpen}
              columns={board.data.columns}
              suffix=", by stage"
            />
          ) : (
            <p className="page-subtitle">Open enquiries by stage</p>
          )}
        </div>
        <div className="page-actions">
          <LeadViewSwitch />
          {canCreate && <NewEnquiryButton />}
        </div>
      </header>

      {move.isError && (
        <p className="form-error" role="alert">
          {move.error instanceof Error
            ? move.error.message
            : "The lead could not be moved."}
        </p>
      )}

      {board.isLoading && (
        <div className="board" aria-busy="true">
          {[0, 1, 2, 3].map((i) => (
            <div key={i} className="board-column skeleton-block" />
          ))}
        </div>
      )}
      {board.isError && (
        <ErrorState
          message="Could not load the board."
          requestId={
            board.error instanceof ApiError
              ? board.error.problem.requestId
              : undefined
          }
          onRetry={() => void board.refetch()}
        />
      )}
      {board.data && board.data.totalOpen === 0 && (
        <EmptyState
          title="No open leads"
          description="Capture an enquiry to create the first lead."
        />
      )}
      {board.data && board.data.totalOpen > 0 && (
        <div className="board">
          {columns.map((column) => (
            <section
              key={column.code}
              className={`board-column${dropTarget === column.code ? " is-drop-target" : ""}`}
              aria-labelledby={`col-${column.code}`}
              onDragOver={(e) => {
                if (!canMove || !dragging) return;
                e.preventDefault();
                setDropTarget(column.code);
              }}
              onDragLeave={() =>
                setDropTarget((t) => (t === column.code ? null : t))
              }
              onDrop={(e) => onDrop(e, column)}
            >
              <header className="board-column-header">
                <span className="board-stage-icon" aria-hidden="true">
                  <Icon name={stageIcon(column.code)} size={16} />
                </span>
                <h2 id={`col-${column.code}`}>{column.label}</h2>
                <span
                  className="board-count"
                  aria-label={`${column.count} leads`}
                >
                  {column.count}
                </span>
              </header>
              {column.maxDays != null && (
                <p className="board-column-hint">
                  Target: {column.maxDays} days
                </p>
              )}
              <ul className="board-cards">
                {column.leads.map((lead) => (
                  <BoardCard
                    key={lead.publicId}
                    lead={lead}
                    columns={columns}
                    canMove={canMove && lead.open}
                    moving={
                      move.isPending && move.variables?.lead === lead.publicId
                    }
                    onMove={(stage) =>
                      move.mutate({ lead: lead.publicId, stage })
                    }
                    onLost={() => setLosing(lead)}
                    onDragStart={() => setDragging(lead.publicId)}
                    onDragEnd={() => {
                      setDragging(null);
                      setDropTarget(null);
                    }}
                  />
                ))}
                {column.leads.length === 0 && (
                  <li className="board-empty">No leads</li>
                )}
              </ul>
            </section>
          ))}
        </div>
      )}
      {losing && (
        <MarkLostDialog lead={losing} onClose={() => setLosing(null)} />
      )}
    </main>
  );
}

function BoardCard({
  lead,
  columns,
  canMove,
  moving,
  onMove,
  onLost,
  onDragStart,
  onDragEnd,
}: {
  lead: LeadCard;
  columns: BoardColumn[];
  canMove: boolean;
  moving: boolean;
  onMove: (stage: string) => void;
  onLost: () => void;
  onDragStart: () => void;
  onDragEnd: () => void;
}) {
  const selectId = `move-${lead.publicId}`;
  return (
    <li
      className="board-card is-clickable"
      draggable={canMove}
      onDragStart={(e) => {
        e.dataTransfer.setData("text/plain", lead.publicId);
        e.dataTransfer.effectAllowed = "move";
        onDragStart();
      }}
      onDragEnd={onDragEnd}
    >
      {/* The title link stretches over the whole card (crm.css), so a click anywhere opens the
          lead and the keyboard reaches it as one link; the Move to list sits above it. */}
      <Link
        className="board-card-title"
        to={`/crm/leads/${lead.publicId}`}
        draggable={false}
      >
        {lead.customerName}
      </Link>
      <div className="board-card-meta">
        <span className="chip">{lead.sourceCode}</span>
        {lead.open ? (
          <AgeingBadge ageing={lead.ageing} days={lead.daysInStage} />
        ) : (
          <span className="badge badge-success">Won</span>
        )}
      </div>
      <p className="board-card-owner">
        {lead.assignedUserName ?? (
          <span className="text-subtle">Unassigned</span>
        )}
      </p>
      {canMove && (
        <div className="board-card-move">
          <label htmlFor={selectId}>Move to</label>
          <select
            id={selectId}
            value={lead.stageCode}
            disabled={moving}
            onChange={(e) => onMove(e.target.value)}
          >
            {columns.map((c) => (
              <option key={c.code} value={c.code}>
                {c.label}
              </option>
            ))}
          </select>
        </div>
      )}
      {canMove && (
        <div className="board-card-lost-row">
          <button
            type="button"
            className="button-ghost board-card-lost"
            disabled={moving}
            onClick={onLost}
          >
            Mark lost
          </button>
        </div>
      )}
    </li>
  );
}
