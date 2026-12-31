import { useLocation } from "react-router-dom";
import RiseNotice from "@/components/layout/RiseNotice";
import { useChatUnread } from "@/features/chat/unread";

/** A short notice when new chat messages arrive while the person is elsewhere (FR-CHAT-012). */
export default function ChatNotice({ enabled }: { enabled: boolean }) {
  const unread = useChatUnread(enabled);
  const { pathname } = useLocation();
  return (
    <RiseNotice
      total={unread.data?.total}
      quiet={pathname.startsWith("/chat")}
      text={(n) =>
        n === 1 ? "You have a new chat message." : `You have ${n} unread chat messages.`
      }
      to="/chat?filter=UNREAD"
      action="Open chat"
    />
  );
}
