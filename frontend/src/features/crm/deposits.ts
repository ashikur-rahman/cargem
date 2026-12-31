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

/** What was paid on a lead: its deposits without the ones a manager removed (ADR-162). */
export function countedDeposits(
  deposits: DepositItem[] | undefined,
): DepositItem[] {
  return (deposits ?? []).filter((d) => !d.removed);
}

/** ADR-146: a deposit someone typed in can be corrected; a reservation email's payment cannot. */
export function typedDeposits(deposits: DepositItem[] | undefined): DepositItem[] {
  return countedDeposits(deposits).filter((d) => !!d.method);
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

/**
 * One correction or removal as history shows it: what the deposit said, what it says since (nothing
 * once it was removed), who and why.
 */
export type DepositChange = {
  at: string;
  from: string;
  to: string | undefined;
  by: string | undefined;
  reason: string;
};

/** Every correction and removal of a lead's deposits, latest first. */
export function depositChanges(
  deposits: DepositItem[] | undefined,
): DepositChange[] {
  return (deposits ?? [])
    .flatMap((d) => [
      ...d.corrections.map((c) => ({
        at: c.at,
        from: depositInWords(c.oldAmount, c.oldMethod),
        to: depositInWords(c.newAmount, c.newMethod),
        by: c.byName,
        reason: c.reason,
      })),
      ...(d.removed
        ? [
            {
              at: d.removed.at,
              from: depositInWords(d.amount, d.method),
              to: undefined,
              by: d.removed.byName,
              reason: d.removed.reason,
            },
          ]
        : []),
    ])
    .sort((a, b) => b.at.localeCompare(a.at));
}

/** "Deposit corrected: £990 by cash to £99 by cash", or "Deposit removed: £99 by cash". */
export function depositChangeInWords({ from, to }: DepositChange): string {
  return to
    ? `Deposit corrected: ${from} to ${to}`
    : `Deposit removed: ${from}`;
}

/**
 * An earlier enquiry's status changes with the changes of its deposits among them, each before the
 * first older change, so the order the server gave the changes is kept.
 */
export function withDepositChanges(
  changes: StatusChange[],
  deposits: DepositItem[] | undefined,
): (
  | { change: StatusChange; deposit?: undefined }
  | { change?: undefined; deposit: DepositChange }
)[] {
  const out: ReturnType<typeof withDepositChanges> = changes.map((change) => ({
    change,
  }));
  for (const deposit of depositChanges(deposits)) {
    const older = out.findIndex(
      (o) => (o.change ?? o.deposit).at < deposit.at,
    );
    out.splice(older < 0 ? out.length : older, 0, { deposit });
  }
  return out;
}
