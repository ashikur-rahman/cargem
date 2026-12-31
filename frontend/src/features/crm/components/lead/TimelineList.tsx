import { useState } from "react";
import Dialog from "@/components/ui/Dialog";
import Icon, { type IconName } from "@/components/ui/Icon";
import LongText from "@/components/ui/LongText";
import { RegPlate } from "@/features/crm/components/LeadTags";
import SendStatusBadge from "@/features/crm/components/SendStatusBadge";
import type { TimelineEntry, TimelineLine } from "@/features/crm/leadTimeline";
import type { MessageItem } from "@/features/crm/types";
import { formatDate } from "@/lib/format";
import { markupToText, renderMarkup } from "@/lib/rich-text";

const MESSAGE_ICONS: Record<MessageItem["channel"], IconName> = {
  EMAIL: "mail",
  WHATSAPP: "message-circle",
  SMS: "message-square-text",
  PHONE_NOTE: "phone",
  PORTAL: "globe",
  NOTE: "file-text",
};

const MESSAGE_NAMES: Record<MessageItem["channel"], string> = {
  EMAIL: "Email",
  WHATSAPP: "WhatsApp message",
  SMS: "SMS",
  PHONE_NOTE: "Phone note",
  PORTAL: "Marketplace message",
  NOTE: "Note",
};

/** "Email sent", "Email from the customer", "WhatsApp message recorded", "Note". */
function titleOf(m: MessageItem): string {
  const name = MESSAGE_NAMES[m.channel];
  // An inbound note is written by the server: the customer opened, signed or sent a document
  // (IDD-R-12), or the marketplace updated the lead (ADR-132). Its text says which.
  if (m.channel === "NOTE") return m.direction === "INBOUND" ? "Automatic note" : name;
  if (m.direction === "INBOUND") return `${name} from the customer`;
  switch (m.sendStatus) {
    case "SENT":
      return `${name} sent`;
    case "FAILED":
      return `${name} not sent`;
    case "DELIVERED":
      return `${name} delivered`;
    case "READ":
      return `${name} read by the customer`;
    case "UNCONFIRMED":
      return `${name} not confirmed`;
    case "ACCEPTED":
    case "QUEUED":
      return `${name} being sent`;
    default:
      return `${name} recorded`;
  }
}

/**
 * A lead's timeline (ADR-158): one line for each thing that happened and a card for each message,
 * joined by a thin line. An email is cut after a few lines with "View email" and "Reply" under it;
 * `full` shows everything in place, for an earlier enquiry's dialog.
 */
export default function TimelineList({
  entries,
  label,
  full = false,
  onReply,
}: {
  entries: TimelineEntry[];
  label: string;
  full?: boolean;
  /** Absent for someone who may not send, and on a do-not-contact lead. */
  onReply?: ((message: MessageItem) => void) | undefined;
}) {
  const [viewing, setViewing] = useState<MessageItem | null>(null);
  return (
    <>
      <ol className="ltl" aria-label={label}>
        {entries.map((e) =>
          e.message ? (
            <MessageCard
              key={e.key}
              message={e.message}
              sentAs={e.sentAs}
              full={full}
              onView={() => setViewing(e.message)}
              onReply={onReply}
            />
          ) : (
            <EventLine key={e.key} at={e.at} line={e.line} />
          ),
        )}
      </ol>
      {viewing && (
        <EmailDialog
          message={viewing}
          onClose={() => setViewing(null)}
          onReply={
            onReply &&
            (() => {
              setViewing(null);
              onReply(viewing);
            })
          }
        />
      )}
    </>
  );
}

/** Who and when, in small print; on a phone on a line of its own. */
function About({ by, at }: { by?: string | undefined; at: string }) {
  return (
    <span className="ltl-about">
      {by && <span className="ltl-meta">{by}</span>}
      <time className="ltl-meta" dateTime={at}>
        {formatDate(at)}
      </time>
    </span>
  );
}

function EventLine({ at, line }: { at: string; line: TimelineLine }) {
  return (
    <li className="ltl-item">
      <span className="ltl-dot" aria-hidden="true">
        <Icon name={line.icon} size={15} />
      </span>
      <div className="ltl-line">
        <p>
          <span className="ltl-what">{line.what}</span>
          {line.registration && (
            <RegPlate vrm={line.registration} copy={false} />
          )}
          <About by={line.by} at={at} />
        </p>
        {line.note && <p className="ltl-note">{line.note}</p>}
      </div>
    </li>
  );
}

function MessageCard({
  message: m,
  sentAs,
  full,
  onView,
  onReply,
}: {
  message: MessageItem;
  /** The document or template it was sent from. */
  sentAs?: string | undefined;
  full: boolean;
  onView: () => void;
  onReply?: ((message: MessageItem) => void) | undefined;
}) {
  const isEmail = m.channel === "EMAIL";
  return (
    <li className="ltl-item">
      <span
        className={`ltl-dot is-${m.channel === "NOTE" ? "note" : "message"}`}
        aria-hidden="true"
      >
        <Icon name={MESSAGE_ICONS[m.channel]} size={15} />
      </span>
      <div className="ltl-card">
        <div className="ltl-card-body">
          <p className="ltl-card-head">
            <span className="ltl-card-title">
              <strong>{titleOf(m)}</strong>
              {sentAs && (
                <span className="badge badge-wrap badge-muted">{sentAs}</span>
              )}
            </span>
            <About
              by={
                m.direction === "OUTBOUND" ? (m.actorName ?? "Staff") : undefined
              }
              at={m.occurredAt}
            />
          </p>
          {/* The title says that it was not sent; this says why. */}
          {m.sendStatus === "FAILED" && (
            <p className="ltl-failed">
              <SendStatusBadge message={m} />
            </p>
          )}
          {m.subject && <p className="ltl-subject">{m.subject}</p>}
          {!isEmail ? (
            <LongText text={m.body} className="ltl-text" whole={full} />
          ) : full ? (
            <div className="ltl-text message-rich">{renderMarkup(m.body)}</div>
          ) : (
            <p className="ltl-text ltl-extract">{markupToText(m.body)}</p>
          )}
        </div>
        {isEmail && !full && (
          <div className="ltl-card-foot">
            <button type="button" onClick={onView}>
              View email
              <span className="visually-hidden">: {m.subject}</span>
            </button>
            {onReply && (
              <button type="button" onClick={() => onReply(m)}>
                Reply
                <span className="visually-hidden"> to {m.subject}</span>
              </button>
            )}
          </div>
        )}
      </div>
    </li>
  );
}

function EmailDialog({
  message: m,
  onClose,
  onReply,
}: {
  message: MessageItem;
  onClose: () => void;
  onReply?: (() => void) | undefined;
}) {
  return (
    <Dialog
      open
      title={m.subject || "Email"}
      onClose={onClose}
      footer={
        onReply && (
          <button type="button" className="button-primary" onClick={onReply}>
            Reply
          </button>
        )
      }
    >
      <p className="ltl-card-head">
        <span className="ltl-card-title">
          <span className="text-muted">
            {m.direction === "INBOUND" ? "From the customer" : (m.actorName ?? "Staff")}
            {" · "}
            {formatDate(m.occurredAt)}
          </span>
          {m.direction === "OUTBOUND" && <SendStatusBadge message={m} />}
        </span>
      </p>
      <div className="message-body message-rich">{renderMarkup(m.body)}</div>
    </Dialog>
  );
}
