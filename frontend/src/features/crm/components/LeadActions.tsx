import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState, type ReactNode } from "react";
import Icon from "@/components/ui/Icon";
import { crmApi } from "@/features/crm/api";
import { confirmMoveBack } from "@/features/crm/confirmMoveBack";
import type { LeadDetail, LeadOptions } from "@/features/crm/types";
import { useCan, P } from "@/lib/permissions";
import { useNarrow } from "@/lib/useNarrow";

/**
 * What a salesperson does to an open lead (EP-LBC-004…006): move its stage, mark it lost with a
 * reason, or (with crm.assign_lead) give it to a colleague. Each control is shown only with its
 * permission; the server checks again and its refusal is shown as it comes.
 */
export default function LeadActions({
  lead,
  options,
  extra,
}: {
  lead: LeadDetail;
  options: LeadOptions;
  /** A control beside the title, such as Hide from board (client 21 Dec). */
  extra?: ReactNode;
}) {
  const queryClient = useQueryClient();
  const canMove = useCan(P.crmMoveLead);
  const canAssign = useCan(P.crmAssignLead) && options.assignees !== undefined;

  // A phone has Move stage and Mark lost in the bar at the foot of the page (LeadPhoneBar).
  const showMoves = !useNarrow() && canMove;

  const [stage, setStage] = useState(lead.stageCode);
  const [reason, setReason] = useState("");
  const [note, setNote] = useState("");
  const [assignee, setAssignee] = useState(
    lead.assignedUserId != null ? String(lead.assignedUserId) : "",
  );

  const done = () => void queryClient.invalidateQueries({ queryKey: ["crm"] });
  const move = useMutation({ mutationFn: () => crmApi.moveStage(lead.publicId, stage), onSettled: done });
  const lost = useMutation({
    mutationFn: () => crmApi.markLost(lead.publicId, reason, note.trim() || undefined),
    onSettled: done,
  });
  const assign = useMutation({
    mutationFn: () => crmApi.assign(lead.publicId, assignee ? Number(assignee) : null),
    onSettled: done,
  });

  if (!showMoves && !canAssign && !extra) return null;

  const error = [move.error, lost.error, assign.error].find(Boolean);

  function submit(e: FormEvent, run: () => void) {
    e.preventDefault();
    run();
  }

  return (
    <section className="card lead-actions-card" aria-labelledby="lead-actions-title">
      <div className="lead-actions-head">
        <h2 id="lead-actions-title">Actions</h2>
        {extra}
      </div>
      {error && (
        <p className="form-error" role="alert">
          {error instanceof Error ? error.message : "That did not work."}
        </p>
      )}
      <div className="lead-actions">
        {showMoves && (
          <form className="lead-action" onSubmit={(e) =>
              submit(e, () => {
                if (confirmMoveBack(lead, stage, options.stages.map((s) => s.code)))
                  move.mutate();
              })
            }>
            <h3>
              <Icon name="arrow-right" size={14} />
              Move stage
            </h3>
            <div className="lead-action-row">
              <label htmlFor="lead-stage" className="visually-hidden">Stage</label>
              <select id="lead-stage" value={stage} onChange={(e) => setStage(e.target.value)}>
                {options.stages.map((s) => (
                  <option key={s.code} value={s.code}>
                    {s.label}
                  </option>
                ))}
              </select>
              <button
                type="submit"
                className="button-secondary"
                disabled={stage === lead.stageCode || move.isPending}
              >
                {move.isPending ? "Moving…" : "Move"}
              </button>
            </div>
          </form>
        )}

        {canAssign && (
          <form className="lead-action" onSubmit={(e) => submit(e, () => assign.mutate())}>
            <h3>
              <Icon name="user-check" size={14} />
              Assign
            </h3>
            <div className="lead-action-row">
              <label htmlFor="lead-assignee" className="visually-hidden">Salesperson</label>
              <select id="lead-assignee" value={assignee} onChange={(e) => setAssignee(e.target.value)}>
                <option value="">Unassigned</option>
                {(options.assignees ?? []).map((a) => (
                  <option key={a.id} value={String(a.id)}>
                    {a.name}
                  </option>
                ))}
              </select>
              <button
                type="submit"
                className="button-secondary"
                disabled={
                  assign.isPending ||
                  assignee === (lead.assignedUserId != null ? String(lead.assignedUserId) : "")
                }
              >
                {assign.isPending ? "Assigning…" : "Assign"}
              </button>
            </div>
          </form>
        )}

        {showMoves && (
          <form className="lead-action" onSubmit={(e) => submit(e, () => lost.mutate())}>
            <h3>
              <Icon name="x-circle" size={14} />
              Mark lost
            </h3>
            <div className="lead-action-row">
              <label htmlFor="lead-lost-reason" className="visually-hidden">Reason</label>
              <select id="lead-lost-reason" value={reason} onChange={(e) => setReason(e.target.value)}>
                <option value="">Choose a reason</option>
                {options.lostReasons.map((r) => (
                  <option key={r.code} value={r.code}>
                    {r.label}
                  </option>
                ))}
              </select>
              <label htmlFor="lead-lost-note" className="visually-hidden">Note (optional)</label>
              <input id="lead-lost-note" placeholder="Note (optional)" value={note} maxLength={500} onChange={(e) => setNote(e.target.value)} />
              <button type="submit" className="button-secondary" disabled={!reason || lost.isPending}>
                {lost.isPending ? "Saving…" : "Mark lost"}
              </button>
            </div>
          </form>
        )}
      </div>
    </section>
  );
}
