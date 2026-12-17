import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import { P, useCan } from "@/lib/permissions";
import LinkBox from "./LinkBox";
import {
  FILE_STATUS,
  ITEM_STATUS,
  REJECT_REASON,
  customerDocumentsApi,
  openWhatsApp,
  whatsappNumber,
  type Channel,
  type CustomerFile,
  type RejectReason,
  type RequestIssued,
  type RequestType,
} from "./customerDocuments";

function messageOf(error: unknown, fallback: string): string {
  return error instanceof ApiError
    ? error.problem.detail || fallback
    : fallback;
}

function size(bytes: number): string {
  return bytes >= 1048576
    ? `${(bytes / 1048576).toFixed(1)} MB`
    : `${Math.max(1, Math.round(bytes / 1024))} KB`;
}

/** Ask the customer for documents and send the upload link (EP-DOC-023). Needs a lead. */
function RequestForm({
  customer,
  lead,
  types,
  hasEmail,
  hasMobile,
  phone,
}: {
  customer: string;
  lead: string;
  types: RequestType[];
  hasEmail: boolean;
  hasMobile: boolean;
  phone: string | null;
}) {
  const queryClient = useQueryClient();
  const [chosen, setChosen] = useState<string[]>([]);
  const [message, setMessage] = useState("");
  const [issued, setIssued] = useState<RequestIssued | null>(null);
  const send = useMutation({
    mutationFn: (channel: Channel) =>
      customerDocumentsApi.requestDocuments(customer, {
        leadPublicId: lead,
        types: chosen,
        channel,
        ...(message.trim() ? { message: message.trim() } : {}),
      }),
    onSuccess: (result, channel) => {
      setIssued(result);
      setChosen([]);
      setMessage("");
      if (channel === "WHATSAPP" && result.whatsappText) {
        openWhatsApp(phone, result.whatsappText);
      }
    },
    onSettled: () =>
      void queryClient.invalidateQueries({ queryKey: ["documents"] }),
  });
  const none = chosen.length === 0;
  return (
    <div className="cd-block">
      <h3 className="cd-title">Ask the customer for documents</h3>
      <fieldset className="cd-types">
        <legend className="text-subtle">What do you need?</legend>
        {types.map((t) => (
          <label key={t.code} className="cd-consent">
            <input
              type="checkbox"
              checked={chosen.includes(t.code)}
              onChange={(e) =>
                setChosen(
                  e.target.checked
                    ? [...chosen, t.code]
                    : chosen.filter((c) => c !== t.code),
                )
              }
            />
            {t.label}
          </label>
        ))}
      </fieldset>
      <div className="field">
        <label htmlFor="cd-request-message">
          Note for the customer (optional)
        </label>
        <input
          id="cd-request-message"
          value={message}
          maxLength={500}
          onChange={(e) => setMessage(e.target.value)}
        />
      </div>
      <div className="button-row">
        <button
          type="button"
          className="button-primary"
          disabled={none || send.isPending || !hasEmail}
          title={hasEmail ? undefined : "This customer has no email address"}
          onClick={() => send.mutate("EMAIL")}
        >
          Email the upload link
        </button>
        <button
          type="button"
          className="button-secondary"
          disabled={none || send.isPending}
          onClick={() => send.mutate("LINK")}
        >
          Get a link to copy
        </button>
        <button
          type="button"
          className="button-secondary"
          disabled={none || send.isPending || !hasMobile}
          title={hasMobile ? undefined : "This customer has no mobile number"}
          onClick={() => send.mutate("WHATSAPP")}
        >
          Open in WhatsApp
        </button>
      </div>
      {send.isError && (
        <p className="form-error" role="alert">
          {messageOf(send.error, "The request was not sent.")}
        </p>
      )}
      {issued && send.variables === "EMAIL" && (
        <p className="notice" role="status">
          The upload link is being emailed from your address.
        </p>
      )}
      {issued?.link && (
        <LinkBox
          id="cd-upload-link"
          link={issued.link}
          expiresAt={issued.request.linkExpiresAt}
          what="this upload page"
        />
      )}
    </div>
  );
}

/** Accept, reject with a reason the customer sees, or change the type of one file (EP-DOC-026). */
function ReviewRow({
  file,
  types,
  canVerify,
  onDone,
}: {
  file: CustomerFile;
  types: RequestType[];
  canVerify: boolean;
  onDone: () => void;
}) {
  const [rejecting, setRejecting] = useState(false);
  const [reason, setReason] = useState<RejectReason | "">("");
  const [note, setNote] = useState("");
  const review = useMutation({
    mutationFn: (body: Parameters<typeof customerDocumentsApi.review>[1]) =>
      customerDocumentsApi.review(file.publicId, body),
    onSuccess: () => {
      setRejecting(false);
      setReason("");
      setNote("");
    },
    onSettled: onDone,
  });
  const status = FILE_STATUS[file.status];
  const checking = file.status === "UNDER_REVIEW";
  return (
    <li className="cd-file">
      <div className="cd-file-row">
        <span className="cd-doc-name">
          {file.typeLabel}{" "}
          <span className="text-subtle">
            {file.fileName} · {size(file.sizeBytes)} · received{" "}
            {formatDate(file.uploadedAt)}
          </span>
        </span>
        <span className={`badge ${status.tone}`}>{status.label}</span>
        <a
          className="button-secondary button-small"
          href={`/api/v1/files/${file.fileId}`}
          onClick={() => window.setTimeout(onDone, 800)}
        >
          Open
        </a>
        {canVerify && checking && (
          <>
            <button
              type="button"
              className="button-primary button-small"
              disabled={review.isPending}
              onClick={() =>
                review.mutate({ action: "ACCEPT", version: file.version })
              }
            >
              Accept
            </button>
            <button
              type="button"
              className="button-ghost button-small"
              onClick={() => setRejecting((v) => !v)}
            >
              Reject
            </button>
          </>
        )}
        {canVerify &&
          file.status !== "ACCEPTED" &&
          file.status !== "REJECTED" && (
            <label className="cd-reclassify">
              <span className="visually-hidden">
                Change the type of {file.fileName}
              </span>
              <select
                value={file.typeCode}
                disabled={review.isPending}
                onChange={(e) =>
                  review.mutate({
                    action: "RECLASSIFY",
                    typeCode: e.target.value,
                    version: file.version,
                  })
                }
              >
                {types.map((t) => (
                  <option key={t.code} value={t.code}>
                    {t.label}
                  </option>
                ))}
              </select>
            </label>
          )}
      </div>
      {canVerify && file.status === "UPLOADED" && (
        <p className="text-subtle cd-hint">Open it to start checking it.</p>
      )}
      {file.status === "REJECTED" && file.rejectReason && (
        <p className="text-subtle cd-hint">
          Rejected: {REJECT_REASON[file.rejectReason]}
          {file.rejectNote && <> ({file.rejectNote})</>}
          {file.reviewedByName && <> by {file.reviewedByName}</>}
        </p>
      )}
      {file.status === "ACCEPTED" && file.reviewedByName && file.reviewedAt && (
        <p className="text-subtle cd-hint">
          Accepted by {file.reviewedByName} on {formatDate(file.reviewedAt)}
        </p>
      )}
      {rejecting && (
        <form
          className="cd-cancel"
          onSubmit={(e) => {
            e.preventDefault();
            if (!reason) return;
            review.mutate({
              action: "REJECT",
              reason,
              version: file.version,
              ...(note.trim() ? { note: note.trim() } : {}),
            });
          }}
        >
          <div className="field">
            <label htmlFor={`cd-reject-${file.publicId}`}>
              Why? The customer sees this reason.
            </label>
            <select
              id={`cd-reject-${file.publicId}`}
              value={reason}
              onChange={(e) => setReason(e.target.value as RejectReason)}
            >
              <option value="">Choose…</option>
              {(Object.keys(REJECT_REASON) as RejectReason[]).map((r) => (
                <option key={r} value={r}>
                  {REJECT_REASON[r]}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor={`cd-reject-note-${file.publicId}`}>
              Note for the team (not shown to the customer)
            </label>
            <input
              id={`cd-reject-note-${file.publicId}`}
              value={note}
              maxLength={500}
              onChange={(e) => setNote(e.target.value)}
            />
          </div>
          <div className="button-row">
            <button
              type="submit"
              className="button-danger"
              disabled={
                !reason ||
                (reason === "OTHER" && !note.trim()) ||
                review.isPending
              }
            >
              Reject and ask for it again
            </button>
          </div>
        </form>
      )}
      {review.isError && (
        <p className="form-error" role="alert">
          {messageOf(review.error, "Not saved.")}
        </p>
      )}
    </li>
  );
}

/**
 * Documents the customer uploaded and the requests for them (M-CUSTOMER-DOCUMENTS §7, ADR-124).
 * Uploaded ID is restricted: without permission the section says so rather than showing an empty
 * list (PROF-R-3). With a lead, staff can also ask for documents from here.
 */
export default function CustomerUploadsPanel({
  customerPublicId,
  leadPublicId,
  hasEmail = false,
  hasMobile = false,
  customerPhone,
}: {
  customerPublicId: string;
  leadPublicId?: string | undefined;
  hasEmail?: boolean;
  hasMobile?: boolean;
  customerPhone?: string | null | undefined;
}) {
  const queryClient = useQueryClient();
  const canGenerate = useCan(P.documentsGenerate);
  const uploads = useQuery({
    queryKey: ["documents", "uploads", customerPublicId],
    queryFn: () => customerDocumentsApi.uploads(customerPublicId),
  });
  const cancel = useMutation({
    mutationFn: (request: string) =>
      customerDocumentsApi.cancelRequest(request, "Cancelled by staff"),
    onSettled: () =>
      void queryClient.invalidateQueries({ queryKey: ["documents"] }),
  });
  const refresh = () =>
    void queryClient.invalidateQueries({
      queryKey: ["documents", "uploads", customerPublicId],
    });

  if (uploads.isLoading) return <TableSkeleton rows={2} columns={2} />;
  if (uploads.isError || !uploads.data) {
    return (
      <ErrorState
        message="Could not load the customer's uploads."
        onRetry={() => void uploads.refetch()}
      />
    );
  }
  const u = uploads.data;
  const open = u.requests.filter((r) => r.status === "OPEN");
  return (
    <div className="cd-uploads">
      {canGenerate && leadPublicId && (
        <RequestForm
          customer={customerPublicId}
          lead={leadPublicId}
          types={u.types}
          hasEmail={hasEmail}
          hasMobile={hasMobile}
          phone={whatsappNumber(customerPhone)}
        />
      )}
      <div className="cd-block">
        <h3 className="cd-title">Documents requested</h3>
        {u.requests.length === 0 ? (
          <p className="text-subtle">No documents have been asked for yet.</p>
        ) : (
          <ul className="cd-docs">
            {u.requests.map((r) => (
              <li key={r.publicId} className="cd-request">
                <span className="cd-doc-name">
                  Asked {formatDate(r.createdAt)} by {r.createdByName}
                  {r.status === "OPEN" && r.linkExpiresAt && (
                    <span className="text-subtle">
                      {" "}
                      · link works until {formatDate(r.linkExpiresAt)}
                    </span>
                  )}
                </span>
                <span className="cd-request-items">
                  {r.items.map((i) => (
                    <span
                      key={i.publicId}
                      className={`badge ${ITEM_STATUS[i.status].tone}`}
                    >
                      {i.label}: {ITEM_STATUS[i.status].label}
                    </span>
                  ))}
                </span>
                {r.status !== "OPEN" && (
                  <span className="badge badge-muted">
                    {r.status === "COMPLETED" ? "Complete" : "Cancelled"}
                  </span>
                )}
                {canGenerate && open.includes(r) && (
                  <button
                    type="button"
                    className="button-ghost button-small"
                    disabled={cancel.isPending}
                    onClick={() => cancel.mutate(r.publicId)}
                  >
                    Cancel the request
                  </button>
                )}
              </li>
            ))}
          </ul>
        )}
      </div>
      <div className="cd-block">
        <h3 className="cd-title">Uploaded by the customer</h3>
        {u.filesRestricted ? (
          <p className="notice" role="status">
            You do not have permission to see documents customers upload, such
            as driving licences. Ask a manager if you need one.
          </p>
        ) : !u.files || u.files.length === 0 ? (
          <p className="text-subtle">Nothing uploaded yet.</p>
        ) : (
          <ul className="cd-docs">
            {u.files.map((f) => (
              <ReviewRow
                key={`${f.publicId}-${f.version}`}
                file={f}
                types={u.types}
                canVerify={u.canVerify}
                onDone={refresh}
              />
            ))}
          </ul>
        )}
        {!u.filesRestricted && (
          <p className="text-subtle cd-hint">
            Every time a file is opened it is recorded. Files download to your
            device; delete the copy when you have finished with it.
          </p>
        )}
      </div>
    </div>
  );
}
