import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import Dialog from "@/components/ui/Dialog";
import {
  type ActivityEdit,
  type ActivityItem,
  activitiesApi,
} from "@/features/crm/activities";
import { formatDate, formatTime } from "@/lib/format";
import { ApiError } from "@/lib/api-client";
import "@/styles/schedule.css";

function pad(n: number) {
  return String(n).padStart(2, "0");
}

/** A London date and time from an instant, for the date and time fields. */
function parts(iso: string): { date: string; time: string } {
  const d = new Date(iso);
  return {
    date: `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`,
    time: `${pad(d.getHours())}:${pad(d.getMinutes())}`,
  };
}

function toIso(date: string, time: string): string {
  return new Date(`${date}T${time}`).toISOString();
}

function when(start: string, end?: string): string {
  return end ? `${formatDate(start)}–${formatTime(end)}` : formatDate(start);
}

/** What one kept edit changed, in words. */
function changes(e: ActivityEdit): string[] {
  const out: string[] = [];
  if (e.oldDueAt !== e.newDueAt || e.oldEndsAt !== e.newEndsAt)
    out.push(
      `${when(e.oldDueAt, e.oldEndsAt)} → ${when(e.newDueAt, e.newEndsAt)}`,
    );
  if ((e.oldVehicleRegistration ?? "") !== (e.newVehicleRegistration ?? ""))
    out.push(
      `Vehicle ${e.oldVehicleRegistration ?? "none"} → ${e.newVehicleRegistration ?? "none"}`,
    );
  if (e.oldSubject !== e.newSubject)
    out.push(`Title ${e.oldSubject} → ${e.newSubject}`);
  if (e.descriptionChanged) out.push("Notes changed");
  return out.length ? out : ["No details changed"];
}

/**
 * Edit a booking with a reason (ADR-139, client 24 Dec): a vehicle handover's date, times, vehicle
 * and notes. The reason is required and every edit is kept, listed under the form, newest first.
 */
export default function EditBookingDialog({
  item,
  onClose,
}: {
  item: ActivityItem;
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const start = parts(item.dueAt);
  const [date, setDate] = useState(start.date);
  const [from, setFrom] = useState(start.time);
  const [to, setTo] = useState(item.endsAt ? parts(item.endsAt).time : "");
  const [vehicle, setVehicle] = useState(item.vehicleRegistration ?? "");
  const [notes, setNotes] = useState(item.description ?? "");
  const [reason, setReason] = useState("");
  const [problem, setProblem] = useState<string | null>(null);

  const history = useQuery({
    queryKey: ["crm", "activity-edits", item.id],
    queryFn: () => activitiesApi.edits(item.id),
  });

  const save = useMutation({
    mutationFn: () =>
      activitiesApi.edit(item, {
        dueAt: toIso(date, from),
        ...(to ? { endsAt: toIso(date, to) } : {}),
        vehicleRegistration: vehicle.trim(),
        description: notes.trim(),
        reason: reason.trim(),
      }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
      onClose();
    },
  });

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (!date || !from) return setProblem("Choose the date and start time.");
    if (to && to <= from) return setProblem("The end must be after the start.");
    if (!reason.trim()) return setProblem("Give a reason for the change.");
    setProblem(null);
    save.mutate();
  }

  const error =
    problem ??
    (save.error instanceof ApiError
      ? (save.error.problem.detail ?? save.error.problem.title)
      : save.isError
        ? "Not saved. Try again."
        : null);

  return (
    <Dialog
      open
      title={`Edit ${item.typeLabel.toLowerCase()}`}
      onClose={onClose}
    >
      <form className="edit-booking" onSubmit={onSubmit} noValidate>
        <p className="text-muted">
          {item.leadName} · now {when(item.dueAt, item.endsAt)}
        </p>
        <div className="schedule-when">
          <div className="field">
            <label htmlFor="eb-date">Date *</label>
            <input
              id="eb-date"
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="eb-from">Time start *</label>
            <input
              id="eb-from"
              type="time"
              step={900}
              value={from}
              onChange={(e) => setFrom(e.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="eb-to">Time end</label>
            <input
              id="eb-to"
              type="time"
              step={900}
              value={to}
              onChange={(e) => setTo(e.target.value)}
            />
          </div>
        </div>
        <div className="field">
          <label htmlFor="eb-vehicle">Vehicle registration</label>
          <input
            id="eb-vehicle"
            value={vehicle}
            maxLength={12}
            onChange={(e) => setVehicle(e.target.value.toUpperCase())}
          />
        </div>
        <div className="field">
          <label htmlFor="eb-notes">Notes</label>
          <textarea
            id="eb-notes"
            rows={3}
            maxLength={2000}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="eb-reason">Reason for the change *</label>
          <input
            id="eb-reason"
            value={reason}
            maxLength={500}
            onChange={(e) => setReason(e.target.value)}
          />
        </div>
        {error && (
          <p className="form-error" role="alert">
            {error}
          </p>
        )}
        <div className="detail-actions">
          <button type="submit" className="button-primary" disabled={save.isPending}>
            {save.isPending ? "Saving…" : "Save changes"}
          </button>
          <button type="button" className="button-ghost" onClick={onClose}>
            Cancel
          </button>
        </div>
      </form>

      <section className="edit-history" aria-labelledby="eb-history">
        <h3 id="eb-history">
          Edit history{history.data ? ` (${history.data.length})` : ""}
        </h3>
        {history.isLoading && <p className="text-muted">Loading…</p>}
        {history.isError && (
          <p className="form-error">Could not load the edit history.</p>
        )}
        {history.data?.length === 0 && (
          <p className="text-muted">Not edited yet.</p>
        )}
        {history.data && history.data.length > 0 && (
          <ol className="history-list">
            {history.data.map((e, i) => (
              <li key={`${e.editedAt}-${i}`}>
                <strong>{formatDate(e.editedAt)}</strong>
                {e.editedByName ? ` · ${e.editedByName}` : ""}
                <br />
                Reason: {e.reason}
                <ul>
                  {changes(e).map((c) => (
                    <li key={c}>{c}</li>
                  ))}
                </ul>
              </li>
            ))}
          </ol>
        )}
      </section>
    </Dialog>
  );
}
