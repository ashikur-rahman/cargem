import ChoiceTiles from "@/components/ui/ChoiceTiles";
import { DEPOSIT_METHODS, type DepositMethod } from "@/features/crm/stageDetails";
import { useCan, P } from "@/lib/permissions";

/**
 * How much a deposit was and how it was paid: asked the same way when it is taken (ADR-145) and when
 * it is corrected (ADR-146). Cash is offered only to those who may enter it, the Sales Manager
 * (ADR-148, user 29 Dec 09:49); the server refuses it from anyone else.
 */
export default function DepositFields({
  typed,
  onTyped,
  method,
  onMethod,
}: {
  typed: string;
  onTyped: (typed: string) => void;
  method: DepositMethod | null;
  onMethod: (method: DepositMethod | null) => void;
}) {
  const entersCash = useCan(P.crmConfigure);
  return (
    <>
      <div className="field">
        <label htmlFor="deposit-amount">Deposit amount</label>
        <span className="money-input">
          <span aria-hidden="true">£</span>
          <input
            id="deposit-amount"
            inputMode="decimal"
            autoComplete="off"
            maxLength={12}
            value={typed}
            placeholder="0.00"
            onChange={(e) => onTyped(e.target.value)}
          />
        </span>
      </div>
      <ChoiceTiles
        legend="How was it paid?"
        name="deposit-method"
        options={
          entersCash
            ? DEPOSIT_METHODS
            : DEPOSIT_METHODS.filter((m) => m.code !== "CASH")
        }
        chosen={method ? [method] : []}
        onChange={([m]) => onMethod(m ?? null)}
      />
      {!entersCash && (
        <p className="text-muted">
          Paid in cash? Ask a Sales Manager to enter it.
        </p>
      )}
    </>
  );
}
