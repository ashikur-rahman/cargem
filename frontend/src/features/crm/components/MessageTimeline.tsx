import SendStatusBadge from "@/features/crm/components/SendStatusBadge";
import { CHANNEL_NAMES } from "@/features/crm/inbox";
import type { MessageItem } from "@/features/crm/types";
import { formatDate } from "@/lib/format";
import { renderMarkup } from "@/lib/rich-text";

/** A conversation's messages as bubbles, oldest first: the customer's left, staff's right. */
export default function MessageTimeline({
  messages,
  label,
}: {
  messages: MessageItem[];
  label: string;
}) {
  return (
    // The list scrolls, so it takes keyboard focus to be scrolled without a mouse (WCAG 2.1.1).
    // eslint-disable-next-line jsx-a11y/no-noninteractive-tabindex
    <ol className="timeline" aria-label={label} tabIndex={0}>
      {messages.map((m) => (
        <li
          key={m.id}
          className={`message ${m.direction === "INBOUND" ? "message-inbound" : "message-outbound"}`}
        >
          <div className="message-meta">
            <span className="chip">{CHANNEL_NAMES[m.channel] ?? m.channel}</span>
            <span>{m.direction === "INBOUND" ? "From the customer" : (m.actorName ?? "Staff")}</span>
            <span>· {formatDate(m.occurredAt)}</span>
            {m.channel !== "NOTE" && m.direction === "OUTBOUND" && (
              <SendStatusBadge message={m} />
            )}
          </div>
          {m.subject && <p className="message-subject">{m.subject}</p>}
          {m.channel === "EMAIL" ? (
            <div className="message-body message-rich">{renderMarkup(m.body)}</div>
          ) : (
            <p className="message-body">{m.body}</p>
          )}
        </li>
      ))}
    </ol>
  );
}
