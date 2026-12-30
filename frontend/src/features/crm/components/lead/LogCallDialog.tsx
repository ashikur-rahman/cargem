import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useRef, useState } from "react";
import ChoiceTiles from "@/components/ui/ChoiceTiles";
import CopyButton from "@/components/ui/CopyButton";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import { CALL_NOTE_MAX, logCall } from "@/features/crm/logCall";
import type { LeadDetail } from "@/features/crm/types";
import { telLink } from "@/lib/phone";

const FORM = "log-call";

const RESULTS = [
  { code: "SPOKE", label: "Spoke to the customer", icon: "message-circle" },
  { code: "NO_ANSWER", label: "No answer", icon: "x-circle" },
] as const;

/**
 * Calls the customer and writes down what came of it (ADR-158). The number dials with whatever this
 * device calls with; Cargem itself places no calls. What is saved is a follow-up call marked done, so
 * it counts for the lead like one from the diary.
 */
export default function LogCallDialog({
  lead,
  onClose,
}: {
  lead: LeadDetail;
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const [result, setResult] = useState<(typeof RESULTS)[number]["code"] | null>(
    null,
  );
  const [outcome, setOutcome] = useState("");
  const booked = useRef<number | null>(null);
  const save = useMutation({
    mutationFn: () =>
      logCall(
        lead.publicId,
        { outcome, noAnswer: result === "NO_ANSWER" },
        booked.current,
        (id) => {
          booked.current = id;
        },
      ),
    onSuccess: onClose,
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ["crm"] }),
  });

  function submit(e: FormEvent) {
    e.preventDefault();
    if (result && !save.isPending) save.mutate();
  }

  return (
    <Dialog
      open
      title={`Call ${lead.customerName}`}
      onClose={onClose}
      footer={
        <button
          type="submit"
          form={FORM}
          className="button-primary"
          disabled={!result || save.isPending}
        >
          {save.isPending ? "Saving…" : "Save call"}
        </button>
      }
    >
      <form id={FORM} className="lw-call" onSubmit={submit}>
        {lead.customerPhone ? (
          <p className="lw-call-number">
            <a
              className="button-secondary lw-link-button"
              href={telLink(lead.customerPhone)}
            >
              <Icon name="phone" size={16} /> {lead.customerPhone}
            </a>
            <CopyButton text={lead.customerPhone} what="phone number" />
            <span className="text-muted">
              Dials with the phone app of this device.
            </span>
          </p>
        ) : (
          <p className="text-muted">This lead has no customer phone number.</p>
        )}
        <ChoiceTiles
          legend="What came of the call?"
          name="call-result"
          options={RESULTS}
          chosen={result ? [result] : []}
          onChange={([code]) => setResult(code ?? null)}
        />
        <div className="field">
          <label htmlFor="call-outcome">What was said (optional)</label>
          <textarea
            id="call-outcome"
            rows={3}
            maxLength={CALL_NOTE_MAX}
            value={outcome}
            onChange={(e) => setOutcome(e.target.value)}
          />
        </div>
        {save.isError && (
          <p className="form-error" role="alert">
            {save.error instanceof Error ? save.error.message : "Not saved."}
            {booked.current != null &&
              " The call is on the lead but not marked done yet. Save again, or finish it under Appointments."}
          </p>
        )}
      </form>
    </Dialog>
  );
}
