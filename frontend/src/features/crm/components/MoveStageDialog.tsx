import Dialog from "@/components/ui/Dialog";
import type { MovingLead } from "@/features/crm/components/StageDetailsDialog";
import StageList from "@/features/crm/components/StageList";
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
      <StageList
        stages={stages}
        current={lead.stageCode}
        disabled={!!move.moving}
        onChoose={(code) =>
          move.start(lead, code, { onMoved: onClose, onCancel: onClose })
        }
      />
      {move.error && (
        <p className="form-error" role="alert">
          {move.error}
        </p>
      )}
    </Dialog>
  );
}
