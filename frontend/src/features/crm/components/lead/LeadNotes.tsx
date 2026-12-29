import { type FormEvent, type ReactNode, useState } from "react";
import LongText from "@/components/ui/LongText";
import type { LeadDetail } from "@/features/crm/types";
import { useLeadMessages } from "@/features/crm/useLeadMessages";
import { formatDate } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

/** Enough to see what was said last; the rest opens on request. */
const FIRST = 5;

/**
 * The team's notes on a lead, newest first, in its left panel (ADR-158). They are the comments of the
 * conversation (EP-LBC-010): the Timeline tab and the Inbox show them too, with the notes the server
 * writes itself, such as a document the customer opened. A note cannot be changed or removed once it
 * is saved.
 */
export default function LeadNotes({
  lead,
  children,
}: {
  lead: LeadDetail;
  /** Between the heading and the notes: the box to write one, where it does not have a place of its own. */
  children?: ReactNode;
}) {
  const { query: messages } = useLeadMessages(lead.publicId);
  const [all, setAll] = useState(false);
  const notes = (messages.data ?? [])
    .filter((m) => m.channel === "NOTE" && m.direction === "OUTBOUND")
    .reverse();
  const shown = all ? notes : notes.slice(0, FIRST);

  return (
    <section className="lw-block" aria-labelledby="notes-title">
      <div className="lw-block-head">
        <h2 id="notes-title">Notes</h2>
        {notes.length > 0 && <span className="text-muted">{notes.length}</span>}
      </div>
      {children}
      {messages.isLoading && <p className="text-subtle">Loading notes…</p>}
      {messages.data && notes.length === 0 && (
        <p className="text-subtle">No notes yet.</p>
      )}
      {shown.length > 0 && (
        <ol className="lw-note-list" aria-label="Notes, newest first">
          {shown.map((n) => {
            const by = n.actorName ?? "Staff";
            return (
              <li key={n.id}>
                <p className="lw-note-head">
                  <span className="lw-person">
                    <span className="lw-initial" aria-hidden="true">
                      {by.charAt(0)}
                    </span>
                    {by}
                  </span>
                  <time className="text-muted" dateTime={n.occurredAt}>
                    {formatDate(n.occurredAt)}
                  </time>
                </p>
                <LongText text={n.body} />
              </li>
            );
          })}
        </ol>
      )}
      {notes.length > FIRST && (
        <button
          type="button"
          className="long-text-more"
          aria-expanded={all}
          onClick={() => setAll((a) => !a)}
        >
          {all ? "Show fewer" : `Show all ${notes.length} notes`}
        </button>
      )}
    </section>
  );
}

/** Where a note is written: at the foot of the left panel, always in reach. */
export function LeadNoteBox({
  lead,
  draft,
  onDraft,
}: {
  lead: LeadDetail;
  /** What is typed and not saved yet; kept by the page, which may move this box into a tab. */
  draft: string;
  onDraft: (text: string) => void;
}) {
  const canWrite = useCan(P.crmManageActivity);
  const { addNote } = useLeadMessages(lead.publicId);
  if (!canWrite) return null;

  function save(e: FormEvent) {
    e.preventDefault();
    if (draft.trim() && !addNote.isPending)
      addNote.mutate(draft, { onSuccess: () => onDraft("") });
  }

  return (
    <form className="lw-note-box" onSubmit={save}>
      <label htmlFor="lead-note" className="visually-hidden">
        Note
      </label>
      <textarea
        id="lead-note"
        rows={2}
        placeholder="Write a note for the team"
        value={draft}
        maxLength={20000}
        onChange={(e) => onDraft(e.target.value)}
      />
      <div className="lw-note-foot">
        <span role="status" className="text-muted">
          {addNote.isSuccess && !draft ? "Note saved" : ""}
        </span>
        <button
          type="submit"
          className="button-primary lw-small"
          disabled={!draft.trim() || addNote.isPending}
        >
          {addNote.isPending ? "Saving…" : "Save note"}
        </button>
      </div>
      {addNote.error && (
        <p className="form-error" role="alert">
          {addNote.error instanceof Error ? addNote.error.message : "Not saved."}
        </p>
      )}
    </form>
  );
}
