import { useQuery } from "@tanstack/react-query";
import { api } from "@/lib/api-client";

/**
 * Management meeting 2026-12-17: the 48-hour review (ADR-118, EP-LBC-021/022) and the customer's
 * assignment history (ADR-116, EP-CUST-007).
 */

/** EP-LBC-021: a lead held 48 hours or more without reaching Reserved / Deposit. */
export type ReviewDueItem = {
  publicId: string;
  name: string;
  vehicleRegistration?: string | null;
  sourceCode: string;
  stageLabel: string;
  assignedUserId: number;
  assignedUserName: string;
  siteName?: string | null;
  heldSince: string;
  hoursHeld: number;
};

/** One hand-off, as EP-LBC-002 and EP-CUST-007 return it. */
export type HandOff = {
  fromUserId?: number | null;
  toUserId?: number | null;
  assignmentType: string;
  reason?: string | null;
  actorUserId?: number | null;
  assignedAt: string;
  fromUserName?: string | null;
  toUserName?: string | null;
  actorName?: string | null;
  actorRole?: string | null;
  siteName?: string | null;
};

export type CustomerHandOff = {
  leadPublicId: string;
  vehicleRegistration?: string | null;
  assignment: HandOff;
};

export const reviewApi = {
  due: () => api.get<ReviewDueItem[]>("/crm/lead-reviews"),
  review: (publicId: string, note?: string) =>
    api.post<void>(`/crm/leads/${publicId}/review`, note ? { note } : {}),
  customerAssignments: (customerPublicId: string) =>
    api.get<CustomerHandOff[]>(`/crm/customers/${customerPublicId}/assignments`),
};

/** "SALES_CONTROLLER,SYSTEM_ADMIN" → "Sales Controller, System Admin". */
export function roleWords(codes?: string | null): string {
  if (!codes) return "";
  return codes
    .split(",")
    .map((code) =>
      code
        .toLowerCase()
        .split("_")
        .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
        .join(" "),
    )
    .join(", ");
}

/** What happened in one hand-off, in a sentence. */
export function describeHandOff(a: HandOff): string {
  if (!a.toUserName && a.toUserId == null) return "Unassigned";
  const to = a.toUserName ?? "a former user";
  switch (a.assignmentType) {
    case "CREATED":
      return `Assigned to ${to}, who took the enquiry`;
    case "ROUND_ROBIN":
      return `Assigned automatically to ${to}`;
    case "REASSIGN":
      return `Reassigned to ${to}${a.fromUserName ? ` from ${a.fromUserName}` : ""}`;
    default:
      return `Assigned to ${to}`;
  }
}

/** Who did it, in which role, at which site: the parts that were recorded. */
export function handOffContext(a: HandOff): string {
  const by =
    a.assignmentType === "ROUND_ROBIN"
      ? "by automatic assignment"
      : a.actorName
        ? `by ${a.actorName}${a.actorRole ? ` (${roleWords(a.actorRole)})` : ""}`
        : "";
  return [by, a.siteName ? `at ${a.siteName}` : "", a.reason ? `“${a.reason}”` : ""]
    .filter(Boolean)
    .join(" · ");
}

export const REVIEW_KEY = ["crm", "lead-reviews"] as const;

/** EP-LBC-021, for those who assign leads only; others never ask. */
export function useReviewDue(enabled: boolean) {
  return useQuery({
    queryKey: REVIEW_KEY,
    queryFn: () => reviewApi.due(),
    enabled,
    refetchInterval: 5 * 60_000,
  });
}
