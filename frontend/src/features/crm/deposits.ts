import {
  type DepositMethod,
  depositAmount,
  depositProblem,
  paidBy,
} from "@/features/crm/stageDetails";
import type { DepositItem, StatusChange } from "@/features/crm/types";
import { formatMoney } from "@/lib/format";

/** "£990 by cash", as the lead's history writes a deposit. */
export function depositInWords(amount: string, method?: string): string {
  return `${formatMoney(amount)} by ${paidBy(method)}`;
}

/** ADR-146: a deposit someone typed in can be corrected; a reservation email's payment cannot. */
export function typedDeposits(deposits: DepositItem[] | undefined): DepositItem[] {
  return (deposits ?? []).filter((d) => !!d.method);
}

/** What is still missing before a correction can be saved, or null. The server asks for the same. */
export function correctionProblem(
  deposit: DepositItem,
  typed: string,
  method: DepositMethod | null,
  reason: string,
): string | null {
  const problem = depositProblem(typed, method);
  if (problem) return problem;
  if (depositAmount(typed) === deposit.amount && method === deposit.method)
    return "Change the amount or how it was paid.";
  return reason.trim() ? null : "Give a reason for the correction.";
}

/** One correction as history shows it: what the deposit said, what it says since, who and why. */
export type CorrectionLine = {
  at: string;
  from: string;
  to: string;
  by: string | undefined;
  reason: string;
};

/** Every correction of a lead's deposits, latest first. */
export function correctionLines(
  deposits: DepositItem[] | undefined,
): CorrectionLine[] {
  return (deposits ?? [])
    .flatMap((d) => d.corrections)
    .map((c) => ({
      at: c.at,
      from: depositInWords(c.oldAmount, c.oldMethod),
      to: depositInWords(c.newAmount, c.newMethod),
      by: c.byName,
      reason: c.reason,
    }))
    .sort((a, b) => b.at.localeCompare(a.at));
}

/**
 * An earlier enquiry's status changes with its deposit corrections among them, each before the first
 * older change, so the order the server gave the changes is kept.
 */
export function withCorrections(
  changes: StatusChange[],
  deposits: DepositItem[] | undefined,
): (
  | { change: StatusChange; correction?: undefined }
  | { change?: undefined; correction: CorrectionLine }
)[] {
  const out: ReturnType<typeof withCorrections> = changes.map((change) => ({
    change,
  }));
  for (const correction of correctionLines(deposits)) {
    const older = out.findIndex(
      (o) => (o.change ?? o.correction).at < correction.at,
    );
    out.splice(older < 0 ? out.length : older, 0, { correction });
  }
  return out;
}
