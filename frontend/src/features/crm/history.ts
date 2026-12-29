import type { IconName } from "@/components/ui/Icon";
import type { CustomerChange } from "@/features/crm/api";
import { correctionLines } from "@/features/crm/deposits";
import {
  describeHandOff,
  handOffContext,
  isSystemReason,
  stageStepBy,
} from "@/features/crm/reviews";
import type { LeadDetail } from "@/features/crm/types";

/**
 * One event in a lead's history. {@code kind} picks the icon and colour; a stage move carries the
 * stage it came from and went to, and a corrected deposit what it said and says, drawn as chips.
 */
export type HistoryEvent = {
  at: string;
  kind:
    "start" | "move" | "won" | "reopen" | "assign" | "customer" | "deposit";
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
};

/** Everything that happened to a lead and its customer's details, newest first. */
export function historyOf(
  l: Pick<LeadDetail, "deposits" | "stageHistory" | "assignments">,
  stageLabel: (code?: string) => string,
  changes: CustomerChange[],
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
    // ADR-146: what was typed first stays with its move; the correction is a step of its own.
    ...correctionLines(l.deposits).map((c) => ({
      at: c.at,
      kind: "deposit" as const,
      what: `Deposit corrected from ${c.from} to ${c.to}`,
      from: c.from,
      to: c.to,
      note: c.reason,
      by: `by ${c.by ?? "a former user"}`,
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
