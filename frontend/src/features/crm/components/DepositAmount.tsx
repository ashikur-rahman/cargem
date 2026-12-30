/** An amount of pounds, as people type it. */
export default function DepositAmount({
  label = "Deposit amount",
  typed,
  onTyped,
}: {
  label?: string;
  typed: string;
  onTyped: (typed: string) => void;
}) {
  return (
    <div className="field">
      <label htmlFor="deposit-amount">{label}</label>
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
  );
}
