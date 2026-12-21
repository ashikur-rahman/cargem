import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { crmApi } from "@/features/crm/api";
import type { BoardColumn } from "@/features/crm/types";
import { londonDay } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

/**
 * The line under Leads: how many are open, then quick links to the list filtered to them (client
 * 21 Dec): unassigned (for someone who assigns leads), won, lost and received today. {@code extra}
 * adds a note, such as "71 shown".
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
  // Lost leads are not on the board (EP-LBC-025).
  const lost = useQuery({ queryKey: ["crm", "lost"], queryFn: crmApi.lost });
  const cards = columns.flatMap((c) => c.leads);
  const unassigned = cards.filter(
    (l) => l.open && l.assignedUserId == null,
  ).length;
  const won = cards.filter((l) => !l.open).length;
  const today = londonDay(new Date());
  const receivedToday = [...cards, ...(lost.data?.leads ?? [])].filter(
    (l) => londonDay(l.createdAt) === today,
  ).length;
  const links: [string, string][] = [
    ...(canAssign && unassigned > 0
      ? ([[`${unassigned} unassigned`, "assignee=none"]] as [string, string][])
      : []),
    [`${won} won`, "status=won"],
    ...(lost.data
      ? ([[`${lost.data.total} lost`, "status=lost"]] as [string, string][])
      : []),
    [`${receivedToday} received today`, "received=today"],
  ];
  return (
    <p className="page-subtitle">
      {totalOpen} open{suffix ?? ""}
      {links.map(([label, query]) => (
        <span key={query}>
          {" · "}
          <Link
            to={`/crm/leads?${query}`}
            state={{ chosen: true }}
            className="lead-count-link"
          >
            {label}
          </Link>
        </span>
      ))}
      {extra ? ` · ${extra}` : ""}
    </p>
  );
}
