import { useQuery } from "@tanstack/react-query";
import { useMemo } from "react";
import { api } from "@/lib/api-client";
import type { FinanceStatus, IddStatus } from "./customerDocuments";

/** EP-DOC-031: one board card's IDD and finance state. */
export type BoardMarker = {
  leadPublicId: string;
  idd: IddStatus;
  iddAt?: string;
  finance: FinanceStatus;
  financeAt?: string;
};

/** The markers of every card on the board, in one request, keyed by lead id. */
export function useBoardMarkers(leadIds: string[]): Map<string, BoardMarker> {
  const key = useMemo(() => [...leadIds].sort(), [leadIds]);
  const q = useQuery({
    queryKey: ["documents", "board-markers", key],
    queryFn: () =>
      api.post<BoardMarker[]>("/crm/board/document-markers", {
        leads: key.slice(0, 500),
      }),
    enabled: key.length > 0,
    placeholderData: (prev) => prev,
  });
  return useMemo(
    () => new Map((q.data ?? []).map((m) => [m.leadPublicId, m])),
    [q.data],
  );
}
