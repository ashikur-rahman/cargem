import Icon from "@/components/ui/Icon";
import MessageTimeline from "@/features/crm/components/MessageTimeline";
import { useWhatsAppChat } from "@/features/whatsapp/useWhatsApp";
import WhatsAppPanel from "@/features/whatsapp/WhatsAppPanel";
import type { LeadDetail, MessageItem } from "@/features/crm/types";
import { whatsappNumber } from "@/features/documents/customerDocuments";
import { P, useCan } from "@/lib/permissions";

/**
 * The WhatsApp tab: the lead's chat with the customer (ADR-161). Until WhatsApp is connected and this
 * customer has no chat, it shows what was recorded by hand, says that nothing is sent or received here,
 * and offers WhatsApp itself (ADR-158).
 */
export default function LeadWhatsApp({
  lead,
  messages,
  onWrite,
  active,
}: {
  lead: LeadDetail;
  /** The lead's WhatsApp messages, oldest first. */
  messages: MessageItem[];
  /** Absent for someone who may not send, and on a do-not-contact lead. */
  onWrite?: (() => void) | undefined;
  /** Whether the tab is the one on show; a hidden chat is not read. */
  active: boolean;
}) {
  const canUse = useCan(P.whatsappUse);
  const chat = useWhatsAppChat(lead.publicId, active);
  if (chat.isLoading) return <p className="text-subtle">Loading the chat…</p>;
  if (chat.data && (chat.data.connected || chat.data.conversationId))
    return <WhatsAppPanel key={lead.publicId} lead={lead} chat={chat.data} />;
  if (chat.isError)
    return (
      <p className="form-error" role="alert">
        {chat.error.message}
      </p>
    );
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
        <strong>
          {canUse
            ? "WhatsApp is not connected to Cargem."
            : "Your role does not open WhatsApp chats."}
        </strong>{" "}
        Messages here are a record for the team: they are not sent from this
        page, and the customer's replies do not arrive here.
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
