import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import TableScroll from "@/components/ui/TableScroll";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import { copyText } from "@/lib/browser";
import { P, useCan } from "@/lib/permissions";
import FieldInput from "./FieldInput";
import CustomerUploadsPanel from "./CustomerUploadsPanel";
import DocumentCopyDialog from "./DocumentCopyDialog";
import EvidenceDetails from "./EvidenceDetails";
import IssueDocumentPanel from "./IssueDocumentPanel";
import LinkBox from "./LinkBox";
import {
  CHANNEL_LABEL,
  DOCUMENT_STATUS,
  FINANCE_ACTION,
  FINANCE_STATUS,
  IDD_STATUS,
  customerDocumentsApi,
  openWhatsApp,
  whatsappNumber,
  type Channel,
  type Delivery,
  type Finance,
  type FinanceStatus,
  type Issued,
  type LeadDocuments,
} from "./customerDocuments";
import "@/styles/documents.css";

function messageOf(error: unknown, fallback: string): string {
  return error instanceof ApiError
    ? error.problem.detail || fallback
    : fallback;
}

function DeliveryStatus({ d }: { d: Delivery }) {
  if (d.status === "FAILED") {
    return (
      <span className="badge badge-danger" title={d.failure}>
        Not sent{d.failure ? `: ${d.failure}` : ""}
      </span>
    );
  }
  if (d.status === "QUEUED")
    return <span className="badge badge-muted">Sending…</span>;
  if (d.status === "SHARED")
    return <span className="badge badge-muted">Shared</span>;
  return <span className="badge badge-success">Sent</span>;
}

/** The evidence of an acknowledgement, as it was recorded (IDD-R-8). */
function IddPanel({
  lead,
  card,
  customerPhone,
}: {
  lead: string;
  card: LeadDocuments;
  customerPhone: string | null | undefined;
}) {
  const queryClient = useQueryClient();
  const canGenerate = useCan(P.documentsGenerate);
  const [issued, setIssued] = useState<Issued | null>(null);
  const [copied, setCopied] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  const [reason, setReason] = useState("");
  const idd = card.idd;
  const status = IDD_STATUS[idd.status];
  const current = card.documents.find(
    (d) => d.publicId === idd.documentPublicId,
  );
  const phone = whatsappNumber(customerPhone);

  const send = useMutation({
    mutationFn: (channel: "EMAIL" | "LINK" | "WHATSAPP") =>
      customerDocumentsApi.sendIdd(lead, channel),
    onSuccess: (result, channel) => {
      setIssued(result);
      setCopied(false);
      if (channel === "WHATSAPP" && result.whatsappText) {
        const target = phone ? `https://wa.me/${phone}` : "https://wa.me/";
        window.open(
          `${target}?text=${encodeURIComponent(result.whatsappText)}`,
          "_blank",
          "noopener,noreferrer",
        );
      }
    },
    onSettled: () =>
      void queryClient.invalidateQueries({
        queryKey: ["documents", "lead", lead],
      }),
  });
  const cancel = useMutation({
    mutationFn: () =>
      customerDocumentsApi.cancel(idd.documentPublicId!, reason),
    onSuccess: () => {
      setCancelling(false);
      setReason("");
      setIssued(null);
    },
    onSettled: () =>
      void queryClient.invalidateQueries({
        queryKey: ["documents", "lead", lead],
      }),
  });

  const acknowledged = idd.status === "ACKNOWLEDGED" || idd.status === "SIGNED";
  const outstanding = idd.status === "SENT" || idd.status === "VIEWED";
  const blocked = card.doNotContact
    ? "This customer asked not to be contacted."
    : !card.customerPublicId
      ? "Add the customer's details to this lead first."
      : null;

  async function copy(link: string) {
    setCopied(await copyText(link));
  }

  return (
    <div className="cd-block">
      <div className="cd-row">
        <h3 className="cd-title">Initial Document Disclosure</h3>
        <span className={`badge ${status.tone}`}>{status.label}</span>
      </div>
      {acknowledged && idd.acknowledgedAt && (
        <p className="cd-note">
          The customer gave permission for a credit check on{" "}
          {formatDate(idd.acknowledgedAt)}
          {idd.validUntil && <>, valid until {formatDate(idd.validUntil)}</>}.
          This is not an approval of finance.
        </p>
      )}
      {!acknowledged && (
        <p className="text-subtle cd-note">
          The customer reads the disclosure and gives permission for a credit
          check before a finance application can start.
        </p>
      )}
      {current && (
        <p className="text-subtle cd-meta">
          {current.reference} · version {current.templateVersionNo}
          {current.sentAt && <> · sent {formatDate(current.sentAt)}</>}
          {current.firstViewedAt && (
            <> · opened {formatDate(current.firstViewedAt)}</>
          )}
        </p>
      )}
      {current?.evidence && (
        <EvidenceDetails e={current.evidence} doc={current} />
      )}

      {canGenerate && !acknowledged && (
        <>
          {blocked ? (
            <p className="text-subtle">{blocked}</p>
          ) : (
            <div className="button-row">
              <button
                type="button"
                className="button-primary"
                disabled={send.isPending || !card.hasEmail}
                title={
                  card.hasEmail
                    ? undefined
                    : "This customer has no email address"
                }
                onClick={() => send.mutate("EMAIL")}
              >
                {outstanding ? "Email it again" : "Email the IDD"}
              </button>
              <button
                type="button"
                className="button-secondary"
                disabled={send.isPending}
                onClick={() => send.mutate("LINK")}
              >
                Get a link to copy
              </button>
              <button
                type="button"
                className="button-secondary"
                disabled={send.isPending || !card.hasMobile}
                title={
                  card.hasMobile
                    ? undefined
                    : "This customer has no mobile number"
                }
                onClick={() => send.mutate("WHATSAPP")}
              >
                Open in WhatsApp
              </button>
              {outstanding && (
                <button
                  type="button"
                  className="button-ghost"
                  onClick={() => setCancelling((v) => !v)}
                >
                  Cancel the IDD
                </button>
              )}
            </div>
          )}
          <p className="text-subtle cd-hint">
            WhatsApp is not connected to the system: the button opens WhatsApp
            on your device with the message ready, and you press send. A new
            link replaces the previous one.
          </p>
        </>
      )}
      {send.isError && (
        <p className="form-error" role="alert">
          {messageOf(send.error, "The IDD was not sent.")}
        </p>
      )}
      {issued && send.variables === "EMAIL" && (
        <p className="notice" role="status">
          The IDD link is being emailed from your address. Its delivery shows
          below.
        </p>
      )}
      {issued?.link && (
        <div className="cd-link" role="status">
          <label htmlFor="cd-link-input">
            Secure link for the customer (shown once)
          </label>
          <div className="cd-link-row">
            <input
              id="cd-link-input"
              readOnly
              value={issued.link}
              onFocus={(e) => e.target.select()}
            />
            <button
              type="button"
              className="button-secondary"
              onClick={() => void copy(issued.link!)}
            >
              {copied ? "Copied" : "Copy"}
            </button>
          </div>
          <p className="text-subtle cd-hint">
            Expires{" "}
            {issued.document.expiresAt
              ? formatDate(issued.document.expiresAt)
              : "soon"}
            . Anyone with the link can open this one document, so send it only
            to the customer.
          </p>
        </div>
      )}
      {cancelling && (
        <form
          className="cd-cancel"
          onSubmit={(e) => {
            e.preventDefault();
            cancel.mutate();
          }}
        >
          <div className="field">
            <label htmlFor="cd-cancel-reason">Why is it cancelled?</label>
            <input
              id="cd-cancel-reason"
              value={reason}
              maxLength={300}
              onChange={(e) => setReason(e.target.value)}
            />
          </div>
          <div className="button-row">
            <button
              type="submit"
              className="button-danger"
              disabled={!reason.trim() || cancel.isPending}
            >
              Cancel the IDD and its link
            </button>
          </div>
          {cancel.isError && (
            <p className="form-error" role="alert">
              {messageOf(cancel.error, "Not cancelled.")}
            </p>
          )}
        </form>
      )}
    </div>
  );
}

function FinancePanel({
  lead,
  finance,
  onDecided,
}: {
  lead: string;
  finance: Finance;
  onDecided: (status: FinanceStatus) => void;
}) {
  const queryClient = useQueryClient();
  const canMove = useCan(P.crmMoveLead);
  const [note, setNote] = useState("");
  const move = useMutation({
    mutationFn: (to: FinanceStatus) =>
      customerDocumentsApi.changeFinance(lead, to, finance.version, note),
    onSuccess: (_result, to) => {
      setNote("");
      if (to === "APPROVED" || to === "DECLINED") onDecided(to);
    },
    onSettled: () =>
      void queryClient.invalidateQueries({
        queryKey: ["documents", "lead", lead],
      }),
  });
  const status = FINANCE_STATUS[finance.status];
  const gated = finance.status === "NOT_STARTED" && !finance.canStart;

  return (
    <div className="cd-block">
      <div className="cd-row">
        <h3 className="cd-title">Finance application</h3>
        <span className={`badge ${status.tone}`}>{status.label}</span>
      </div>
      {gated && (
        <p className="text-subtle cd-note">
          Waiting for the customer to acknowledge or sign the Initial Document
          Disclosure. A finance application cannot start before that.
        </p>
      )}
      {canMove && !gated && finance.next.length > 0 && (
        <>
          <div className="field cd-note-field">
            <label htmlFor="cd-finance-note">
              Note{" "}
              <span className="text-subtle">
                (optional, for example the lender)
              </span>
            </label>
            <input
              id="cd-finance-note"
              value={note}
              maxLength={500}
              onChange={(e) => setNote(e.target.value)}
            />
          </div>
          <div className="button-row">
            {finance.next.map((to) => (
              <button
                key={to}
                type="button"
                className={
                  to === "WITHDRAWN" ? "button-ghost" : "button-secondary"
                }
                disabled={move.isPending}
                onClick={() => move.mutate(to)}
              >
                {FINANCE_ACTION[to]}
              </button>
            ))}
          </div>
        </>
      )}
      {move.isError && (
        <p className="form-error" role="alert">
          {messageOf(move.error, "The status was not changed.")}
        </p>
      )}
      {finance.history.length > 0 && (
        <ol className="history-list cd-history">
          {finance.history.map((h, i) => (
            <li key={`${h.changedAt}-${i}`}>
              <span className="history-when">{formatDate(h.changedAt)}</span>
              {FINANCE_STATUS[h.toStatus].label}
              {h.note && <> · {h.note}</>}
              {h.actorName && (
                <span className="history-note">by {h.actorName}</span>
              )}
            </li>
          ))}
        </ol>
      )}
    </div>
  );
}

function MessagePanel({
  lead,
  card,
  preset,
}: {
  lead: string;
  card: LeadDocuments;
  preset: string;
}) {
  const queryClient = useQueryClient();
  const [code, setCode] = useState(preset);
  const [values, setValues] = useState<Record<string, string>>({});
  const option = card.messageOptions.find((o) => o.code === code);
  const send = useMutation({
    mutationFn: () => customerDocumentsApi.sendMessage(lead, code, values),
    onSuccess: () => setValues({}),
    onSettled: () =>
      void queryClient.invalidateQueries({
        queryKey: ["documents", "lead", lead],
      }),
  });
  const missing = option
    ? option.fields.filter((f) => f.required && !(values[f.key] ?? "").trim())
        .length
    : 0;
  const unavailable = card.doNotContact
    ? "This customer asked not to be contacted."
    : !card.hasEmail
      ? "This customer has no email address."
      : null;

  return (
    <form
      className="cd-block"
      onSubmit={(e) => {
        e.preventDefault();
        send.mutate();
      }}
    >
      <h3 className="cd-title">Send a message from a template</h3>
      {unavailable ? (
        <p className="text-subtle">{unavailable}</p>
      ) : (
        <>
          <div className="field">
            <label htmlFor="cd-message">Template</label>
            <select
              id="cd-message"
              value={code}
              onChange={(e) => {
                setCode(e.target.value);
                setValues({});
                send.reset();
              }}
            >
              <option value="">Choose…</option>
              {card.messageOptions.map((o) => (
                <option key={o.code} value={o.code}>
                  {o.name}
                </option>
              ))}
            </select>
          </div>
          {option && option.fields.length > 0 && (
            <div className="tpl-dynamic cd-fields">
              <p className="tpl-eyebrow">Dynamic fields: you must complete</p>
              {option.fields.map((f) => (
                <FieldInput
                  key={f.key}
                  field={f}
                  value={values[f.key] ?? ""}
                  onChange={(v) => setValues({ ...values, [f.key]: v })}
                />
              ))}
            </div>
          )}
          {option && (
            <div className="button-row cd-send">
              {missing === 0 ? (
                <span className="badge badge-success">
                  Required fields completed
                </span>
              ) : (
                <span className="badge badge-warning">
                  {missing} field{missing === 1 ? "" : "s"} still to complete
                </span>
              )}
              <button
                type="submit"
                className="button-primary"
                disabled={missing > 0 || send.isPending}
              >
                Email it to the customer
              </button>
            </div>
          )}
          {send.isError && (
            <p className="form-error" role="alert">
              {messageOf(send.error, "The message was not sent.")}
            </p>
          )}
          {send.isSuccess && (
            <p className="notice" role="status">
              The message is being sent from your address. It is listed below
              and on the lead's conversation.
            </p>
          )}
        </>
      )}
    </form>
  );
}

function SentList({ card }: { card: LeadDocuments }) {
  const rows = [
    ...card.documents.flatMap((d) =>
      d.deliveries.map((x) => ({ ...x, what: `${d.title} (${d.reference})` })),
    ),
    ...card.messages.map((x) => ({
      ...x,
      what:
        card.messageOptions.find((o) => o.code === x.templateCode)?.name ??
        x.subject ??
        x.templateCode,
    })),
  ].sort((a, b) => b.sentAt.localeCompare(a.sentAt));
  if (rows.length === 0) return null;
  return (
    <div className="cd-block">
      <h3 className="cd-title">Sent to the customer</h3>
      <TableScroll label="Sent to the customer">
        <table className="data-table">
          <thead>
            <tr>
              <th scope="col">When</th>
              <th scope="col">What</th>
              <th scope="col">How</th>
              <th scope="col">Status</th>
              <th scope="col">By</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((r, i) => (
              <tr key={`${r.sentAt}-${i}`}>
                <td>{formatDate(r.sentAt)}</td>
                <td>{r.what}</td>
                <td>{CHANNEL_LABEL[r.channel]}</td>
                <td>
                  <DeliveryStatus d={r} />
                </td>
                <td>{r.sentByName}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </TableScroll>
    </div>
  );
}

function DocumentList({
  lead,
  card,
  customerPhone,
}: {
  lead: string;
  card: LeadDocuments;
  customerPhone: string | null | undefined;
}) {
  const queryClient = useQueryClient();
  const canGenerate = useCan(P.documentsGenerate);
  const [open, setOpen] = useState<string | null>(null);
  const [again, setAgain] = useState<Issued | null>(null);
  const resend = useMutation({
    mutationFn: (v: { document: string; channel: Channel }) =>
      customerDocumentsApi.issue(lead, {
        documentPublicId: v.document,
        channel: v.channel,
      }),
    onSuccess: (result, v) => {
      setAgain(result);
      if (v.channel === "WHATSAPP" && result.whatsappText) {
        openWhatsApp(whatsappNumber(customerPhone), result.whatsappText);
      }
    },
    onSettled: () =>
      void queryClient.invalidateQueries({ queryKey: ["documents"] }),
  });
  if (card.documents.length === 0) return null;
  return (
    <div className="cd-block">
      <h3 className="cd-title">Documents issued to this customer</h3>
      <ul className="cd-docs">
        {card.documents.map((d) => {
          const outstanding =
            d.templateCode !== "IDD" &&
            ["PENDING", "SENT", "VIEWED", "EXPIRED"].includes(d.status);
          return (
            <li key={d.publicId}>
              <span className="cd-doc-name">
                {d.title} <span className="text-subtle">{d.reference}</span>
              </span>
              <span className="badge badge-muted">
                {DOCUMENT_STATUS[d.status]}
              </span>
              {d.cancelReason && (
                <span className="text-subtle">Cancelled: {d.cancelReason}</span>
              )}
              <button
                type="button"
                className="button-ghost button-small"
                onClick={() => setOpen(d.publicId)}
              >
                Open
              </button>
              {canGenerate && outstanding && !card.doNotContact && (
                <>
                  {card.hasEmail && (
                    <button
                      type="button"
                      className="button-secondary button-small"
                      disabled={resend.isPending}
                      onClick={() =>
                        resend.mutate({
                          document: d.publicId,
                          channel: "EMAIL",
                        })
                      }
                    >
                      Email it again
                    </button>
                  )}
                  <button
                    type="button"
                    className="button-secondary button-small"
                    disabled={resend.isPending}
                    onClick={() =>
                      resend.mutate({ document: d.publicId, channel: "LINK" })
                    }
                  >
                    New link
                  </button>
                </>
              )}
            </li>
          );
        })}
      </ul>
      {resend.isError && (
        <p className="form-error" role="alert">
          {messageOf(resend.error, "It was not sent again.")}
        </p>
      )}
      {again && resend.variables?.channel === "EMAIL" && (
        <p className="notice" role="status">
          {again.document.reference} is being emailed again. The old link no
          longer works.
        </p>
      )}
      {again?.link && (
        <LinkBox
          id="cd-again-link"
          link={again.link}
          expiresAt={again.document.expiresAt}
          what="this one document"
        />
      )}
      <DocumentCopyDialog
        documentPublicId={open}
        onClose={() => setOpen(null)}
      />
    </div>
  );
}

/**
 * The lead's customer documents and finance card (M-CUSTOMER-DOCUMENTS §3, §5): the IDD and its
 * evidence, the finance application with its IDD gate, template messages, and what was sent.
 */
export default function LeadDocumentsCard({
  leadPublicId,
  customerPhone,
}: {
  leadPublicId: string;
  customerPhone?: string | null | undefined;
}) {
  const canGenerate = useCan(P.documentsGenerate);
  const [preset, setPreset] = useState("");
  const card = useQuery({
    queryKey: ["documents", "lead", leadPublicId],
    queryFn: () => customerDocumentsApi.leadCard(leadPublicId),
  });

  return (
    <section className="card cd-card" aria-labelledby="cd-heading">
      <div className="card-heading">
        <h2 id="cd-heading">Customer documents and finance</h2>
      </div>
      {card.isLoading && <TableSkeleton rows={3} columns={2} />}
      {card.isError && (
        <ErrorState
          message="Could not load the customer's documents."
          onRetry={() => void card.refetch()}
        />
      )}
      {card.data && (
        <>
          <div className="cd-grid">
            <IddPanel
              lead={leadPublicId}
              card={card.data}
              customerPhone={customerPhone}
            />
            {card.data.finance && (
              <FinancePanel
                lead={leadPublicId}
                finance={card.data.finance}
                onDecided={(s) =>
                  setPreset(
                    s === "APPROVED" ? "FINANCE_APPROVED" : "FINANCE_DECLINED",
                  )
                }
              />
            )}
          </div>
          {canGenerate && card.data.customerPublicId && (
            <MessagePanel
              key={preset}
              lead={leadPublicId}
              card={card.data}
              preset={preset}
            />
          )}
          {canGenerate && card.data.customerPublicId && (
            <IssueDocumentPanel
              lead={leadPublicId}
              card={card.data}
              customerPhone={customerPhone}
            />
          )}
          <DocumentList
            lead={leadPublicId}
            card={card.data}
            customerPhone={customerPhone}
          />
          {card.data.customerPublicId && (
            <CustomerUploadsPanel
              customerPublicId={card.data.customerPublicId}
              leadPublicId={card.data.doNotContact ? undefined : leadPublicId}
              hasEmail={card.data.hasEmail}
              hasMobile={card.data.hasMobile}
              customerPhone={customerPhone}
            />
          )}
          <SentList card={card.data} />
        </>
      )}
    </section>
  );
}
