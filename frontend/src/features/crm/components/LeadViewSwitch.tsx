import { useMutation, useQueryClient } from "@tanstack/react-query";
import { NavLink } from "react-router-dom";
import { crmApi } from "@/features/crm/api";
import { useLeadPreferences } from "@/features/crm/preferences";
import type { LeadView } from "@/features/crm/types";
import { useCan, P } from "@/lib/permissions";

/**
 * List or board: the two views of the same open leads. The board needs crm.move_lead. Beside it,
 * "Opens as" sets which of the two Leads opens with for this person (ADR-105).
 */
export default function LeadViewSwitch() {
  const canBoard = useCan(P.crmMoveLead);
  const queryClient = useQueryClient();
  const prefs = useLeadPreferences();
  const save = useMutation({
    mutationFn: (view: LeadView) => crmApi.setLeadView(view),
    onSuccess: (data) => queryClient.setQueryData(["crm", "preferences"], data),
  });
  if (!canBoard) return null;
  return (
    <div className="view-switch-row">
      <nav className="view-switch" aria-label="Lead views">
        {/* state.chosen: the person picked the list here, so it is not redirected to their default. */}
        <NavLink end to="/crm/leads" state={{ chosen: true }} className="view-switch-item">
          List
        </NavLink>
        <NavLink to="/crm/leads/board" className="view-switch-item">
          Board
        </NavLink>
      </nav>
      {prefs.data && (
        <label className="view-default">
          Opens as
          <select
            value={prefs.data.leadView}
            disabled={save.isPending}
            onChange={(e) => save.mutate(e.target.value as LeadView)}
          >
            <option value="LIST">List</option>
            <option value="BOARD">Board</option>
          </select>
        </label>
      )}
    </div>
  );
}
