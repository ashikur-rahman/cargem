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

/** The server takes this many leads in one request; a longer board asks more than once. */
const PER_REQUEST = 500;

/** The markers of every card on the board, keyed by lead id. */
export function useBoardMarkers(leadIds: string[]): Map<string, BoardMarker> {
  const key = useMemo(() => [...leadIds].sort(), [leadIds]);
  const q = useQuery({
    queryKey: ["documents", "board-markers", key],
    queryFn: async () => {
      const parts: string[][] = [];
      for (let i = 0; i < key.length; i += PER_REQUEST)
        parts.push(key.slice(i, i + PER_REQUEST));
      const markers = await Promise.all(
        parts.map((leads) =>
          api.post<BoardMarker[]>("/crm/board/document-markers", { leads }),
        ),
      );
      return markers.flat();
    },
    enabled: key.length > 0,
    placeholderData: (prev) => prev,
  });
  return useMemo(
    () => new Map((q.data ?? []).map((m) => [m.leadPublicId, m])),
    [q.data],
  );
}
