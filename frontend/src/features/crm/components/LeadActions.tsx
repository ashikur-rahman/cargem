import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState, type ReactNode } from "react";
import Icon from "@/components/ui/Icon";
import { crmApi } from "@/features/crm/api";
import { confirmMove } from "@/features/crm/confirmMove";
import type { LeadDetail, LeadOptions } from "@/features/crm/types";
import { useCan, P } from "@/lib/permissions";
import { useNarrow } from "@/lib/useNarrow";

/**
 * What a salesperson does to an open lead (EP-LBC-004, 006): move its stage, or (with
 * crm.assign_lead) give it to a colleague. Mark lost is under the names (user 28 Dec 13:41). Each control is shown only with its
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
  const [assignee, setAssignee] = useState(
    lead.assignedUserId != null ? String(lead.assignedUserId) : "",
  );

  const done = () => void queryClient.invalidateQueries({ queryKey: ["crm"] });
  const move = useMutation({ mutationFn: () => crmApi.moveStage(lead.publicId, stage), onSettled: done });
  const assign = useMutation({
    mutationFn: () => crmApi.assign(lead.publicId, assignee ? Number(assignee) : null),
    onSettled: done,
  });

  if (!showMoves && !canAssign && !extra) return null;

  const error = [move.error, assign.error].find(Boolean);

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
                if (confirmMove(lead, stage, options.stages.map((s) => s.code)))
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
      </div>
    </section>
  );
}
