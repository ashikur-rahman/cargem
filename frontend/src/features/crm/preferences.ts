import { useQuery } from "@tanstack/react-query";
import { crmApi } from "@/features/crm/api";

/** The caller's default Leads view (ADR-105). Shared by the switch and the Leads page. */
export function useLeadPreferences() {
  return useQuery({
    queryKey: ["crm", "preferences"],
    queryFn: () => crmApi.preferences(),
    staleTime: 60_000,
  });
}
