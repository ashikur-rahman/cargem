import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import Dialog from "@/components/ui/Dialog";
import { type CorrectDepositBody, crmApi } from "@/features/crm/api";
import DepositFields from "@/features/crm/components/DepositFields";
import StageForm from "@/features/crm/components/StageForm";
import { correctionProblem, depositInWords } from "@/features/crm/deposits";
import { depositAmount, type DepositMethod } from "@/features/crm/stageDetails";
import type { DepositItem } from "@/features/crm/types";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";

const FORM = "correct-deposit";

/**
 * Puts right a deposit that was typed wrongly (ADR-146, user 28 Dec 16:06): the amount, how it was
 * paid, or both, always with a reason. What it said before stays in the lead's history. With several
 * deposits on the lead, the latest is offered first and another can be chosen.
 */
export default function CorrectDepositDialog({
  leadPublicId,
  deposits,
  onClose,
}: {
  leadPublicId: string;
  /** The lead's deposits that were typed in by hand, latest first; at least one. */
  deposits: DepositItem[];
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const [chosen, setChosen] = useState<number | null>(null);
  const deposit = deposits.find((d) => d.id === chosen) ?? deposits[0];
  const save = useMutation({
    mutationFn: ({ id, body }: { id: number; body: CorrectDepositBody }) =>
      crmApi.correctDeposit(leadPublicId, id, body),
    onSuccess: onClose,
    // Also after a refusal: a colleague may have corrected it, and the form then shows what it says.
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });
  if (!deposit) return null;

  return (
    <Dialog
      open
      title="Correct deposit"
      onClose={onClose}
      footer={
        <div className="dialog-actions">
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
          <button
            type="submit"
            form={FORM}
            className="button-primary"
            disabled={save.isPending}
          >
            {save.isPending ? "Saving…" : "Save correction"}
          </button>
        </div>
      }
    >
      {deposits.length > 1 && (
        <div className="field">
          <label htmlFor="deposit-which">Which deposit</label>
          <select
            id="deposit-which"
            value={deposit.id}
            onChange={(e) => {
              setChosen(Number(e.target.value));
              save.reset();
            }}
          >
            {deposits.map((d) => (
              <option key={d.id} value={d.id}>
                {depositInWords(d.amount, d.method)}, {formatDate(d.reservedAt)}
              </option>
            ))}
          </select>
        </div>
      )}
      <CorrectionForm
        key={deposit.id}
        deposit={deposit}
        onSave={(body) => save.mutate({ id: deposit.id, body })}
      />
      {save.isError && (
        <p className="form-error" role="alert">
          {save.error instanceof ApiError &&
          save.error.code === "VERSION_CONFLICT"
            ? "Someone else corrected this deposit while this was open. What it says now is shown above. Save again only if it is still wrong."
            : save.error instanceof Error
              ? save.error.message
              : "The deposit could not be corrected."}
        </p>
      )}
    </Dialog>
  );
}

function CorrectionForm({
  deposit,
  onSave,
}: {
  deposit: DepositItem;
  onSave: (body: CorrectDepositBody) => void;
}) {
  const [typed, setTyped] = useState(deposit.amount.replace(/\.00$/, ""));
  const [method, setMethod] = useState<DepositMethod | null>(
    (deposit.method as DepositMethod | undefined) ?? null,
  );
  const [reason, setReason] = useState("");
  const [tried, setTried] = useState(false);
  const problem = correctionProblem(deposit, typed, method, reason);

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setTried(true);
    const amount = depositAmount(typed);
    if (problem || !amount || !method) return;
    onSave({ amount, method, reason: reason.trim(), version: deposit.version });
  }

  return (
    <StageForm id={FORM} problem={tried ? problem : null} onSubmit={onSubmit}>
      <p className="text-muted">
        Now <strong>{depositInWords(deposit.amount, deposit.method)}</strong>,{" "}
        {deposit.corrections.length > 0 ? "first typed" : "typed"}
        {deposit.recordedByName ? ` by ${deposit.recordedByName}` : ""} on{" "}
        {formatDate(deposit.reservedAt)}. The old figure and your reason stay in
        the lead's history.
      </p>
      <DepositFields
        typed={typed}
        onTyped={setTyped}
        method={method}
        onMethod={setMethod}
      />
      <div className="field">
        <label htmlFor="deposit-reason">Reason for the correction</label>
        <input
          id="deposit-reason"
          autoComplete="off"
          maxLength={500}
          value={reason}
          placeholder="Such as: one nought too many"
          onChange={(e) => setReason(e.target.value)}
        />
      </div>
    </StageForm>
  );
}
