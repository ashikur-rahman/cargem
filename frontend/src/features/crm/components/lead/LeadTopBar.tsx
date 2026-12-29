import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import Icon from "@/components/ui/Icon";
import AskAi from "@/features/crm/components/lead/AskAi";
import LeadOwnerMenu from "@/features/crm/components/lead/LeadOwnerMenu";
import LeadStatusMenu from "@/features/crm/components/lead/LeadStatusMenu";
import { LeadPhoneActions } from "@/features/crm/components/LeadPhone";
import ScheduleButton from "@/features/crm/components/ScheduleButton";
import type { ScheduleTarget } from "@/features/crm/components/ScheduleDialog";
import TemperatureMark from "@/features/crm/components/TemperatureMark";
import type { LeadDetail, LeadOptions } from "@/features/crm/types";
import { useCan, P } from "@/lib/permissions";
import { telLink } from "@/lib/phone";
import { useNarrow } from "@/lib/useNarrow";

/**
 * The top of the lead page in one line (ADR-158, the user's reference of 29 Dec): the way back and the
 * customer's name; the lead's stage, temperature and salesperson as pills that open to change them;
 * then the next lead and the quick actions. A phone has the big contact buttons instead (ADR-141).
 */
export default function LeadTopBar({
  lead: l,
  options,
  back,
  next,
  target,
  onCall,
  onEmail,
}: {
  lead: LeadDetail;
  options?: LeadOptions | undefined;
  /** The list this lead was opened from, with its filters. */
  back: string;
  /** Previous and next lead, when there is a list. */
  next?: ReactNode;
  target: ScheduleTarget;
  onCall: () => void;
  onEmail: () => void;
}) {
  const canFollowUp = useCan(P.crmManageActivity);
  const narrow = useNarrow();
  const isOpen = !l.wonAt && !l.lostAt;
  const phone = l.doNotContact ? undefined : l.customerPhone;
  // Leads goes to a person's own default view unless the link says that the list was chosen (ADR-105).
  const chosen = back === "/crm/leads" ? undefined : { chosen: true };

  return (
    <header className="page-header lw-bar">
      <div className="lw-who">
        <Link className="back-link" to={back} state={chosen}>
          <Icon name="arrow-left" size={18} />
          <span className="visually-hidden">Back to leads</span>
        </Link>
        <Link className="lw-crumb" to={back} state={chosen}>
          Leads
        </Link>
        <span className="lw-crumb" aria-hidden="true">
          /
        </span>
        <h1 title={l.customerName}>{l.customerName}</h1>
      </div>
      <div className="header-actions lw-pills">
        <LeadStatusMenu lead={l} options={options} />
        {isOpen && <TemperatureMark lead={l} labelled />}
        <LeadOwnerMenu lead={l} options={options} />
      </div>
      <div className="lw-right">
        {next}
        {!narrow && (
          <div className="lw-quick" role="group" aria-label="Quick actions">
            {phone && (
              <a
                className="icon-button lw-dial"
                href={telLink(phone)}
                aria-label={`Dial ${phone}`}
                title={`Dial ${phone} with this device`}
              >
                <Icon name="phone" size={17} />
              </a>
            )}
            {phone && canFollowUp && (
              <button type="button" className="button-secondary" onClick={onCall}>
                Call
              </button>
            )}
            {/* Also on a won or lost lead: a handover comes after the sale. */}
            {canFollowUp && <ScheduleButton target={target} />}
            <AskAi />
          </div>
        )}
      </div>
      {narrow && (
        <LeadPhoneActions
          lead={l}
          onEmail={canFollowUp ? onEmail : undefined}
          schedule={
            canFollowUp ? (
              <ScheduleButton target={target} className="lead-quick-item" />
            ) : undefined
          }
        />
      )}
    </header>
  );
}
