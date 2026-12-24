import { useMutation, useQueryClient } from "@tanstack/react-query";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import { crmApi } from "@/features/crm/api";
import { confirmMoveBack } from "@/features/crm/confirmMoveBack";

/**
 * Every stage in one list, for a phone, where a card cannot be dragged (ADR-141). The same command
 * and the same question before a reserved lead goes back as on the board; the server decides.
 */
export default function MoveStageDialog({
  lead,
  stages,
  onClose,
}: {
  lead: {
    publicId: string;
    customerName?: string | undefined;
    stageCode: string;
    reservation?: { amount?: string } | undefined;
  };
  stages: { code: string; label: string }[];
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const move = useMutation({
    mutationFn: (stage: string) => crmApi.moveStage(lead.publicId, stage),
    onSuccess: onClose,
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });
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
                disabled={here || move.isPending}
                onClick={() => {
                  if (
                    confirmMoveBack(
                      lead,
                      s.code,
                      stages.map((x) => x.code),
                    )
                  )
                    move.mutate(s.code);
                }}
              >
                <span>{s.label}</span>
                {here && <Icon name="check" size={20} />}
              </button>
            </li>
          );
        })}
      </ul>
      {move.isError && (
        <p className="form-error" role="alert">
          {move.error instanceof Error ? move.error.message : "The lead could not be moved."}
        </p>
      )}
    </Dialog>
  );
}
