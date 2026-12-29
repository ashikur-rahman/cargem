import Icon from "@/components/ui/Icon";
import type { ComposeChannel } from "@/features/crm/components/ComposeDialog";
import type { LeadDetail } from "@/features/crm/types";
import { useCan, P } from "@/lib/permissions";

/**
 * Log a call and write to the customer, always in reach under the lead's tabs (ADR-158). A
 * do-not-contact lead offers none of them and says why; someone who may not work leads sees nothing.
 */
export default function LeadActionBar({
  lead,
  onCall,
  onCompose,
}: {
  lead: LeadDetail;
  onCall: () => void;
  onCompose: (channel: ComposeChannel) => void;
}) {
  const canWrite = useCan(P.crmManageActivity);
  if (!canWrite) return null;
  if (lead.doNotContact)
    return (
      <div className="lw-actions">
        <p className="notice" role="status">
          This lead is marked do not contact, so calling and sending are
          switched off.
        </p>
      </div>
    );
  return (
    <div className="lw-actions" role="group" aria-label="Log and send">
      <button type="button" className="button-secondary" onClick={onCall}>
        <Icon name="plus" size={16} /> Log a call
      </button>
      <button
        type="button"
        className="button-secondary"
        onClick={() => onCompose("WHATSAPP")}
      >
        <Icon name="message-circle" size={16} className="lw-whatsapp" />
        <Send a="a" what="WhatsApp message" />
      </button>
      <button
        type="button"
        className="button-secondary"
        onClick={() => onCompose("EMAIL")}
      >
        <Icon name="mail" size={16} />
        <Send a="an" what="email" />
      </button>
      <button
        type="button"
        className="button-secondary"
        onClick={() => onCompose("SMS")}
      >
        <Icon name="message-square-text" size={16} />
        <Send a="an" what="SMS" />
      </button>
    </div>
  );
}

/** "Send an email"; a phone shows "Email" to fit two on a line (phone.css). */
function Send({ a, what }: { a: string; what: string }) {
  return (
    <span>
      <span className="lw-verb">Send {a} </span>
      <span className="lw-noun">{what}</span>
    </span>
  );
}
