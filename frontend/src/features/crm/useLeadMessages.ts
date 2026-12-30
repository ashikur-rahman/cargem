import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { crmApi } from "@/features/crm/api";

/**
 * A lead's messages and notes, and adding a note. Every part of a page that shows them uses this one
 * query, so they are read once and refresh together.
 */
export function useLeadMessages(leadPublicId: string) {
  const queryClient = useQueryClient();
  const key = ["crm", "lead", leadPublicId, "messages"];
  const query = useQuery({
    queryKey: key,
    queryFn: () => crmApi.messages(leadPublicId),
    // Someone back from another window, where they opened a document as the customer or read their
    // mail, finds what was recorded meanwhile.
    refetchOnWindowFocus: "always",
  });
  function refresh() {
    const again = () => void queryClient.invalidateQueries({ queryKey: key });
    again();
    // The email's outcome is recorded just after the request; read it again shortly.
    window.setTimeout(again, 1500);
  }
  const addNote = useMutation({
    mutationFn: (body: string) =>
      crmApi.addMessage(leadPublicId, { channel: "NOTE", body: body.trim() }),
    onSuccess: refresh,
  });
  return { query, refresh, addNote };
}
