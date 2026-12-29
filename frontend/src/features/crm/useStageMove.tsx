import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { crmApi } from "@/features/crm/api";
import StageDetailsDialog, {
  type MovingLead,
} from "@/features/crm/components/StageDetailsDialog";
import { confirmMoveBack } from "@/features/crm/confirmMoveBack";
import { stageAsks } from "@/features/crm/stageDetails";

type Stage = { code: string; label: string };
type After = {
  /** Once the move is saved. */
  onMoved?: () => void;
  /** When the pop-up is closed without moving. */
  onCancel?: () => void;
};

/**
 * Moving a lead, wherever it is done from (ADR-145): the board's arrow, a drag, the lead's page or
 * Move stage on a phone. First the question before a reserved lead goes back (confirmMoveBack), then the pop-up of
 * the stage the lead lands in, if that stage asks for something, then the move. One path, so no
 * place can skip a question. Render `dialog` somewhere on the page.
 */
export function useStageMove(stages: Stage[]) {
  const queryClient = useQueryClient();
  const [asking, setAsking] = useState<
    ({ lead: MovingLead; stage: Stage } & After) | null
  >(null);
  const move = useMutation({
    mutationFn: ({ lead, stage }: { lead: string; stage: string }) =>
      crmApi.moveStage(lead, stage),
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });

  function start(lead: MovingLead, to: string, after: After = {}) {
    const codes = stages.map((s) => s.code);
    if (!confirmMoveBack(lead, to, codes)) return;
    move.reset();
    const stage = stages.find((s) => s.code === to);
    if (stage && stageAsks(to)) {
      setAsking({ lead, stage, ...after });
      return;
    }
    move.mutate(
      { lead: lead.publicId, stage: to },
      { onSuccess: () => after.onMoved?.() },
    );
  }

  return {
    start,
    /** The lead being moved without a pop-up, while the server answers. */
    moving: move.isPending ? move.variables.lead : undefined,
    error: move.isError
      ? move.error instanceof Error
        ? move.error.message
        : "The lead could not be moved."
      : null,
    dialog: asking && (
      <StageDetailsDialog
        key={`${asking.lead.publicId}-${asking.stage.code}`}
        lead={asking.lead}
        stage={asking.stage}
        onClose={() => {
          setAsking(null);
          asking.onCancel?.();
        }}
        onMoved={() => {
          setAsking(null);
          asking.onMoved?.();
        }}
      />
    ),
  };
}
