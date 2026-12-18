import Icon from "@/components/ui/Icon";
import { formatBytes } from "@/features/chat/compress";
import type { PendingFile } from "@/features/chat/pending";

/** The files waiting to be sent, each with its size before and after compression. */
export default function PendingFiles({
  items,
  onRemove,
}: {
  items: PendingFile[];
  onRemove: (key: string) => void;
}) {
  if (items.length === 0) return null;
  return (
    <ul className="chat-pending" aria-label="Files to send">
      {items.map((i) => (
        <li key={i.key} className="chat-pending-item">
          {i.preview ? (
            <img src={i.preview} alt="" className="chat-pending-thumb" />
          ) : (
            <span className="chat-pending-icon" aria-hidden="true">
              <Icon name="file-text" size={18} />
            </span>
          )}
          <span className="chat-pending-text">
            <span className="chat-pending-name">{i.name}</span>
            <span className="chat-pending-size">
              {i.file === null
                ? "Compressing…"
                : i.file.size < i.originalSize
                  ? `${formatBytes(i.originalSize)} → ${formatBytes(i.file.size)}`
                  : formatBytes(i.file.size)}
            </span>
          </span>
          <button
            type="button"
            className="chat-pending-remove"
            aria-label={`Remove ${i.name}`}
            onClick={() => onRemove(i.key)}
          >
            <Icon name="x" size={14} />
          </button>
        </li>
      ))}
    </ul>
  );
}
