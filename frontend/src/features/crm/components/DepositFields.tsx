import ChoiceTiles from "@/components/ui/ChoiceTiles";
import { DEPOSIT_METHODS, type DepositMethod } from "@/features/crm/stageDetails";

/**
 * How much a deposit was and how it was paid: asked the same way when it is taken (ADR-145) and when
 * it is corrected (ADR-146).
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
        options={DEPOSIT_METHODS}
        chosen={method ? [method] : []}
        onChange={([m]) => onMethod(m ?? null)}
      />
    </>
  );
}
