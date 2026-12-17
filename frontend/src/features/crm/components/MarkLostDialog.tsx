import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import Dialog from "@/components/ui/Dialog";
import { crmApi } from "@/features/crm/api";

/**
 * Mark lost from the board (ADR-112): the same command as the lead page (ADR-082), at any stage,
 * with a reason and an optional note. Shown to anyone who may move leads; the server decides.
 */
export default function MarkLostDialog({
  lead,
  onClose,
}: {
  lead: { publicId: string; customerName: string };
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const options = useQuery({ queryKey: ["crm", "lead-options"], queryFn: () => crmApi.options() });
  const [reason, setReason] = useState("");
  const [note, setNote] = useState("");
  const lost = useMutation({
    mutationFn: () => crmApi.markLost(lead.publicId, reason, note.trim() || undefined),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
      onClose();
    },
  });

  function submit(e: FormEvent) {
    e.preventDefault();
    if (reason) lost.mutate();
  }

  return (
    <Dialog open title={`Mark lost: ${lead.customerName}`} onClose={onClose}>
      <form onSubmit={submit} noValidate>
        <div className="field">
          <label htmlFor="lost-reason">Reason</label>
          <select id="lost-reason" value={reason} onChange={(e) => setReason(e.target.value)}>
            <option value="">Choose…</option>
            {(options.data?.lostReasons ?? []).map((r) => (
              <option key={r.code} value={r.code}>
                {r.label}
              </option>
            ))}
          </select>
        </div>
        <div className="field">
          <label htmlFor="lost-note">Note (optional)</label>
          <input id="lost-note" value={note} maxLength={500} onChange={(e) => setNote(e.target.value)} />
        </div>
        {lost.isError && (
          <p className="form-error" role="alert">
            {lost.error instanceof Error ? lost.error.message : "Could not mark the lead lost."}
          </p>
        )}
        <div className="detail-actions">
          <button type="submit" className="button-danger" disabled={!reason || lost.isPending}>
            {lost.isPending ? "Saving…" : "Mark lost"}
          </button>
          <button type="button" className="button-secondary" onClick={onClose}>
            Cancel
          </button>
        </div>
      </form>
    </Dialog>
  );
}
