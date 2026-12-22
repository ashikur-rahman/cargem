import { useQuery } from "@tanstack/react-query";
import Icon, { type IconName } from "@/components/ui/Icon";
import { activitiesApi } from "@/features/crm/activities";
import { crmApi } from "@/features/crm/api";
import { stageIcon } from "@/features/crm/stageIcons";
import type { LeadDetail } from "@/features/crm/types";
import { FINANCE_STATUS, customerDocumentsApi } from "@/features/documents/customerDocuments";

/**
 * The lead at a glance (client 18 Dec): one row of figures under the customer profile. Each opens
 * the part of the page it counts; History opens the history dialog. The counts come from the same
 * queries the cards below use, so nothing is fetched twice.
 */
export default function LeadOverview({
  lead,
  historyCount,
  onHistory,
  showFollowUps,
  reservedCount = 0,
  onReserved,
}: {
  lead: LeadDetail;
  historyCount: number;
  onHistory: () => void;
  showFollowUps: boolean;
  /** Reservations on other leads for this car (ADR-136); a button beside History (client 22 Dec). */
  reservedCount?: number;
  onReserved?: () => void;
}) {
  const messages = useQuery({
    queryKey: ["crm", "lead", lead.publicId, "messages"],
    queryFn: () => crmApi.messages(lead.publicId),
  });
  const followUps = useQuery({
    queryKey: ["crm", "activities", lead.publicId],
    queryFn: () => activitiesApi.forLead(lead.publicId),
    enabled: showFollowUps,
  });
  const documents = useQuery({
    queryKey: ["documents", "lead", lead.publicId],
    queryFn: () => customerDocumentsApi.leadCard(lead.publicId),
  });

  const open = (followUps.data ?? []).filter((a) => a.status === "OPEN");
  const overdue = open.filter((a) => a.overdue).length;
  const finance = documents.data?.finance;

  return (
    <nav className="lead-overview" aria-label="Lead overview">
      <span className="lead-overview-item is-static">
        <Icon name={stageIcon(lead.stageCode)} size={15} />
        <span className="lead-overview-label">{lead.stageLabel}</span>
        {lead.daysInStage != null && (
          <span className="lead-overview-count">
            {lead.daysInStage} {lead.daysInStage === 1 ? "day" : "days"}
          </span>
        )}
      </span>
      <Item icon="message-circle" label="Communication" count={messages.data?.length} target="communication-title" />
      <Item icon="file-text" label="Documents" count={documents.data?.documents.length} target="cd-heading" />
      <Item
        icon="landmark"
        label="Finance"
        value={finance ? FINANCE_STATUS[finance.status].label : undefined}
        target="cd-heading"
      />
      {showFollowUps && (
        <Item
          icon="calendar-check"
          label="Schedule"
          count={followUps.data ? open.length : undefined}
          alert={overdue > 0 ? `${overdue} overdue` : undefined}
          target="followups-title"
        />
      )}
      <Item icon="inbox" label="Sources" count={lead.sourceTouches.length} target="sources-title" />
      <button type="button" className="lead-overview-item" onClick={onHistory}>
        <Icon name="history" size={15} />
        <span className="lead-overview-label">History</span>
        <span className="lead-overview-count">{historyCount}</span>
      </button>
      {reservedCount > 0 && onReserved && (
        <button
          type="button"
          className="lead-overview-item is-warning"
          onClick={onReserved}
        >
          <Icon name="badge-pound-sterling" size={15} />
          <span className="lead-overview-label">Reserved elsewhere</span>
          <span className="lead-overview-count">{reservedCount}</span>
        </button>
      )}
    </nav>
  );
}

function Item({
  icon,
  label,
  count,
  value,
  alert,
  target,
}: {
  icon: IconName;
  label: string;
  count?: number | undefined;
  value?: string | undefined;
  alert?: string | undefined;
  target: string;
}) {
  return (
    <button
      type="button"
      className="lead-overview-item"
      onClick={() => {
        const section = document.getElementById(target)?.closest("section");
        if (!section) return;
        section.scrollIntoView({ behavior: "smooth", block: "start" });
        section.setAttribute("tabindex", "-1");
        section.focus({ preventScroll: true });
      }}
    >
      <Icon name={icon} size={15} />
      <span className="lead-overview-label">{label}</span>
      {count != null && <span className="lead-overview-count">{count}</span>}
      {value && <span className="lead-overview-value">{value}</span>}
      {alert && <span className="lead-overview-alert">{alert}</span>}
    </button>
  );
}
