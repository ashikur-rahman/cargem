import type { IconName } from "@/components/ui/Icon";
import type { CustomerChange } from "@/features/crm/api";
import { depositChangeInWords, depositChanges } from "@/features/crm/deposits";
import {
  describeHandOff,
  handOffContext,
  isSystemReason,
  stageStepBy,
} from "@/features/crm/reviews";
import type { LeadDetail } from "@/features/crm/types";
import {
  type Finance,
  FINANCE_STATUS,
  type FinanceHistory,
} from "@/features/documents/customerDocuments";

/**
 * One event in a lead's history. {@code kind} picks the icon and colour; a stage move and a step of the
 * finance application carry what they came from and went to, a corrected deposit what it said and
 * says, and a removed one what it was, drawn as chips.
 */
export type HistoryEvent = {
  at: string;
  kind:
    | "start"
    | "move"
    | "won"
    | "reopen"
    | "assign"
    | "customer"
    | "deposit"
    | "removal"
    | "finance";
  what: string;
  from?: string | undefined;
  to?: string | undefined;
  note?: string | null | undefined;
  /** Who did it: "by Name (Role) · at Site", or the system (ADR-151). Every event says it. */
  by: string;
};

/** How each kind of event is drawn, in the History dialog and on the timeline. */
export const HISTORY_LOOK: Record<
  HistoryEvent["kind"],
  { icon: IconName; tone: string; label: string }
> = {
  start: { icon: "sprout", tone: "success", label: "Lead created" },
  move: { icon: "arrow-right", tone: "accent", label: "Stage changed" },
  won: { icon: "trophy", tone: "success", label: "Won" },
  reopen: { icon: "history", tone: "warning", label: "Reopened" },
  assign: { icon: "user-check", tone: "info", label: "Reassigned" },
  customer: { icon: "pencil", tone: "muted", label: "Customer details" },
  deposit: {
    icon: "badge-pound-sterling",
    tone: "warning",
    label: "Deposit corrected",
  },
  removal: {
    icon: "badge-pound-sterling",
    tone: "warning",
    label: "Deposit removed",
  },
  finance: { icon: "landmark", tone: "info", label: "Finance" },
};

/**
 * Tells what belongs to a lead among the records of its customer. The server gives their documents and
 * their withdrawn finance applications for all their leads together, without saying which lead each is
 * of, so each counts for the lead that was the customer's newest at the time.
 */
export function whileNewest(
  l: Pick<LeadDetail, "createdAt" | "customerEnquiries">,
): (at: string | undefined) => boolean {
  const from = Date.parse(l.createdAt);
  const next = Math.min(
    ...l.customerEnquiries
      .map((e) => Date.parse(e.createdAt))
      .filter((t) => t > from),
  );
  return (at) => !!at && Date.parse(at) >= from && Date.parse(at) < next;
}

/**
 * Every step of a lead's finance. The lead's own card leaves an application out once it is withdrawn;
 * the customer's list keeps it, so nothing that happened disappears (FIN-R-2).
 */
export function financeStepsOf(
  l: Pick<LeadDetail, "createdAt" | "customerEnquiries">,
  current: Finance | undefined,
  ofCustomer: Finance[] = [],
): FinanceHistory[] {
  const ours = whileNewest(l);
  return [
    ...(current?.history ?? []),
    ...ofCustomer
      .filter(
        (f) => f.status === "WITHDRAWN" && ours(f.history.at(-1)?.changedAt),
      )
      .flatMap((f) => f.history),
  ];
}

function financeInWords({ fromStatus, toStatus }: FinanceHistory): string {
  switch (toStatus) {
    case "APPROVED":
      return "Finance approved by the lender";
    case "DECLINED":
      return "Finance declined by the lender";
    case "WITHDRAWN":
      return "Finance application withdrawn";
    default:
      return !fromStatus || fromStatus === "NOT_STARTED"
        ? "Finance application started"
        : "Finance application in progress again";
  }
}

/** Everything that happened to a lead, its finance and its customer's details, newest first. */
export function historyOf(
  l: Pick<LeadDetail, "deposits" | "stageHistory" | "assignments">,
  stageLabel: (code?: string) => string,
  changes: CustomerChange[],
  finance: FinanceHistory[] = [],
): HistoryEvent[] {
  // A stage move is drawn by its kind (user 28 Dec 12:36): won, reopened, or a change of stage.
  // Not "onward" or "back": the stage order changed on 28 Dec (ADR-144), and an older move must not
  // be judged by today's order (CFG-R-18).
  const kindOf = (from?: string | null, to?: string | null): HistoryEvent["kind"] => {
    if (!from) return "start";
    if (to === "WON") return "won";
    if (from === "WON") return "reopen";
    return "move";
  };
  const events: HistoryEvent[] = [
    // What was typed first stays with its move; a correction (ADR-146) or a removal (ADR-162) is a
    // step of its own.
    ...depositChanges(l.deposits).map((c) => ({
      at: c.at,
      kind: c.to ? ("deposit" as const) : ("removal" as const),
      what: depositChangeInWords(c),
      from: c.to && c.from,
      to: c.to ?? c.from,
      note: c.reason,
      by: `by ${c.by ?? "a former user"}`,
    })),
    ...finance.map((f) => ({
      at: f.changedAt,
      kind: "finance" as const,
      what: financeInWords(f),
      from: f.fromStatus && FINANCE_STATUS[f.fromStatus].label,
      to: FINANCE_STATUS[f.toStatus].label,
      note: f.note,
      by: `by ${f.actorName ?? "a former user"}`,
    })),
    ...changes.map((c) => ({
      at: c.at,
      kind: "customer" as const,
      what: `${c.what.charAt(0).toUpperCase()}${c.what.slice(1)}`,
      by: `by ${c.by}`,
    })),
    ...l.stageHistory.map((h) => {
      const kind = kindOf(h.fromStageCode, h.toStageCode);
      return {
        at: h.enteredAt,
        kind,
        what: h.fromStageCode
          ? `Moved from ${stageLabel(h.fromStageCode)} to ${stageLabel(h.toStageCode)}`
          : `Started in ${stageLabel(h.toStageCode)}`,
        from: h.fromStageCode ? stageLabel(h.fromStageCode) : undefined,
        to: stageLabel(h.toStageCode),
        // "created" says nothing the Lead created label does not. What the stage asked for, and the
        // note written about the contact (ADR-145).
        note:
          h.reason === "created" || isSystemReason(h.reason)
            ? undefined
            : [h.reason, h.note].filter(Boolean).join(": "),
        by: stageStepBy(h),
      };
    }),
    ...l.assignments.map((a) => ({
      at: a.assignedAt,
      kind: "assign" as const,
      what: describeHandOff(a),
      // ADR-116: who, in which role, at which site, and why.
      by: handOffContext(a),
    })),
  ];
  return events.sort((x, y) => y.at.localeCompare(x.at));
}
