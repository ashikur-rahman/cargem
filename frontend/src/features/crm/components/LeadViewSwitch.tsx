import { NavLink } from "react-router-dom";
import { useCan, P } from "@/lib/permissions";

/** List or board: the two views of the same open leads. The board needs crm.move_lead. */
export default function LeadViewSwitch() {
  const canBoard = useCan(P.crmMoveLead);
  if (!canBoard) return null;
  return (
    <nav className="view-switch" aria-label="Lead views">
      <NavLink end to="/crm/leads" className="view-switch-item">
        List
      </NavLink>
      <NavLink to="/crm/leads/board" className="view-switch-item">
        Board
      </NavLink>
    </nav>
  );
}
