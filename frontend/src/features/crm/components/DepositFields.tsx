import ChoiceTiles from "@/components/ui/ChoiceTiles";
import DepositAmount from "@/features/crm/components/DepositAmount";
import type { DepositMethod } from "@/features/crm/stageDetails";
import { useDepositMethods } from "@/features/crm/useDepositMethods";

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
  const { methods, entersCash } = useDepositMethods();
  return (
    <>
      <DepositAmount typed={typed} onTyped={onTyped} />
      <ChoiceTiles
        legend="How was it paid?"
        name="deposit-method"
        options={methods}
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
