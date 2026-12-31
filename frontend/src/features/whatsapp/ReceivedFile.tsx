import { useState } from "react";
import AttachmentList from "@/features/chat/components/AttachmentList";
import { type WhatsAppMessage, waFileUrl } from "./api";

/**
 * The saved photo, voice note, video or document in a customer's message (EP-WA-012). Sound and video
 * are fetched only when someone presses play.
 */
export default function ReceivedFile({
  message,
  onLoad,
}: {
  message: WhatsAppMessage;
  /** A photo finished loading and changed the message's height. */
  onLoad?: (() => void) | undefined;
}) {
  const [cannotPlay, setCannotPlay] = useState(false);
  const file = message.file;
  if (!file) return null;
  const url = waFileUrl(message.id);
  const kind = file.mimeType?.split("/")[0];
  if ((kind === "audio" || kind === "video") && !cannotPlay) {
    const player = {
      className: "wa-player",
      controls: true,
      preload: "none",
      src: url,
      onError: () => setCannotPlay(true),
    };
    /* eslint-disable jsx-a11y/media-has-caption -- a customer's own recording has no captions */
    return kind === "audio" ? (
      <audio {...player} aria-label="Voice note" />
    ) : (
      <video {...player} aria-label="Video" />
    );
    /* eslint-enable jsx-a11y/media-has-caption */
  }
  return (
    <>
      {cannotPlay && <p className="wa-file-note">This device cannot play it here.</p>}
      <AttachmentList
        files={[
          {
            id: String(message.id),
            fileName: file.name ?? "File",
            sizeBytes: file.sizeBytes ?? 0,
            image: kind === "image",
          },
        ]}
        urlOf={() => url}
        onImageLoad={onLoad}
      />
    </>
  );
}
