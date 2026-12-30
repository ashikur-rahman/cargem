import Icon from "@/components/ui/Icon";
import MessageTimeline from "@/features/crm/components/MessageTimeline";
import type { LeadDetail, MessageItem } from "@/features/crm/types";
import { whatsappNumber } from "@/features/documents/customerDocuments";

/**
 * The WhatsApp tab (ADR-158): the lead's WhatsApp messages as a chat. No provider is connected
 * (OD-INT-7), so the tab says first that nothing is sent or received here, and offers WhatsApp itself.
 */
export default function LeadWhatsApp({
  lead,
  messages,
  onWrite,
}: {
  lead: LeadDetail;
  /** The lead's WhatsApp messages, oldest first. */
  messages: MessageItem[];
  /** Absent for someone who may not send, and on a do-not-contact lead. */
  onWrite?: (() => void) | undefined;
}) {
  const number = lead.doNotContact ? null : whatsappNumber(lead.customerPhone);
  return (
    <div className="lw-pane">
      <div className="lw-pane-head">
        <h2>WhatsApp</h2>
        {number && (
          <a
            className="button-secondary lw-link-button"
            href={`https://wa.me/${number}`}
            target="_blank"
            rel="noreferrer"
          >
            <Icon name="link" size={15} /> Open the chat in WhatsApp
          </a>
        )}
        {onWrite && (
          <button type="button" className="button-secondary" onClick={onWrite}>
            Write a message
          </button>
        )}
      </div>
      <p className="notice" role="note">
        <strong>WhatsApp is not connected to Cargem.</strong> Messages here are
        a record for the team: they are not sent from this page, and the
        customer's replies do not arrive here.
      </p>
      {messages.length === 0 ? (
        <p className="text-subtle">No WhatsApp messages recorded yet.</p>
      ) : (
        <MessageTimeline
          messages={messages}
          label="WhatsApp messages, oldest first"
        />
      )}
    </div>
  );
}
