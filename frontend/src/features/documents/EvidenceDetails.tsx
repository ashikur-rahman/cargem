import { formatDate } from "@/lib/format";
import { SignatureImage } from "./SignaturePad";
import type { Evidence } from "./customerDocuments";

/** What the customer did and the record kept of it (IDD-R-12, ADR-123). */
export default function EvidenceDetails({
  e,
  open = false,
}: {
  e: Evidence;
  open?: boolean;
}) {
  return (
    <details className="cd-evidence" open={open}>
      <summary>Show the evidence</summary>
      <dl className="detail-list">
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
  );
}
