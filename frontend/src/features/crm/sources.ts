import { api } from "@/lib/api-client";
import type { components } from "@/generated/openapi";

type Schemas = components["schemas"];

/** EP-LBC-017 (ADR-107): a lead source and whether it has gone quiet. */
export type SourceHealth = Required<
  Pick<Schemas["SourceHealth"], "code" | "label" | "leadsLast7Days" | "weight">
> & {
  status: "OK" | "QUIET" | "NOT_WATCHED";
  lastAutomaticLeadAt?: string;
  quietAfterHours?: number;
  effectiveHours?: number;
};

export const sourcesApi = {
  health: () => api.get<SourceHealth[]>("/crm/source-health"),
  setWindow: (code: string, quietAfterHours: number | null) =>
    api.put<SourceHealth[]>(`/crm/source-health/${encodeURIComponent(code)}`, { quietAfterHours }),
  /** EP-LBC-019 (ADR-053): the source's weight for automatic assignment, 1 to 5. */
  setWeight: (code: string, weight: number) =>
    api.put<SourceHealth[]>(`/crm/lead-sources/${encodeURIComponent(code)}/weight`, { weight }),
};

/** "3 days" or "20 hours" since an instant, for the warning text. */
export function sinceText(iso: string | undefined, now = Date.now()): string {
  if (!iso) return "never";
  const hours = Math.floor((now - new Date(iso).getTime()) / 3_600_000);
  if (hours < 48) return `${hours} hour${hours === 1 ? "" : "s"} ago`;
  return `${Math.floor(hours / 24)} days ago`;
}
