import DepositAmount from "@/features/crm/components/DepositAmount";
import {
  addAmounts,
  depositAmount,
  type DepositMethod,
} from "@/features/crm/stageDetails";
import { useDepositMethods } from "@/features/crm/useDepositMethods";
import { formatMoney } from "@/lib/format";

/**
 * What the customer pays when the handover is booked, if anything (ADR-159, user 30 Dec 09:34): the
 * amount, how it was received, and what that brings the deposit to.
 */
export default function HandoverDeposit({
  received,
  typed,
  onTyped,
  method,
  onMethod,
}: {
  /** What the lead has paid so far, as a money string. */
  received: string | undefined;
  typed: string;
  onTyped: (typed: string) => void;
  method: DepositMethod | null;
  onMethod: (method: DepositMethod | null) => void;
}) {
  const { methods, entersCash } = useDepositMethods();
  const amount = depositAmount(typed);
  return (
    <>
      <DepositAmount
        label="Deposit amount (optional)"
        typed={typed}
        onTyped={onTyped}
      />
      <div className="field">
        <label htmlFor="deposit-type">Deposit received by</label>
        <select
          id="deposit-type"
          value={method ?? ""}
          onChange={(e) =>
            onMethod(
              methods.find((m) => m.code === e.target.value)?.code ?? null,
            )
          }
        >
          <option value="">Select type</option>
          {methods.map((m) => (
            <option key={m.code} value={m.code}>
              {m.label}
            </option>
          ))}
        </select>
      </div>
      {received && (
        <p className="stage-deposit-total" role="status">
          {formatMoney(received)} received so far
          {amount && (
            <>
              , <strong>{formatMoney(addAmounts(received, amount))}</strong> with
              this
            </>
          )}
          .
        </p>
      )}
      {!entersCash && (
        <p className="text-muted">
          Paid in cash? Ask a Sales Manager to enter it.
        </p>
      )}
    </>
  );
}
