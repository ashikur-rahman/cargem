import { formatDate } from "@/lib/format";
import { SignatureImage } from "./SignaturePad";
import {
  CHANNEL_LABEL,
  type IssuedDocument,
  type Evidence,
} from "./customerDocuments";

/** Where the signed PDF of a completed document is downloaded (EP-DOC-032, ADR-130). */
function signedPdfHref(documentPublicId: string): string {
  return `/api/v1/generated-documents/${documentPublicId}/pdf`;
}

/** The signed PDF as a link; the server makes it once and keeps it with the customer. */
export function SignedPdfLink({
  documentPublicId,
  small = false,
}: {
  documentPublicId: string;
  small?: boolean;
}) {
  return (
    <a
      className={`button-secondary${small ? " button-small" : ""}`}
      href={signedPdfHref(documentPublicId)}
      download
    >
      Download signed PDF
    </a>
  );
}

/**
 * The first time the document reached the customer, and by whom: a send that failed (an email
 * Microsoft 365 refused) is left out; the issuer stands in when nothing was recorded.
 */
function firstSend(doc: IssuedDocument) {
  const sent = doc.deliveries
    .filter((d) => d.status !== "FAILED")
    .sort((a, b) => a.sentAt.localeCompare(b.sentAt))[0];
  return {
    by: sent?.sentByName || doc.issuedByName,
    at: sent?.sentAt ?? doc.sentAt,
    how: sent
      ? `${CHANNEL_LABEL[sent.channel]}${sent.recipient ? ` to ${sent.recipient}` : ""}`
      : undefined,
  };
}

/** What the customer did and the record kept of it (IDD-R-12, ADR-123, ADR-130). */
export default function EvidenceDetails({
  e,
  doc,
  open = false,
}: {
  e: Evidence;
  doc?: IssuedDocument;
  open?: boolean;
}) {
  const send = doc ? firstSend(doc) : undefined;
  return (
    <>
      {doc && (
        <div className="button-row cd-evidence-actions">
          <SignedPdfLink documentPublicId={doc.publicId} small />
        </div>
      )}
      <details className="cd-evidence" open={open}>
        <summary>Show the evidence</summary>
        <dl className="detail-list">
          {send && (
            <>
              <div>
                <dt>Sent by</dt>
                <dd>{send.by}</dd>
              </div>
              <div>
                <dt>Sent</dt>
                <dd>
                  {send.at ? formatDate(send.at) : "Not recorded"}
                  {send.how && <>, {send.how}</>}
                </dd>
              </div>
            </>
          )}
          {doc?.firstViewedAt && (
            <div>
              <dt>First opened by the customer</dt>
              <dd>{formatDate(doc.firstViewedAt)}</dd>
            </div>
          )}
          <div>
            <dt>{e.kind === "SIGNATURE" ? "Signed" : "Acknowledged"}</dt>
            <dd>{formatDate(e.at)}</dd>
          </div>
          <div>
            <dt>IP address</dt>
            <dd>{e.ipAddress ?? "Not recorded"}</dd>
          </div>
          <div>
            <dt>Device</dt>
            <dd className="cd-wrap">{e.userAgent ?? "Not recorded"}</dd>
          </div>
          <div>
            <dt>Template version</dt>
            <dd>{e.templateVersionNo}</dd>
          </div>
          <div>
            <dt>Document fingerprint</dt>
            <dd className="cd-mono cd-wrap">{e.bodySha256}</dd>
          </div>
          <div>
            <dt>Consent shown</dt>
            <dd className="cd-pre">{e.consentText}</dd>
          </div>
          {e.signerName && (
            <div>
              <dt>Name typed</dt>
              <dd>{e.signerName}</dd>
            </div>
          )}
        </dl>
        {e.signature && (
          <div className="cd-evidence-signature">
            <SignatureImage strokes={e.signature} name={e.signerName} />
          </div>
        )}
      </details>
    </>
  );
}
