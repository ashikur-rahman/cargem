import EditBookingDialog from "@/features/crm/components/EditBookingDialog";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import {
  type ActivityItem,
  activitiesApi,
  bookingWhen,
} from "@/features/crm/activities";
import ScheduleButton from "@/features/crm/components/ScheduleButton";
import type { ScheduleTarget } from "@/features/crm/components/ScheduleDialog";
import { formatTime } from "@/lib/format";
import CopyButton from "@/components/ui/CopyButton";

/**
 * The Schedule card on a lead or a customer profile (ADR-106, ADR-137, EP-ACT-001…005): what is
 * booked — meetings, test drives, follow-up calls, handovers, tasks — with Schedule to book more
 * in the dialog. Each booking is marked done or cancelled with a reason; nothing is deleted
 * (ACT-R-7).
 */
/**
 * The bookings of a lead or a customer. On the lead page (`onLeadPage`) the Schedule button lives in
 * the customer profile card and the card shows only when something is or was booked (client 22 Dec).
 */
export default function FollowUps({
  target,
  onLeadPage = false,
}: {
  target: ScheduleTarget;
  onLeadPage?: boolean;
}) {
  const queryClient = useQueryClient();
  const onLead = Boolean(target.leadPublicId);
  const list = useQuery({
    queryKey: [
      "crm",
      "activities",
      target.leadPublicId ?? target.customerPublicId,
    ],
    queryFn: () =>
      onLead
        ? activitiesApi.forLead(target.leadPublicId!)
        : activitiesApi.forCustomer(target.customerPublicId!),
  });
  const [closing, setClosing] = useState<{
    id: number;
    mode: "done" | "cancel";
  } | null>(null);
  const [note, setNote] = useState("");
  const [noAnswer, setNoAnswer] = useState(false);

  const close = useMutation({
    mutationFn: ({ id, mode }: { id: number; mode: "done" | "cancel" }) =>
      mode === "done"
        ? activitiesApi.complete(id, note.trim(), noAnswer)
        : activitiesApi.cancel(id, note.trim()),
    onSuccess: () => {
      setClosing(null);
      setNote("");
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
    },
  });

  const items = list.data ?? [];
  const open = items.filter((a) => a.status === "OPEN");
  const closed = items.filter((a) => a.status !== "OPEN");

  if (onLeadPage && list.data && items.length === 0) return null;

  return (
    <section className="card" aria-labelledby="followups-title">
      <div className="card-heading">
        <h2 id="followups-title">Schedule</h2>
        {!onLeadPage && <ScheduleButton target={target} />}
      </div>
      {list.isLoading && <p className="text-muted">Loading…</p>}
      {list.isError && (
        <p className="form-error" role="alert">
          Could not load the schedule.
        </p>
      )}
      {list.data && open.length === 0 && (
        <p className="text-muted">Nothing booked.</p>
      )}
      {open.length > 0 && (
        <ul className="followup-list" aria-label="Booked">
          {open.map((a) => (
            <FollowUpRow
              key={a.id}
              item={a}
              closing={closing?.id === a.id ? closing.mode : null}
              note={note}
              busy={close.isPending}
              onStart={(mode) => {
                setClosing({ id: a.id, mode });
                setNote("");
                setNoAnswer(false);
              }}
              onNote={setNote}
              noAnswer={noAnswer}
              onNoAnswer={setNoAnswer}
              onConfirm={() => closing && close.mutate(closing)}
              onAbort={() => setClosing(null)}
            />
          ))}
        </ul>
      )}
      {close.isError && (
        <p className="form-error" role="alert">
          {close.error instanceof Error ? close.error.message : "Not saved."}
        </p>
      )}

      {closed.length > 0 && (
        <details className="followup-history">
          <summary>Done and cancelled ({closed.length})</summary>
          <ul className="followup-list">
            {closed.map((a) => (
              <li key={a.id} className="followup-item followup-closed">
                <span className="chip">{a.typeLabel}</span> {a.subject} ·{" "}
                {bookingWhen(a)} ·{" "}
                {a.status === "COMPLETED"
                  ? `done${a.outcome ? `: ${a.outcome}` : ""}`
                  : `cancelled: ${a.cancelReason ?? ""}`}
              </li>
            ))}
          </ul>
        </details>
      )}
    </section>
  );
}

function FollowUpRow({
  item: a,
  closing,
  note,
  noAnswer,
  busy,
  onStart,
  onNote,
  onNoAnswer,
  onConfirm,
  onAbort,
}: {
  item: ActivityItem;
  closing: "done" | "cancel" | null;
  note: string;
  /** The customer did not answer this call (ADR-149): three in a row make a lead cold. */
  noAnswer: boolean;
  busy: boolean;
  onStart: (mode: "done" | "cancel") => void;
  onNote: (value: string) => void;
  onNoAnswer: (value: boolean) => void;
  onConfirm: () => void;
  onAbort: () => void;
}) {
  // A handover is edited with a reason, and every edit is kept (ADR-139, client 24 Dec).
  const [editing, setEditing] = useState(false);
  return (
    <li
      className={a.overdue ? "followup-item followup-overdue" : "followup-item"}
    >
      <div className="followup-main">
        <span className="chip">{a.typeLabel}</span>
        <strong>{a.subject}</strong>
        <span className={a.overdue ? "badge badge-danger" : "text-muted"}>
          {a.overdue ? `Overdue · ${bookingWhen(a)}` : bookingWhen(a)}
        </span>
        {a.vehicleRegistration &&
          a.typeCode !== "CALL" &&
          a.typeCode !== "TASK" && (
            <span className="reg-plate-wrap">
              <span className="reg-plate">{a.vehicleRegistration}</span>
              <CopyButton text={a.vehicleRegistration} />
            </span>
          )}
        <span className="text-muted">{a.responsibleName}</span>
        {a.arrivedAt && (
          <span className="badge badge-success">
            Arrived {formatTime(a.arrivedAt)}
          </span>
        )}
      </div>
      {a.description && <p className="followup-description">{a.description}</p>}
      {closing ? (
        <div className="followup-close">
          <label htmlFor={`fu-note-${a.id}`}>
            {closing === "done" ? "Outcome (optional)" : "Why cancel?"}
          </label>
          <input
            id={`fu-note-${a.id}`}
            value={note}
            maxLength={255}
            onChange={(e) => onNote(e.target.value)}
          />
          {closing === "done" && a.typeCode === "CALL" && (
            <label className="followup-no-answer">
              <input
                type="checkbox"
                checked={noAnswer}
                onChange={(e) => onNoAnswer(e.target.checked)}
              />
              Customer did not answer
            </label>
          )}
          <button
            type="button"
            className="button-secondary"
            disabled={busy || (closing === "cancel" && !note.trim())}
            onClick={onConfirm}
          >
            {closing === "done" ? "Mark done" : "Cancel booking"}
          </button>
          <button type="button" className="button-ghost" onClick={onAbort}>
            Back
          </button>
        </div>
      ) : (
        <div className="followup-actions">
          <button
            type="button"
            className="button-secondary"
            onClick={() => onStart("done")}
          >
            Done
          </button>
          {a.typeCode === "HANDOVER" && (
            <button
              type="button"
              className="button-ghost"
              onClick={() => setEditing(true)}
            >
              Edit
            </button>
          )}
          <button
            type="button"
            className="button-ghost"
            onClick={() => onStart("cancel")}
          >
            Cancel
          </button>
        </div>
      )}
      {editing && (
        <EditBookingDialog item={a} onClose={() => setEditing(false)} />
      )}
    </li>
  );
}
