import { useState } from "react";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import { type Attachment, attachmentUrl } from "@/features/chat/api";
import { formatBytes } from "@/features/chat/compress";

/**
 * The files of a message (ADR-131): photos as thumbnails that open larger, PDFs as cards that
 * download. Every file is read through the chat endpoint, which checks who may see it and records
 * the opening.
 */
export default function AttachmentList({
  files,
  monitor = false,
  onImageLoad,
}: {
  files: Attachment[];
  /** Read through the monitoring endpoint (System Admin). */
  monitor?: boolean;
  /** A thumbnail finished loading and changed the message's height. */
  onImageLoad?: (() => void) | undefined;
}) {
  const [open, setOpen] = useState<Attachment | null>(null);
  if (files.length === 0) return null;
  return (
    <>
      <ul className="chat-files" aria-label="Attachments">
        {files.map((f) => (
          <li key={f.id}>
            {f.image ? (
              <button
                type="button"
                className="chat-file-thumb"
                onClick={() => setOpen(f)}
                aria-label={`Open ${f.fileName}`}
              >
                <img
                  src={attachmentUrl(f.id, monitor)}
                  alt={f.fileName}
                  loading="lazy"
                  onLoad={onImageLoad}
                />
              </button>
            ) : (
              <a
                className="chat-file-card"
                href={attachmentUrl(f.id, monitor)}
                download={f.fileName}
              >
                <Icon name="file-text" size={20} />
                <span className="chat-file-name">{f.fileName}</span>
                <span className="chat-file-size">
                  {formatBytes(f.sizeBytes)}
                </span>
              </a>
            )}
          </li>
        ))}
      </ul>
      {open && (
        <Dialog
          open
          wide
          title={open.fileName}
          onClose={() => setOpen(null)}
          footer={
            <a
              className="button-secondary"
              href={attachmentUrl(open.id, monitor)}
              download={open.fileName}
            >
              Download ({formatBytes(open.sizeBytes)})
            </a>
          }
        >
          <img
            className="chat-file-full"
            src={attachmentUrl(open.id, monitor)}
            alt={open.fileName}
          />
        </Dialog>
      )}
    </>
  );
}
