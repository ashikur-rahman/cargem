import { api } from "@/lib/api-client";
import type { components } from "@/generated/openapi";

type Schemas = components["schemas"];

/**
 * Sales performance and analytics (EP-CRPT-001…005, ADR-108). The server computes every figure
 * (MET-R-5); this file only fetches and describes them. The response types are the generated ones
 * with the fields the server always sends made required.
 */
type Full<T> = { [K in keyof T]-?: NonNullable<T[K]> };

export type Choice = Full<Schemas["Choice"]>;
export type StageSlice = Full<Omit<Schemas["StageSlice"], "percent">> & { percent?: string };
export type StageBreakdown = { stages: StageSlice[]; total: number };
export type PersonCount = Full<Schemas["PersonCount"]>;
export type Outcomes = Full<Omit<Schemas["Outcomes"], "soldPercent" | "lostPercent">> & {
  soldPercent?: string;
  lostPercent?: string;
};
export type Period = Full<Schemas["Period"]>;
export type Overview = {
  period: Period;
  generatedAt: string;
  workload: { people: PersonCount[]; salespeopleTotal: number; unassigned: number; otherStaff: number };
  stages: StageBreakdown;
  outcomes: Outcomes;
  options: { salespeople: Choice[]; teams: Choice[]; sources: Choice[] };
  /** Why leads were lost in the period, most common first. */
  lostReasons?: { label: string; count: number; percent?: string }[];
  /** Sold and lost in the period by lead source. */
  bySource?: { label: string; sold: number; lost: number }[];
};
export type PersonPipeline = { userId: number; name: string; stages: StageBreakdown; generatedAt: string };
export type ReportLead = Pick<Full<Schemas["ReportLead"]>, "publicId" | "customerName" | "createdAt"> &
  Omit<Schemas["ReportLead"], "publicId" | "customerName" | "createdAt">;
export type ReportLeadPage = {
  data: ReportLead[];
  page: number;
  size: number;
  total: number;
  totalPages: number;
  generatedAt: string;
};
export type MonthlyRow = Full<Omit<Schemas["MonthlyRow"], "team">> & { team?: string };
export type Monthly = {
  year: number;
  month: number;
  period: Period;
  inProgressAt: string;
  rows: MonthlyRow[];
  totals: { assigned: number; won: number; lost: number; inProgress: number };
  generatedAt: string;
};

/** The shared filters, as they live in the URL (AGENTS §7). */
export type ReportFilters = {
  from?: string | undefined;
  to?: string | undefined;
  userId?: string | undefined;
  teamId?: string | undefined;
  source?: string | undefined;
};

/** What a drill-down opens: the metric and anything it needs beyond the shared filters. */
export type Drill = {
  title: string;
  metric: "OPEN" | "UNASSIGNED" | "STAGE" | "SOLD" | "LOST" | "ASSIGNED" | "WON" | "MONTH_LOST" | "WIP";
  stage?: string;
  userId?: string;
  year?: number;
  month?: number;
  /** Section 3 and month figures ignore the period; the slice of filters they use is given here. */
  filters: ReportFilters;
};

export function queryString(values: Record<string, string | number | undefined>): string {
  const q = new URLSearchParams();
  for (const [key, value] of Object.entries(values)) {
    if (value !== undefined && value !== "") q.set(key, String(value));
  }
  const s = q.toString();
  return s ? `?${s}` : "";
}

export const reportsApi = {
  overview: (f: ReportFilters) => api.get<Overview>(`/crm/reports/overview${queryString(f)}`),
  pipeline: (pipelineUserId: string, source?: string) =>
    api.get<PersonPipeline>(`/crm/reports/pipeline${queryString({ pipelineUserId, source })}`),
  slowLeads: (f: ReportFilters, page: number, size = 10) =>
    api.get<ReportLeadPage>(
      `/crm/reports/slow-leads${queryString({ userId: f.userId, teamId: f.teamId, source: f.source, page, size })}`,
    ),
  monthly: (f: ReportFilters, year: number, month: number) =>
    api.get<Monthly>(
      `/crm/reports/monthly${queryString({ year, month, userId: f.userId, teamId: f.teamId, source: f.source })}`,
    ),
  leads: (d: Drill, page: number, size = 20) =>
    api.get<ReportLeadPage>(
      `/crm/reports/leads${queryString({
        ...d.filters,
        metric: d.metric,
        stage: d.stage,
        year: d.year,
        month: d.month,
        ...(d.userId ? { userId: d.userId } : {}),
        page,
        size,
      })}`,
    ),
};

const day = new Intl.DateTimeFormat("en-GB", {
  day: "numeric",
  month: "short",
  year: "numeric",
  timeZone: "UTC",
});

/** "1 Dec 2026 to 31 Dec 2026" for London dates sent as yyyy-mm-dd. */
export function periodText(p: Period): string {
  const from = day.format(new Date(`${p.from}T00:00:00Z`));
  const to = day.format(new Date(`${p.to}T00:00:00Z`));
  return from === to ? from : `${from} to ${to}`;
}

export const MONTHS = [
  "January",
  "February",
  "March",
  "April",
  "May",
  "June",
  "July",
  "August",
  "September",
  "October",
  "November",
  "December",
];

/** How long ago, in whole days and hours: "2 days 4 hours", "5 hours", "under an hour". */
export function elapsedText(iso: string, now = Date.now()): string {
  const hours = Math.floor((now - new Date(iso).getTime()) / 3_600_000);
  if (hours < 1) return "under an hour";
  const days = Math.floor(hours / 24);
  const rest = hours % 24;
  const h = `${rest} hour${rest === 1 ? "" : "s"}`;
  if (days === 0) return h;
  const d = `${days} day${days === 1 ? "" : "s"}`;
  return rest === 0 ? d : `${d} ${h}`;
}

export const ACTION_LABELS: Record<string, string> = {
  MESSAGE: "Message",
  NOTE: "Note",
  STAGE: "Stage moved",
  FOLLOW_UP: "Follow-up done",
};

/** The filters in words, for the screen and for every printout. */
export function filtersText(f: ReportFilters, options: Overview["options"] | undefined): string {
  const parts: string[] = [];
  const name = (list: Choice[] | undefined, id: string | undefined) =>
    list?.find((c) => c.id === id)?.label ?? id;
  parts.push(f.teamId ? `Team: ${name(options?.teams, f.teamId)}` : "All teams");
  parts.push(f.userId ? `Salesperson: ${name(options?.salespeople, f.userId)}` : "All salespeople");
  parts.push(f.source ? `Source: ${name(options?.sources, f.source)}` : "All sources");
  return parts.join(" · ");
}
