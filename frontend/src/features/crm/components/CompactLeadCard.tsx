import { Link } from "react-router-dom";
import CopyButton from "@/components/ui/CopyButton";
import Icon from "@/components/ui/Icon";
import { FollowUp, InStage } from "@/features/crm/components/LeadCardFacts";
import { ReservationMarkers } from "@/features/crm/components/ReservationMarkers";
import { shortSource } from "@/features/crm/shortNames";
import type { BoardColumn, LeadCard } from "@/features/crm/types";
import { DocMarkers } from "@/features/documents/BoardDocMarkers";
import type { BoardMarker } from "@/features/documents/useBoardMarkers";
import { londonDay, relativeDays } from "@/lib/format";

/** What the round button says about the next follow-up, in colour, shape and words. */
function followUpState(at?: string | null) {
  if (!at)
    return {
      tone: "none",
      icon: "triangle-alert",
      text: "No follow-up booked",
    } as const;
  if (Date.parse(at) < Date.now())
    return {
      tone: "overdue",
      icon: "chevron-left",
      text: `Follow-up overdue: ${relativeDays(at)}`,
    } as const;
  const today = londonDay(at) === londonDay(new Date());
  return {
    tone: today ? "today" : "later",
    icon: "chevron-right",
    text: `Follow-up ${relativeDays(at)}`,
  } as const;
}

function initials(name: string): string {
  const words = name.trim().split(/\s+/);
  const last = words.length > 1 ? words[words.length - 1] : "";
  return `${words[0]?.[0] ?? ""}${last?.[0] ?? ""}`.toUpperCase();
}

/**
 * A lead on the desktop board, small enough to see many at a glance (client 24 Dec, after their
 * picture): name, registration, salesperson and days in stage, and one round button for the next
 * follow-up. The button opens the rest: site, both dates and the arrows. Mark lost is on the lead.
 */
export default function CompactLeadCard({
  lead,
  marker,
  columns,
  canMove,
  moving,
  open,
  onToggle,
  onMove,
}: {
  lead: LeadCard;
  marker: BoardMarker | undefined;
  columns: BoardColumn[];
  canMove: boolean;
  moving: boolean;
  open: boolean;
  onToggle: () => void;
  onMove: (stage: string) => void;
}) {
  // The stage before and after this one; a won lead has neither (client 18 Dec).
  const at = columns.findIndex((c) => c.code === lead.stageCode);
  const prev = at > 0 ? columns[at - 1] : undefined;
  const next = at >= 0 && at < columns.length - 1 ? columns[at + 1] : undefined;
  const followUp = followUpState(lead.nextFollowUpAt);
  const owner = lead.assignedUserName ?? "Unassigned";
  const label = lead.open ? followUp.text : "Won";
  return (
    <>
      <div className="lead-tile">
        <div className="lead-tile-text">
          {/* The title link stretches over the whole card, so a click anywhere opens the lead. */}
          <Link
            className="board-card-title"
            to={`/crm/leads/${lead.publicId}`}
            title={lead.customerName}
            draggable={false}
          >
            {lead.customerName}
          </Link>
          <div className="lead-tile-line">
            {lead.vehicleRegistration ? (
              <>
                <span className="reg-plate">{lead.vehicleRegistration}</span>
                <CopyButton
                  text={lead.vehicleRegistration}
                  className="board-copy"
                />
              </>
            ) : (
              <span>No registration</span>
            )}
          </div>
          <div className="lead-tile-line">
            <span
              className={`lead-tile-owner${lead.assignedUserName ? "" : " is-unassigned"}`}
              role="img"
              aria-label={owner}
              title={owner}
            >
              {lead.assignedUserName ? initials(owner) : "?"}
            </span>
            {lead.open ? (
              <DaysInStage lead={lead} />
            ) : (
              <span className="lead-tile-won">Won</span>
            )}
            <span className="lead-tile-source" title={lead.sourceCode}>
              {shortSource(lead.sourceCode)}
            </span>
          </div>
        </div>
        <button
          type="button"
          className={`lead-tile-status is-${lead.open ? followUp.tone : "won"}`}
          draggable={false}
          aria-expanded={open}
          aria-label={`${label}. ${open ? "Hide" : "Show"} details for ${lead.customerName}`}
          title={`${label}. Click to ${open ? "hide" : "show"} details`}
          onClick={onToggle}
        >
          <span aria-hidden="true">
            <Icon
              name={lead.open ? followUp.icon : "check"}
              size={lead.open && followUp.tone === "none" ? 18 : 14}
            />
          </span>
        </button>
      </div>
      {(marker ||
        lead.reservation ||
        (lead.reservedElsewhere?.length ?? 0) > 0) && (
        <div className="board-card-docs">
          <DocMarkers m={marker} />
          <ReservationMarkers
            reservation={lead.reservation}
            elsewhere={lead.reservedElsewhere}
          />
        </div>
      )}
      {open && (
        <div className="lead-tile-more">
          {lead.open && (
            <div className="board-card-meta">
              <InStage lead={lead} />
              <FollowUp at={lead.nextFollowUpAt} />
            </div>
          )}
          <p className="lead-tile-detail">
            {[owner, lead.siteName].filter(Boolean).join(" · ")}
          </p>
          {/* Back and forward one stage; the server decides (EP-LBC-004). */}
          {canMove && (
            <div className="board-card-actions">
              {prev ? (
                <button
                  type="button"
                  className="board-arrow"
                  disabled={moving}
                  aria-label={`Move back to ${prev.label}`}
                  title={`Back to ${prev.label}`}
                  onClick={() => onMove(prev.code)}
                >
                  <Icon name="arrow-left" size={16} />
                </button>
              ) : (
                <span className="board-arrow-spacer" />
              )}
              {next ? (
                <button
                  type="button"
                  className="board-arrow"
                  disabled={moving}
                  aria-label={`Move on to ${next.label}`}
                  title={`On to ${next.label}`}
                  onClick={() => onMove(next.code)}
                >
                  <Icon name="arrow-right" size={16} />
                </button>
              ) : (
                <span className="board-arrow-spacer" />
              )}
            </div>
          )}
        </div>
      )}
    </>
  );
}

/** Days in this stage, short; late and nearly late are said to a screen reader, not only coloured. */
function DaysInStage({ lead }: { lead: LeadCard }) {
  const label =
    lead.ageing === "BREACHED"
      ? "Stage overdue"
      : lead.ageing === "AT_RISK"
        ? "Stage due soon"
        : "In stage";
  const days = `${lead.daysInStage} ${lead.daysInStage === 1 ? "day" : "days"}`;
  return (
    <span
      className={`lead-tile-days is-${lead.ageing.toLowerCase()}`}
      title={`${label}: ${days}`}
    >
      <span className="visually-hidden">{label} </span>
      {days}
    </span>
  );
}
