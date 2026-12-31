import {
  attachmentUrl,
  byDay,
  type ChatMessage,
  type ConversationKind,
} from "@/features/chat/api";
import { formatDayHeading, formatTime } from "@/lib/format";
import { renderMarkup } from "@/lib/rich-text";
import AttachmentList from "@/features/chat/components/AttachmentList";

/**
 * Messages under date separators, oldest first, with sender and time on each (FR-CHAT-003). Shared by
 * a person's own chat and the read-only monitoring panel. Bodies use the ADR-100 markup (bold,
 * italic, underline, lists, links), rendered as React elements, never as HTML.
 */
export default function MessageList({
  messages,
  kind,
  readStatus,
  monitor = false,
  onImageLoad,
}: {
  messages: ChatMessage[];
  kind: ConversationKind;
  /** Show Read / Read by N under the viewer's own messages. */
  readStatus: boolean;
  /** Files are read through the monitoring endpoint. */
  monitor?: boolean;
  onImageLoad?: (() => void) | undefined;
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
                {m.body && (
                  <div className="chat-message-body message-rich">
                    {renderMarkup(m.body)}
                  </div>
                )}
                <AttachmentList
                  files={m.attachments ?? []}
                  urlOf={(id) => attachmentUrl(id, monitor)}
                  onImageLoad={onImageLoad}
                />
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
