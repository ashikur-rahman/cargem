import { useEffect, useRef, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { useChatUnread } from "@/features/chat/unread";

/**
 * A short notice when new chat messages arrive while the person is elsewhere (FR-CHAT-012). It shows
 * once per rise in the unread total, never for messages already read, and hides by itself.
 */
export default function ChatNotice({ enabled }: { enabled: boolean }) {
  const unread = useChatUnread(enabled);
  const location = useLocation();
  const previous = useRef<number | null>(null);
  const [shown, setShown] = useState(0);
  const total = unread.data?.total ?? 0;

  useEffect(() => {
    if (!unread.data) return;
    const before = previous.current;
    previous.current = total;
    if (
      before !== null &&
      total > before &&
      !location.pathname.startsWith("/chat")
    ) {
      setShown(total);
      const t = window.setTimeout(() => setShown(0), 8_000);
      return () => window.clearTimeout(t);
    }
    if (total === 0) setShown(0);
    return undefined;
  }, [total, unread.data, location.pathname]);

  if (!shown) return null;
  return (
    <div className="chat-toast" role="status">
      <span>
        {shown === 1
          ? "You have a new chat message."
          : `You have ${shown} unread chat messages.`}
      </span>
      <Link
        to="/chat?filter=UNREAD"
        className="button-secondary"
        onClick={() => setShown(0)}
      >
        Open chat
      </Link>
      <button
        type="button"
        className="button-ghost"
        aria-label="Dismiss"
        onClick={() => setShown(0)}
      >
        ×
      </button>
    </div>
  );
}
