import { useQuery } from "@tanstack/react-query";
import { crmApi } from "@/features/crm/api";

/** How long the order of the leads on the board is good enough to go to the next one. */
const FRESH_MS = 5 * 60_000;

/**
 * The lead board for a page that only needs its order or a lead's site: the copy Leads or the dashboard
 * already read, or one read when there is none or it is old. Unlike on the board itself, saving
 * something on the lead does not read every open lead again.
 */
export function useBoardOnce(ready: boolean) {
  return useQuery({
    // The same key as the board, so the pages share one copy.
    queryKey: ["crm", "board", false],
    queryFn: () => crmApi.board(),
    enabled: ({ state }) =>
      ready &&
      (state.data === undefined || Date.now() - state.dataUpdatedAt > FRESH_MS),
  });
}
