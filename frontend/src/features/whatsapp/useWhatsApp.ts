import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useCallback } from "react";
import { P, useCan } from "@/lib/permissions";
import { waApi } from "./api";

/** The open chat, and the unread counts everywhere else (ADR-161). */
const CHAT_POLL_MS = 4_000;
const UNREAD_POLL_MS = 15_000;

/** Unread chats and chats waiting for a customer; one query for the menu, the bell and the notice. */
export function useWhatsAppUnread() {
  const canUse = useCan(P.whatsappUse);
  const canView = useCan(P.crmViewLead);
  return useQuery({
    queryKey: ["whatsapp", "unread"],
    queryFn: () => waApi.unread(),
    enabled: canUse && canView,
    refetchInterval: UNREAD_POLL_MS,
  });
}

export function useWhatsAppChat(lead: string, open: boolean) {
  const canUse = useCan(P.whatsappUse);
  return useQuery({
    queryKey: ["whatsapp", "chat", lead],
    queryFn: () => waApi.chat(lead),
    enabled: canUse && open,
    refetchInterval: CHAT_POLL_MS,
  });
}

/** After a chat changed: the chat, the counts, and the lead's own messages and inbox row. */
export function useWhatsAppChanged() {
  const queryClient = useQueryClient();
  return useCallback(
    (lead?: string) => {
      void queryClient.invalidateQueries({ queryKey: ["whatsapp"] });
      void queryClient.invalidateQueries({ queryKey: ["crm", "inbox"] });
      if (lead)
        void queryClient.invalidateQueries({ queryKey: ["crm", "lead", lead, "messages"] });
    },
    [queryClient],
  );
}
