import { type FormEvent, useState } from "react";
import ComposeDialog, { type ComposeChannel } from "@/features/crm/components/ComposeDialog";
import MessageTimeline from "@/features/crm/components/MessageTimeline";
import type { LeadDetail } from "@/features/crm/types";
import { useLeadMessages } from "@/features/crm/useLeadMessages";
import { useCan, P } from "@/lib/permissions";

/**
 * A lead's conversation in the Inbox (EP-LBC-009/010, M-CRM §8.1): every message oldest first, a
 * comment box, and Send SMS / Send email / Send WhatsApp. The lead's own page shows the same messages
 * on its Timeline and WhatsApp tabs and under Notes (ADR-158).
 */
export default function LeadConversation({
  lead,
  onWhatsApp,
}: {
  lead: LeadDetail;
  /** Opens the WhatsApp chat, once WhatsApp is connected (ADR-161). */
  onWhatsApp?: (() => void) | undefined;
}) {
  const canWrite = useCan(P.crmManageActivity);
  const [comment, setComment] = useState("");
  const [composer, setComposer] = useState<ComposeChannel | null>(null);
  const { query: messages, refresh, addNote } = useLeadMessages(lead.publicId);

  const sendAllowed = canWrite && !lead.doNotContact;

  return (
    <section className="card" aria-labelledby="communication-title">
      <h2 id="communication-title">Communication</h2>
      {messages.isLoading && <p className="text-subtle">Loading messages…</p>}
      {messages.isError && (
        <p className="form-error" role="alert">
          Could not load the messages.{" "}
          <button type="button" className="button-ghost" onClick={() => void messages.refetch()}>
            Try again
          </button>
        </p>
      )}
      {messages.data && messages.data.length === 0 && (
        <p className="text-subtle">No messages yet.</p>
      )}
      {messages.data && messages.data.length > 0 && (
        <MessageTimeline messages={messages.data} label="Messages, oldest first" />
      )}

      {canWrite && (
        <form
          className="comment-box"
          onSubmit={(e: FormEvent) => {
            e.preventDefault();
            if (comment.trim()) addNote.mutate(comment, { onSuccess: () => setComment("") });
          }}
        >
          <label htmlFor="lead-comment" className="sr-only">
            Comment
          </label>
          <textarea
            id="lead-comment"
            placeholder="Add a comment for the team"
            value={comment}
            maxLength={20000}
            onChange={(e) => setComment(e.target.value)}
          />
          {addNote.error && (
            <p className="form-error" role="alert">
              {addNote.error instanceof Error ? addNote.error.message : "Not saved."}
            </p>
          )}
          <div className="comment-actions">
            <button
              type="submit"
              className="button-secondary"
              disabled={!comment.trim() || addNote.isPending}
            >
              {addNote.isPending ? "Saving…" : "Add comment"}
            </button>
          </div>
        </form>
      )}

      {canWrite && lead.doNotContact && (
        <p className="notice" role="status">
          This lead is marked do not contact, so sending is switched off.
        </p>
      )}
      {sendAllowed && (
        <div className="send-actions">
          <button type="button" className="button-secondary" onClick={() => setComposer("SMS")}>
            Send SMS
          </button>
          <button type="button" className="button-primary" onClick={() => setComposer("EMAIL")}>
            Send email
          </button>
          <button
            type="button"
            className="button-secondary"
            onClick={onWhatsApp ?? (() => setComposer("WHATSAPP"))}
          >
            Send WhatsApp message
          </button>
        </div>
      )}

      <ComposeDialog
        lead={lead}
        channel={composer}
        onClose={() => setComposer(null)}
        onSent={() => {
          setComposer(null);
          refresh();
        }}
      />
    </section>
  );
}
