import { type QueryKey, useQueryClient } from "@tanstack/react-query";

/** What became of an email is recorded just after the request. */
const OUTCOME_MS = 1500;

/**
 * For after a step on a lead's documents or finance: reads again what it changes. That is more than the
 * documents themselves. An emailed one is a message of the lead too, and finance makes a lead hot
 * (ADR-149), so its timeline, history and temperature follow at once.
 */
export function useDocumentsRefresh(leadPublicId: string): () => void {
  const queryClient = useQueryClient();
  const read = (queryKey: QueryKey) =>
    void queryClient.invalidateQueries({ queryKey });
  return () => {
    read(["documents"]);
    read(["crm"]);
    window.setTimeout(() => {
      read(["documents"]);
      read(["crm", "lead", leadPublicId, "messages"]);
    }, OUTCOME_MS);
  };
}
