import {
  byDay,
  type ChatMessage,
  type ConversationKind,
} from "@/features/chat/api";
import { formatDayHeading, formatTime } from "@/lib/format";

/**
 * Messages under date separators, oldest first, with sender and time on each (FR-CHAT-003). Shared by
 * a person's own chat and the read-only monitoring panel. Text is rendered as text, never as HTML.
 */
export default function MessageList({
  messages,
  kind,
  readStatus,
}: {
  messages: ChatMessage[];
  kind: ConversationKind;
  /** Show Read / Read by N under the viewer's own messages. */
  readStatus: boolean;
}) {
  return (
    <ol className="chat-messages" aria-label="Messages, oldest first">
      {byDay(messages).map((group) => (
        <li key={group.day} className="chat-day">
          <p className="chat-day-label">
            <span>{formatDayHeading(group.day)}</span>
          </p>
          <ol className="chat-day-messages">
            {group.messages.map((m) => (
              <li
                key={m.id}
                className={`chat-message${m.mine ? " is-mine" : ""}`}
              >
                <div className="chat-message-meta">
                  <span className="chat-message-sender">
                    {m.mine ? "You" : m.senderName}
                  </span>
                  <time dateTime={m.sentAt}>{formatTime(m.sentAt)}</time>
                </div>
                <p className="chat-message-body">{m.body}</p>
                {readStatus && m.mine && (
                  <span className="chat-message-read">
                    {kind === "PRIVATE"
                      ? m.readBy > 0
                        ? "Read"
                        : "Delivered"
                      : m.readBy > 0
                        ? `Read by ${m.readBy}`
                        : "Delivered"}
                  </span>
                )}
              </li>
            ))}
          </ol>
        </li>
      ))}
    </ol>
  );
}
