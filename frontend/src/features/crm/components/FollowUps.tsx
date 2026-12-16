import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import {
  type ActivityItem,
  activitiesApi,
  isoToLocalInput,
  localInputToIso,
} from "@/features/crm/activities";
import { formatDate } from "@/lib/format";

const REMINDERS = [0, 5, 10, 15, 30, 60, 120, 1440];

function reminderText(minutes: number) {
  if (minutes === 0) return "At the time";
  if (minutes < 60) return `${minutes} minutes before`;
  if (minutes < 1440) return `${minutes / 60} hour${minutes === 60 ? "" : "s"} before`;
  return "1 day before";
}

/** In an hour, on the quarter hour: a sensible first suggestion. */
function defaultDue() {
  const d = new Date(Date.now() + 60 * 60 * 1000);
  d.setMinutes(Math.ceil(d.getMinutes() / 15) * 15, 0, 0);
  return isoToLocalInput(d.toISOString());
}

/**
 * Follow-ups on a lead (ADR-106, EP-ACT-001…005): schedule a call, meeting, email or task with a
 * reminder; mark it done or cancel it with a reason. Nothing is deleted (ACT-R-7).
 */
export default function FollowUps({ leadPublicId }: { leadPublicId: string }) {
  const queryClient = useQueryClient();
  const list = useQuery({
    queryKey: ["crm", "activities", leadPublicId],
    queryFn: () => activitiesApi.forLead(leadPublicId),
  });
  const options = useQuery({ queryKey: ["crm", "activity-options"], queryFn: () => activitiesApi.options() });
  const [typeCode, setTypeCode] = useState("CALL");
  const [subject, setSubject] = useState("");
  const [due, setDue] = useState(defaultDue);
  const [reminder, setReminder] = useState<string>("");
  const [responsible, setResponsible] = useState<string>("");
  const [closing, setClosing] = useState<{ id: number; mode: "done" | "cancel" } | null>(null);
  const [note, setNote] = useState("");

  const refresh = () => void queryClient.invalidateQueries({ queryKey: ["crm"] });
  const schedule = useMutation({
    mutationFn: () =>
      activitiesApi.schedule({
        leadPublicId,
        typeCode,
        subject: subject.trim(),
        dueAt: localInputToIso(due),
        ...(reminder ? { reminderMinutes: Number(reminder) } : {}),
        ...(responsible ? { responsibleUserId: Number(responsible) } : {}),
      }),
    onSuccess: () => {
      setSubject("");
      setDue(defaultDue());
      refresh();
    },
  });
  const close = useMutation({
    mutationFn: ({ id, mode }: { id: number; mode: "done" | "cancel" }) =>
      mode === "done" ? activitiesApi.complete(id, note.trim()) : activitiesApi.cancel(id, note.trim()),
    onSuccess: () => {
      setClosing(null);
      setNote("");
      refresh();
    },
  });

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (subject.trim() && due) schedule.mutate();
  }

  const items = list.data ?? [];
  const open = items.filter((a) => a.status === "OPEN");
  const closed = items.filter((a) => a.status !== "OPEN");

  return (
    <section className="card" aria-labelledby="followups-title">
      <h2 id="followups-title">Follow-ups</h2>
      {list.isLoading && <p className="text-muted">Loading…</p>}
      {list.isError && (
        <p className="form-error" role="alert">
          Could not load the follow-ups.
        </p>
      )}
      {list.data && open.length === 0 && <p className="text-muted">Nothing scheduled.</p>}
      {open.length > 0 && (
        <ul className="followup-list" aria-label="Scheduled follow-ups">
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
              }}
              onNote={setNote}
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

      <form className="followup-form" onSubmit={onSubmit} noValidate>
        <div className="toolbar-field">
          <label htmlFor="fu-type">Type</label>
          <select id="fu-type" value={typeCode} onChange={(e) => setTypeCode(e.target.value)}>
            {(options.data?.types ?? [{ code: "CALL", label: "Call" }]).map((t) => (
              <option key={t.code} value={t.code}>
                {t.label}
              </option>
            ))}
          </select>
        </div>
        <div className="toolbar-field followup-subject">
          <label htmlFor="fu-subject">What</label>
          <input
            id="fu-subject"
            value={subject}
            maxLength={200}
            placeholder="e.g. Call back about finance"
            onChange={(e) => setSubject(e.target.value)}
          />
        </div>
        <div className="toolbar-field">
          <label htmlFor="fu-due">When</label>
          <input id="fu-due" type="datetime-local" value={due} onChange={(e) => setDue(e.target.value)} />
        </div>
        <div className="toolbar-field">
          <label htmlFor="fu-reminder">Remind me</label>
          <select id="fu-reminder" value={reminder} onChange={(e) => setReminder(e.target.value)}>
            <option value="">Usual for the type</option>
            {REMINDERS.map((m) => (
              <option key={m} value={m}>
                {reminderText(m)}
              </option>
            ))}
          </select>
        </div>
        {(options.data?.responsible.length ?? 0) > 0 && (
          <div className="toolbar-field">
            <label htmlFor="fu-who">For</label>
            <select id="fu-who" value={responsible} onChange={(e) => setResponsible(e.target.value)}>
              <option value="">Me</option>
              {options.data!.responsible.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </select>
          </div>
        )}
        <button type="submit" className="button-secondary" disabled={schedule.isPending || !subject.trim()}>
          Schedule
        </button>
      </form>
      {schedule.isError && (
        <p className="form-error" role="alert">
          {schedule.error instanceof Error ? schedule.error.message : "Not scheduled."}
        </p>
      )}

      {closed.length > 0 && (
        <details className="followup-history">
          <summary>Done and cancelled ({closed.length})</summary>
          <ul className="followup-list">
            {closed.map((a) => (
              <li key={a.id} className="followup-item followup-closed">
                <span className="chip">{a.typeLabel}</span> {a.subject} · {formatDate(a.dueAt)} ·{" "}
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
  busy,
  onStart,
  onNote,
  onConfirm,
  onAbort,
}: {
  item: ActivityItem;
  closing: "done" | "cancel" | null;
  note: string;
  busy: boolean;
  onStart: (mode: "done" | "cancel") => void;
  onNote: (value: string) => void;
  onConfirm: () => void;
  onAbort: () => void;
}) {
  return (
    <li className={a.overdue ? "followup-item followup-overdue" : "followup-item"}>
      <div className="followup-main">
        <span className="chip">{a.typeLabel}</span>
        <strong>{a.subject}</strong>
        <span className={a.overdue ? "badge badge-danger" : "text-muted"}>
          {a.overdue ? `Overdue · ${formatDate(a.dueAt)}` : formatDate(a.dueAt)}
        </span>
        <span className="text-muted">{a.responsibleName}</span>
      </div>
      {closing ? (
        <div className="followup-close">
          <label htmlFor={`fu-note-${a.id}`}>{closing === "done" ? "Outcome (optional)" : "Why cancel?"}</label>
          <input id={`fu-note-${a.id}`} value={note} maxLength={255} onChange={(e) => onNote(e.target.value)} />
          <button
            type="button"
            className="button-secondary"
            disabled={busy || (closing === "cancel" && !note.trim())}
            onClick={onConfirm}
          >
            {closing === "done" ? "Mark done" : "Cancel follow-up"}
          </button>
          <button type="button" className="button-ghost" onClick={onAbort}>
            Back
          </button>
        </div>
      ) : (
        <div className="followup-actions">
          <button type="button" className="button-secondary" onClick={() => onStart("done")}>
            Done
          </button>
          <button type="button" className="button-ghost" onClick={() => onStart("cancel")}>
            Cancel
          </button>
        </div>
      )}
    </li>
  );
}
