import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import Dialog from "@/components/ui/Dialog";
import { crmApi, type RemoveDepositBody } from "@/features/crm/api";
import DepositChoice from "@/features/crm/components/DepositChoice";
import StageForm from "@/features/crm/components/StageForm";
import { depositInWords } from "@/features/crm/deposits";
import type { DepositItem } from "@/features/crm/types";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";

const FORM = "remove-deposit";

/**
 * Takes a deposit off the lead (ADR-162, user 31 Dec 10:26): one recorded by mistake, counted twice
 * or paid back, always with a reason. It no longer counts and stays in the lead's history.
 */
export default function RemoveDepositDialog({
  leadPublicId,
  deposits,
  onClose,
}: {
  leadPublicId: string;
  /** The lead's deposits that count, latest first; at least one. */
  deposits: DepositItem[];
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const [chosen, setChosen] = useState<number | null>(null);
  const [reason, setReason] = useState("");
  const [tried, setTried] = useState(false);
  const deposit = deposits.find((d) => d.id === chosen) ?? deposits[0];
  const remove = useMutation({
    mutationFn: ({ id, body }: { id: number; body: RemoveDepositBody }) =>
      crmApi.removeDeposit(leadPublicId, id, body),
    onSuccess: onClose,
    // Also after a refusal: a colleague may have changed it, and this then shows what it says.
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });
  if (!deposit) return null;

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setTried(true);
    if (!deposit || !reason.trim()) return;
    remove.mutate({
      id: deposit.id,
      body: { reason: reason.trim(), version: deposit.version },
    });
  }

  return (
    <Dialog
      open
      title="Remove deposit"
      onClose={onClose}
      footer={
        <div className="dialog-actions">
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
          <button
            type="submit"
            form={FORM}
            className="button-danger"
            disabled={remove.isPending}
          >
            {remove.isPending ? "Removing…" : "Remove deposit"}
          </button>
        </div>
      }
    >
      <DepositChoice
        deposits={deposits}
        chosen={deposit}
        onChoose={(id) => {
          setChosen(id);
          remove.reset();
        }}
      />
      <StageForm
        id={FORM}
        problem={
          tried && !reason.trim() ? "Give a reason for removing it." : null
        }
        onSubmit={onSubmit}
      >
        <p className="text-muted">
          <strong>{depositInWords(deposit.amount, deposit.method)}</strong>
          {deposit.recordedByName ? `, typed by ${deposit.recordedByName}` : ""}{" "}
          on {formatDate(deposit.reservedAt)}, will no longer count as paid. The
          lead stays in its stage, and what was removed, by whom and why stays in
          its history.
        </p>
        <div className="field">
          <label htmlFor="removal-reason">Reason for removing it</label>
          <input
            id="removal-reason"
            autoComplete="off"
            maxLength={500}
            value={reason}
            placeholder="Such as: the same £99 was recorded twice"
            onChange={(e) => setReason(e.target.value)}
          />
        </div>
      </StageForm>
      {remove.isError && (
        <p className="form-error" role="alert">
          {remove.error instanceof ApiError &&
          remove.error.code === "VERSION_CONFLICT"
            ? "Someone else changed this deposit while this was open. What it says now is shown above. Remove it only if that is still right."
            : remove.error instanceof Error
              ? remove.error.message
              : "The deposit could not be removed."}
        </p>
      )}
    </Dialog>
  );
}
