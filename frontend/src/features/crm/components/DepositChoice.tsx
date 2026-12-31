import { depositInWords } from "@/features/crm/deposits";
import type { DepositItem } from "@/features/crm/types";
import { formatDate } from "@/lib/format";

/** Which of a lead's deposits is changed, when it has several; the latest is first. */
export default function DepositChoice({
  deposits,
  chosen,
  onChoose,
}: {
  deposits: DepositItem[];
  chosen: DepositItem;
  onChoose: (id: number) => void;
}) {
  if (deposits.length < 2) return null;
  return (
    <div className="field">
      <label htmlFor="deposit-which">Which deposit</label>
      <select
        id="deposit-which"
        value={chosen.id}
        onChange={(e) => onChoose(Number(e.target.value))}
      >
        {deposits.map((d) => (
          <option key={d.id} value={d.id}>
            {depositInWords(d.amount, d.method)}, {formatDate(d.reservedAt)}
          </option>
        ))}
      </select>
    </div>
  );
}
