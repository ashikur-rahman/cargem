import { useQuery } from "@tanstack/react-query";
import { chatApi } from "@/features/chat/api";

/** How often the unread total refreshes outside the chat page (ADR-126). */
export const UNREAD_POLL_MS = 15_000;

/** The unread total for the sidebar badge and the notice (EP-CHAT-014); shared through the query cache. */
export function useChatUnread(enabled: boolean) {
  return useQuery({
    queryKey: ["chat", "unread"],
    queryFn: () => chatApi.unread(),
    enabled,
    refetchInterval: UNREAD_POLL_MS,
  });
}
