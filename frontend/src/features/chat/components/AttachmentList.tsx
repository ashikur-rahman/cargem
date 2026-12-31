import { useState } from "react";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import { formatBytes } from "@/features/chat/compress";

type AttachedFile = { id: string; fileName: string; sizeBytes: number; image: boolean };

/**
 * The files of a message (ADR-131, ADR-161): photos as thumbnails that open larger, PDFs as cards
 * that download. Every file is read through its endpoint, which checks who may see it and records the
 * opening.
 */
export default function AttachmentList({
  files,
  urlOf,
  onImageLoad,
}: {
  files: AttachedFile[];
  urlOf: (id: string) => string;
  /** A thumbnail finished loading and changed the message's height. */
  onImageLoad?: (() => void) | undefined;
}) {
  const [open, setOpen] = useState<AttachedFile | null>(null);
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
                  src={urlOf(f.id)}
                  alt={f.fileName}
                  loading="lazy"
                  onLoad={onImageLoad}
                />
              </button>
            ) : (
              <a
                className="chat-file-card"
                href={urlOf(f.id)}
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
              href={urlOf(open.id)}
              download={open.fileName}
            >
              Download ({formatBytes(open.sizeBytes)})
            </a>
          }
        >
          <img
            className="chat-file-full"
            src={urlOf(open.id)}
            alt={open.fileName}
          />
        </Dialog>
      )}
    </>
  );
}
