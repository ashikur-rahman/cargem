import { Link } from "react-router-dom";
import type { BoardColumn } from "@/features/crm/types";
import { useCan, P } from "@/lib/permissions";

/**
 * The line under Leads: how many are open and, for someone who assigns leads, how many have nobody
 * yet, linking to the list filtered to them. {@code extra} adds a note, such as "71 shown".
 */
export default function LeadCounts({
  totalOpen,
  columns,
  suffix,
  extra,
}: {
  totalOpen: number;
  columns: BoardColumn[];
  suffix?: string | undefined;
  extra?: string | undefined;
}) {
  const canAssign = useCan(P.crmAssignLead);
  const unassigned = columns
    .flatMap((c) => c.leads)
    .filter((l) => l.open && l.assignedUserId == null).length;
  return (
    <p className="page-subtitle">
      {totalOpen} open{suffix ?? ""}
      {canAssign && unassigned > 0 && (
        <>
          {" · "}
          <Link
            to="/crm/leads?assignee=none"
            state={{ chosen: true }}
            className="lead-count-link"
          >
            {unassigned} unassigned
          </Link>
        </>
      )}
      {extra ? ` · ${extra}` : ""}
    </p>
  );
}
