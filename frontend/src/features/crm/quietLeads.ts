import { useQuery } from "@tanstack/react-query";
import { api } from "@/lib/api-client";
import type { components } from "@/generated/openapi";

/** EP-LBC-035/036 (ADR-150): an open lead nothing was recorded on for 48 hours or more. */
export type QuietLead = Required<
  Omit<components["schemas"]["QuietLead"], "vehicleRegistration">
> & { vehicleRegistration?: string };

/** The caller's own quiet leads; `enabled` for those who work leads. */
export function useQuietLeads(enabled: boolean) {
  return useQuery({
    queryKey: ["crm", "quiet-leads"],
    queryFn: () => api.get<QuietLead[]>("/crm/quiet-leads"),
    enabled,
    refetchInterval: 5 * 60_000,
  });
}

/** Every quiet lead whose nudges were missed, for those who assign leads. */
export function useMissedNudges(enabled: boolean) {
  return useQuery({
    queryKey: ["crm", "quiet-leads", "missed"],
    queryFn: () => api.get<QuietLead[]>("/crm/quiet-leads/missed"),
    enabled,
    refetchInterval: 5 * 60_000,
  });
}
