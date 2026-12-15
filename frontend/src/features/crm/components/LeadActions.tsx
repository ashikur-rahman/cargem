import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { crmApi } from "@/features/crm/api";
import type { LeadDetail, LeadOptions } from "@/features/crm/types";
import { useCan, P } from "@/lib/permissions";

/**
 * What a salesperson does to an open lead (EP-LBC-004…006): move its stage, mark it lost with a
 * reason, or (with crm.assign_lead) give it to a colleague. Each control is shown only with its
 * permission; the server checks again and its refusal is shown as it comes.
 */
export default function LeadActions({ lead, options }: { lead: LeadDetail; options: LeadOptions }) {
  const queryClient = useQueryClient();
  const canMove = useCan(P.crmMoveLead);
  const canAssign = useCan(P.crmAssignLead) && options.assignees !== undefined;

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

  if (!canMove && !canAssign) return null;

  const error = [move.error, lost.error, assign.error].find(Boolean);

  function submit(e: FormEvent, run: () => void) {
    e.preventDefault();
    run();
  }

  return (
    <section className="card" aria-labelledby="lead-actions-title">
      <h2 id="lead-actions-title">Actions</h2>
      {error && (
        <p className="form-error" role="alert">
          {error instanceof Error ? error.message : "That did not work."}
        </p>
      )}
      <div className="lead-actions">
        {canMove && (
          <form className="lead-action" onSubmit={(e) => submit(e, () => move.mutate())}>
            <h3>Move stage</h3>
            <label htmlFor="lead-stage">Stage</label>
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
          </form>
        )}

        {canAssign && (
          <form className="lead-action" onSubmit={(e) => submit(e, () => assign.mutate())}>
            <h3>Assign</h3>
            <label htmlFor="lead-assignee">Salesperson</label>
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
          </form>
        )}

        {canMove && (
          <form className="lead-action" onSubmit={(e) => submit(e, () => lost.mutate())}>
            <h3>Mark lost</h3>
            <label htmlFor="lead-lost-reason">Reason</label>
            <select id="lead-lost-reason" value={reason} onChange={(e) => setReason(e.target.value)}>
              <option value="">Choose a reason</option>
              {options.lostReasons.map((r) => (
                <option key={r.code} value={r.code}>
                  {r.label}
                </option>
              ))}
            </select>
            <label htmlFor="lead-lost-note">Note (optional)</label>
            <input id="lead-lost-note" value={note} maxLength={500} onChange={(e) => setNote(e.target.value)} />
            <button type="submit" className="button-secondary" disabled={!reason || lost.isPending}>
              {lost.isPending ? "Saving…" : "Mark lost"}
            </button>
          </form>
        )}
      </div>
    </section>
  );
}
