import { Link } from "react-router-dom";
import { useWhatsAppUnread } from "@/features/whatsapp/useWhatsApp";
import { type ReactNode, useState } from "react";
import Icon from "@/components/ui/Icon";
import MarkLostDialog from "@/features/crm/components/MarkLostDialog";
import MoveStageDialog from "@/features/crm/components/MoveStageDialog";
import { telLink, whatsAppNumber } from "@/lib/phone";
import type { LeadDetail, LeadOptions } from "@/features/crm/types";

/**
 * Call, WhatsApp, Email and Schedule under the customer's name on a phone (ADR-141). Call and
 * WhatsApp open the phone's own apps; Email opens the lead's email form, so the message is sent from
 * the salesperson's address and kept on the lead. A do-not-contact lead offers none of the three.
 */
export function LeadPhoneActions({
  lead,
  onEmail,
  schedule,
}: {
  lead: LeadDetail;
  /** Absent for someone who may not send. */
  onEmail?: (() => void) | undefined;
  schedule?: ReactNode;
}) {
  const connected = useWhatsAppUnread().data?.connected;
  const phone = lead.doNotContact ? undefined : lead.customerPhone;
  const canEmail = !lead.doNotContact && !!lead.customerEmail && !!onEmail;
  if (!phone && !canEmail && !schedule) return null;
  return (
    <div className="lead-quick" role="group" aria-label="Contact the customer">
      {phone && (
        <a className="lead-quick-item" href={telLink(phone)}>
          <Icon name="phone" size={22} />
          Call
        </a>
      )}
      {phone && connected && (
        <Link className="lead-quick-item" to="?tab=whatsapp" replace>
          <Icon name="message-circle" size={22} />
          WhatsApp
        </Link>
      )}
      {phone && !connected && (
        <a
          className="lead-quick-item"
          href={`https://wa.me/${whatsAppNumber(phone)}`}
          target="_blank"
          rel="noreferrer"
        >
          <Icon name="message-circle" size={22} />
          WhatsApp
        </a>
      )}
      {canEmail && (
        <button type="button" className="lead-quick-item" onClick={onEmail}>
          <Icon name="mail" size={22} />
          Email
        </button>
      )}
      {schedule}
    </div>
  );
}

/** Mark lost and Move stage, always in reach at the foot of an open lead on a phone (ADR-141). */
export function LeadPhoneBar({ lead, options }: { lead: LeadDetail; options: LeadOptions }) {
  const [open, setOpen] = useState<"move" | "lost" | null>(null);
  const customerName = lead.customerName ?? "this lead";
  return (
    <>
      <div className="lead-bar">
        <button type="button" className="button-secondary lead-bar-lost" onClick={() => setOpen("lost")}>
          Mark lost
        </button>
        <button type="button" className="button-primary" onClick={() => setOpen("move")}>
          Move stage
        </button>
      </div>
      {open === "move" && (
        <MoveStageDialog
          lead={{ ...lead, customerName }}
          stages={options.stages}
          onClose={() => setOpen(null)}
        />
      )}
      {open === "lost" && (
        <MarkLostDialog
          lead={{ publicId: lead.publicId, customerName }}
          onClose={() => setOpen(null)}
        />
      )}
    </>
  );
}
