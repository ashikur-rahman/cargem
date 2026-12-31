import { queryOptions, useQueryClient } from "@tanstack/react-query";
import { crmApi } from "@/features/crm/api";
import { useCan, P } from "@/lib/permissions";

/**
 * The lead board's one load, shared by the board, the list, the dashboard and a lead's page. Kept for
 * half an hour after it was last on screen, so coming back to Leads shows the cards at once while a
 * fresh copy is read behind them.
 */
export const boardQuery = (includeHidden = false) =>
  queryOptions({
    queryKey: ["crm", "board", includeHidden],
    queryFn: () => crmApi.board(includeHidden),
    gcTime: 30 * 60_000,
  });

/** Starts reading the board as soon as the pointer or the keyboard reaches Leads in the menu. */
export function usePrefetchBoard() {
  const queryClient = useQueryClient();
  const canViewLeads = useCan(P.crmViewLead);
  return () => {
    if (canViewLeads) void queryClient.prefetchQuery(boardQuery());
  };
}
