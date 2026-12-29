import Icon from "@/components/ui/Icon";

/**
 * Every stage in the board's order, the lead's own ticked; one press moves the lead (ADR-141). The
 * stage's questions and pop-ups follow the press, so nothing is saved by a slip.
 */
export default function StageList({
  stages,
  current,
  disabled = false,
  onChoose,
}: {
  stages: { code: string; label: string }[];
  current: string;
  /** While a move is being saved. */
  disabled?: boolean;
  onChoose: (code: string) => void;
}) {
  return (
    <ul className="option-list">
      {stages.map((s) => {
        const here = s.code === current;
        return (
          <li key={s.code}>
            <button
              type="button"
              className="option-row"
              aria-current={here ? "step" : undefined}
              disabled={here || disabled}
              onClick={() => onChoose(s.code)}
            >
              <span>{s.label}</span>
              {here && <Icon name="check" size={20} />}
            </button>
          </li>
        );
      })}
    </ul>
  );
}
