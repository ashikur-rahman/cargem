import { useMutation } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import { crmApi } from "@/features/crm/api";
import type { LeadDetail } from "@/features/crm/types";
import { openWhatsApp, whatsappNumber } from "@/features/documents/customerDocuments";
import { ApiError } from "@/lib/api-client";
import { useSession } from "@/lib/permissions";
import RichTextEditor from "./RichTextEditor";

export type ComposeChannel = "EMAIL" | "SMS" | "WHATSAPP";

/**
 * Writes an email, an SMS or a WhatsApp message on a lead (M-CRM §8.1). Email goes from the
 * salesperson's own address (ADR-085); without one the dialog says so and links to My profile
 * (CRM-R-103). SMS and WhatsApp have no provider yet, so the dialog records the message and says that
 * it was not sent. On the lead's page a WhatsApp message can also be opened in WhatsApp itself, for the
 * salesperson to send from there (ADR-158).
 */
export default function ComposeDialog({
  lead,
  channel,
  replySubject,
  withWhatsApp = false,
  onClose,
  onSent,
}: {
  lead: LeadDetail;
  /** What is being written; null while the dialog is closed. */
  channel: ComposeChannel | null;
  /** The subject of the email being answered. */
  replySubject?: string | undefined;
  /** Offers "Open in WhatsApp" beside recording the message. */
  withWhatsApp?: boolean;
  onClose: () => void;
  onSent: () => void;
}) {
  const { user } = useSession();
  const [subject, setSubject] = useState("");
  const [body, setBody] = useState("");
  const [editorKey, setEditorKey] = useState(0);
  const send = useMutation({
    mutationFn: (to: ComposeChannel) =>
      crmApi.addMessage(lead.publicId, {
        channel: to,
        subject: to === "EMAIL" ? subject.trim() : undefined,
        body: body.trim(),
      }),
    onSuccess: () => {
      setSubject("");
      setBody("");
      setEditorKey((k) => k + 1);
      onSent();
    },
  });

  useEffect(() => {
    if (channel === "EMAIL" && replySubject)
      setSubject(/^re:/i.test(replySubject) ? replySubject : `Re: ${replySubject}`);
  }, [channel, replySubject]);

  const isEmail = channel === "EMAIL";
  const isWhatsApp = channel === "WHATSAPP";
  const to = isEmail ? lead.customerEmail : lead.customerPhone;
  const blocker = isEmail
    ? !user.email
      ? "own"
      : !lead.customerEmail
        ? "customer"
        : null
    : !lead.customerPhone
      ? "phone"
      : null;
  const title = isEmail ? "Send email" : channel === "SMS" ? "Send SMS" : "Send WhatsApp message";
  const ready = !blocker && body.trim() && (!isEmail || subject.trim()) && !send.isPending;
  const offerWhatsApp = isWhatsApp && withWhatsApp && !blocker;
  const apiError = send.error instanceof ApiError ? send.error : null;

  function close() {
    send.reset();
    // The email editor starts empty each time it opens, so what was typed before must not stay behind
    // it unseen and go out with the next email.
    if (isEmail) {
      setSubject("");
      setBody("");
    }
    onClose();
  }

  return (
    <Dialog
      open={channel !== null}
      title={title}
      onClose={close}
      footer={
        <>
          <button
            type="button"
            className={offerWhatsApp ? "button-secondary" : "button-primary"}
            disabled={!ready}
            onClick={() => channel && send.mutate(channel)}
          >
            {send.isPending ? "Sending…" : isEmail ? "Send email" : "Record message"}
          </button>
          {offerWhatsApp && (
            <button
              type="button"
              className="button-primary compose-whatsapp"
              disabled={!ready}
              onClick={() => {
                // In the click itself: a browser stops a window opened any later.
                openWhatsApp(whatsappNumber(lead.customerPhone), body.trim());
                send.mutate("WHATSAPP");
              }}
            >
              <Icon name="message-circle" size={16} /> Open in WhatsApp and record
            </button>
          )}
        </>
      }
    >
      {!isEmail && (
        <p className="notice" role="status">
          No {channel === "SMS" ? "SMS" : "WhatsApp"} provider is connected yet. This records the
          message on the lead so the team can see it; it is <strong>not sent</strong> to the customer.
          {offerWhatsApp &&
            " “Open in WhatsApp” also opens WhatsApp on this device with your text, for you to send there."}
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
            {user.email
              ? `${user.firstName} ${user.lastName} <${user.email}>`
              : "No email on your account"}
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
