import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import type { MovingLead } from "@/features/crm/components/StageDetailsDialog";
import { useStageMove } from "@/features/crm/useStageMove";

/**
 * Every stage in one list, for a phone, where a card cannot be dragged (ADR-141). The same command,
 * the same questions and the same pop-ups as on the board (ADR-145); the server decides.
 */
export default function MoveStageDialog({
  lead,
  stages,
  onClose,
}: {
  lead: MovingLead & { stageCode: string };
  stages: { code: string; label: string }[];
  onClose: () => void;
}) {
  const move = useStageMove(stages);
  // The stage's own pop-up takes the list's place.
  if (move.dialog) return move.dialog;
  return (
    <Dialog
      open
      title={lead.customerName ? `Move ${lead.customerName}` : "Move stage"}
      onClose={onClose}
    >
      <ul className="option-list">
        {stages.map((s) => {
          const here = s.code === lead.stageCode;
          return (
            <li key={s.code}>
              <button
                type="button"
                className="option-row"
                aria-current={here ? "step" : undefined}
                disabled={here || !!move.moving}
                onClick={() =>
                  move.start(lead, s.code, {
                    onMoved: onClose,
                    onCancel: onClose,
                  })
                }
              >
                <span>{s.label}</span>
                {here && <Icon name="check" size={20} />}
              </button>
            </li>
          );
        })}
      </ul>
      {move.error && (
        <p className="form-error" role="alert">
          {move.error}
        </p>
      )}
    </Dialog>
  );
}
