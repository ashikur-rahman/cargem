import type { LeadCard } from "@/features/crm/types";
import { formatShort, relativeDays } from "@/lib/format";

/** Days in this stage; a lead near or past the stage's limit is named, not only coloured. */
export function InStage({ lead }: { lead: LeadCard }) {
  return (
    <p className={`board-card-fact is-${lead.ageing.toLowerCase()}`}>
      <span className="board-card-fact-label">
        {lead.ageing === "BREACHED"
          ? "Stage overdue"
          : lead.ageing === "AT_RISK"
            ? "Stage due soon"
            : "In stage"}
      </span>
      <strong>
        {lead.daysInStage} {lead.daysInStage === 1 ? "day" : "days"}
      </strong>
    </p>
  );
}

/** The next open follow-up on a card; overdue ones are marked, not only coloured. */
export function FollowUp({ at }: { at?: string | null | undefined }) {
  if (!at) {
    return (
      <p className="board-card-fact">
        <span className="board-card-fact-label">Follow-up</span>
        <span className="text-subtle">None</span>
      </p>
    );
  }
  const overdue = Date.parse(at) < Date.now();
  return (
    <p className={`board-card-fact${overdue ? " is-overdue" : ""}`}>
      <span className="board-card-fact-label">
        {overdue ? "Overdue" : "Follow-up"}
      </span>
      {/* Days from today, not the date (client 24 Dec); the date and time on hover. */}
      <time dateTime={at} title={formatShort(at)}>
        {relativeDays(at)}
      </time>
    </p>
  );
}
