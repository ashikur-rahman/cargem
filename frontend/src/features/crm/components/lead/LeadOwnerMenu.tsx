import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import PillMenu from "@/components/ui/PillMenu";
import { crmApi } from "@/features/crm/api";
import type { LeadDetail, LeadOptions } from "@/features/crm/types";
import { useCan, P } from "@/lib/permissions";

/**
 * The lead's salesperson at the top of its page (ADR-158); whoever assigns leads gives an open one to a
 * colleague from here (EP-LBC-006). Someone else sees the name only.
 */
export default function LeadOwnerMenu({
  lead: l,
  options,
}: {
  lead: LeadDetail;
  options?: LeadOptions | undefined;
}) {
  const isOpen = !l.wonAt && !l.lostAt;
  const canAssign =
    useCan(P.crmAssignLead) && isOpen && options?.assignees !== undefined;
  const pill = (
    <>
      <span className="lw-initial" aria-hidden="true">
        {l.assignedUserName?.charAt(0) ?? "–"}
      </span>
      <span className="pill-text">
        <span className="visually-hidden">Salesperson: </span>
        {l.assignedUserName ?? "Unassigned"}
      </span>
    </>
  );
  if (!canAssign) return <span className="pill is-static">{pill}</span>;
  return (
    <PillMenu title="Assign this lead" pill={pill}>
      {(close) => (
        <AssignForm lead={l} assignees={options?.assignees ?? []} onDone={close} />
      )}
    </PillMenu>
  );
}

function AssignForm({
  lead,
  assignees,
  onDone,
}: {
  lead: LeadDetail;
  assignees: NonNullable<LeadOptions["assignees"]>;
  onDone: () => void;
}) {
  const queryClient = useQueryClient();
  const now = lead.assignedUserId != null ? String(lead.assignedUserId) : "";
  const [assignee, setAssignee] = useState(now);
  const assign = useMutation({
    mutationFn: () => crmApi.assign(lead.publicId, assignee ? Number(assignee) : null),
    onSuccess: onDone,
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });
  return (
    <form
      className="lead-action-row"
      onSubmit={(e: FormEvent) => {
        e.preventDefault();
        assign.mutate();
      }}
    >
      <label htmlFor="lead-assignee" className="visually-hidden">
        Salesperson
      </label>
      <select id="lead-assignee" value={assignee} onChange={(e) => setAssignee(e.target.value)}>
        <option value="">Unassigned</option>
        {assignees.map((a) => (
          <option key={a.id} value={String(a.id)}>
            {a.name}
          </option>
        ))}
      </select>
      <button
        type="submit"
        className="button-secondary"
        disabled={assign.isPending || assignee === now}
      >
        {assign.isPending ? "Assigning…" : "Assign"}
      </button>
      {assign.isError && (
        <p className="form-error lw-error" role="alert">
          {assign.error instanceof Error ? assign.error.message : "That did not work."}
        </p>
      )}
    </form>
  );
}
