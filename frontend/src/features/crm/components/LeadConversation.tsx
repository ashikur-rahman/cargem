import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState, useEffect } from "react";
import { Link } from "react-router-dom";
import Dialog from "@/components/ui/Dialog";
import { crmApi } from "@/features/crm/api";
import type { LeadDetail, MessageChannel, MessageItem } from "@/features/crm/types";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import { renderMarkup } from "@/lib/rich-text";
import RichTextEditor from "./RichTextEditor";
import { useCan, useSession, P } from "@/lib/permissions";

const CHANNEL_LABEL: Record<MessageItem["channel"], string> = {
  NOTE: "Comment",
  EMAIL: "Email",
  SMS: "SMS",
  WHATSAPP: "WhatsApp",
  PHONE_NOTE: "Phone note",
  PORTAL: "Marketplace",
};

const STATUS_LABEL: Record<MessageItem["sendStatus"], string> = {
  SENT: "Sent",
  FAILED: "Not sent",
  LOGGED: "Recorded",
  QUEUED: "Sending",
};

type Composer = null | "EMAIL" | "SMS" | "WHATSAPP";

/** A conversation's messages, oldest first: this lead's, or an earlier enquiry's (ADR-135). */
export function MessageTimeline({ messages, label }: { messages: MessageItem[]; label: string }) {
  return (
    // The list scrolls, so it takes keyboard focus to be scrolled without a mouse (WCAG 2.1.1).
    // eslint-disable-next-line jsx-a11y/no-noninteractive-tabindex
    <ol className="timeline" aria-label={label} tabIndex={0}>
      {messages.map((m) => (
        <li
          key={m.id}
          className={`message ${m.direction === "INBOUND" ? "message-inbound" : "message-outbound"}`}
        >
          <div className="message-meta">
            <span className="chip">{CHANNEL_LABEL[m.channel] ?? m.channel}</span>
            <span>{m.direction === "INBOUND" ? "From the customer" : (m.actorName ?? "Staff")}</span>
            <span>· {formatDate(m.occurredAt)}</span>
            {m.channel !== "NOTE" && m.direction === "OUTBOUND" && (
              <span
                className={`badge ${m.sendStatus === "FAILED" ? "badge-danger" : m.sendStatus === "SENT" ? "badge-success" : "badge-muted"}`}
              >
                {STATUS_LABEL[m.sendStatus]}
                {m.failureReason ? `: ${m.failureReason}` : ""}
              </span>
            )}
          </div>
          {m.subject && <p className="message-subject">{m.subject}</p>}
          {m.channel === "EMAIL" ? (
            <div className="message-body message-rich">{renderMarkup(m.body)}</div>
          ) : (
            <p className="message-body">{m.body}</p>
          )}
        </li>
      ))}
    </ol>
  );
}

/**
 * The lead's conversation (EP-LBC-009/010, M-CRM §8.1): every message oldest first, a comment box,
 * and Send SMS / Send email / Send WhatsApp. Email goes from the salesperson's own address
 * (ADR-085); without one the dialog says so and links to My profile (CRM-R-103). SMS and WhatsApp
 * have no provider yet, so the dialog records the message and says it was not sent.
 */
export default function LeadConversation({
  lead,
  emailRequests = 0,
}: {
  lead: LeadDetail;
  /** Counts presses of the phone's Email button (LeadPhoneActions); each opens the email form. */
  emailRequests?: number;
}) {
  const queryClient = useQueryClient();
  const session = useSession();
  const canWrite = useCan(P.crmManageActivity);
  const [comment, setComment] = useState("");
  const [composer, setComposer] = useState<Composer>(null);
  useEffect(() => {
    if (emailRequests > 0) setComposer("EMAIL");
  }, [emailRequests]);

  const key = ["crm", "lead", lead.publicId, "messages"];
  const messages = useQuery({ queryKey: key, queryFn: () => crmApi.messages(lead.publicId) });
  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: key });
    // The email's outcome is recorded just after the request; read it again shortly.
    window.setTimeout(() => void queryClient.invalidateQueries({ queryKey: key }), 1500);
  };
  const addComment = useMutation({
    mutationFn: () => crmApi.addMessage(lead.publicId, { channel: "NOTE", body: comment.trim() }),
    onSuccess: () => {
      setComment("");
      refresh();
    },
  });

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
            if (comment.trim()) addComment.mutate();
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
          {addComment.error && (
            <p className="form-error" role="alert">
              {addComment.error instanceof Error ? addComment.error.message : "Not saved."}
            </p>
          )}
          <div className="comment-actions">
            <button
              type="submit"
              className="button-secondary"
              disabled={!comment.trim() || addComment.isPending}
            >
              {addComment.isPending ? "Saving…" : "Add comment"}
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
            onClick={() => setComposer("WHATSAPP")}
          >
            Send WhatsApp message
          </button>
        </div>
      )}

      <ComposeDialog
        lead={lead}
        channel={composer}
        senderEmail={session.user.email}
        senderName={`${session.user.firstName} ${session.user.lastName}`}
        onClose={() => setComposer(null)}
        onSent={() => {
          setComposer(null);
          refresh();
        }}
      />
    </section>
  );
}

function ComposeDialog({
  lead,
  channel,
  senderEmail,
  senderName,
  onClose,
  onSent,
}: {
  lead: LeadDetail;
  channel: Composer;
  senderEmail: string | null;
  senderName: string;
  onClose: () => void;
  onSent: () => void;
}) {
  const [subject, setSubject] = useState("");
  const [body, setBody] = useState("");
  const [editorKey, setEditorKey] = useState(0);
  const send = useMutation({
    mutationFn: () =>
      crmApi.addMessage(lead.publicId, {
        channel: channel as MessageChannel,
        subject: channel === "EMAIL" ? subject.trim() : undefined,
        body: body.trim(),
      }),
    onSuccess: () => {
      setSubject("");
      setBody("");
      setEditorKey((k) => k + 1);
      onSent();
    },
  });

  const isEmail = channel === "EMAIL";
  const to = isEmail ? lead.customerEmail : lead.customerPhone;
  const blocker = isEmail
    ? !senderEmail
      ? "own"
      : !lead.customerEmail
        ? "customer"
        : null
    : !lead.customerPhone
      ? "phone"
      : null;
  const title = isEmail ? "Send email" : channel === "SMS" ? "Send SMS" : "Send WhatsApp message";
  const ready = !blocker && body.trim() && (!isEmail || subject.trim()) && !send.isPending;
  const apiError = send.error instanceof ApiError ? send.error : null;

  return (
    <Dialog
      open={channel !== null}
      title={title}
      onClose={() => {
        send.reset();
        onClose();
      }}
      footer={
        <button
          type="button"
          className="button-primary"
          disabled={!ready}
          onClick={() => send.mutate()}
        >
          {send.isPending ? "Sending…" : isEmail ? "Send email" : "Record message"}
        </button>
      }
    >
      {!isEmail && (
        <p className="notice" role="status">
          No {channel === "SMS" ? "SMS" : "WhatsApp"} provider is connected yet. This records the
          message on the lead so the team can see it; it is <strong>not sent</strong> to the customer.
        </p>
      )}
      {blocker === "own" && (
        <p className="form-error" role="alert">
          You have no email address on your account, so email cannot be sent from you.{" "}
          <Link to="/account">Add it in My profile</Link>.
        </p>
      )}
      {blocker === "customer" && (
        <p className="form-error" role="alert">
          This lead has no customer email address.
        </p>
      )}
      {blocker === "phone" && (
        <p className="form-error" role="alert">
          This lead has no customer phone number.
        </p>
      )}
      {isEmail && (
        <div className="field">
          <span className="field-label">From</span>
          <div className="readonly-value">
            {senderEmail ? `${senderName} <${senderEmail}>` : "No email on your account"}
          </div>
        </div>
      )}
      <div className="field">
        <span className="field-label">To</span>
        <div className="readonly-value">{to ?? "None"}</div>
      </div>
      {isEmail && (
        <div className="field">
          <label htmlFor="compose-subject">Subject</label>
          <input
            id="compose-subject"
            value={subject}
            maxLength={200}
            onChange={(e) => setSubject(e.target.value)}
          />
        </div>
      )}
      <div className="field">
        {isEmail ? (
          <>
            <span id="compose-body-label" className="field-label">
              Message
            </span>
            {/* A new editor each time the box opens, so a sent email does not stay in it. */}
            <RichTextEditor key={editorKey} labelId="compose-body-label" onChange={setBody} />
          </>
        ) : (
          <>
            <label htmlFor="compose-body">Message</label>
            <textarea
              id="compose-body"
              className="editor"
              value={body}
              maxLength={1600}
              onChange={(e) => setBody(e.target.value)}
            />
          </>
        )}
      </div>
      {apiError && (
        <p className="form-error" role="alert">
          {apiError.message}
        </p>
      )}
    </Dialog>
  );
}
