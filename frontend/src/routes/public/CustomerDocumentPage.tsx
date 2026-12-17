import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { useParams } from "react-router-dom";
import DocumentBlocks from "@/features/documents/DocumentBlocks";
import {
  customerDocumentsApi,
  type Strokes,
} from "@/features/documents/customerDocuments";
import {
  SignatureImage,
  SignaturePad,
} from "@/features/documents/SignaturePad";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import "@/styles/documents.css";

/**
 * The page a customer opens from a link (ADR-120, ADR-123, EP-DOC-020…022). No login, no menu, no
 * staff names: one document, then either the consent box (acknowledge) or name, signature and
 * consent boxes (sign), as the template says, and a printable record of what they did. Any failure reads
 * the same, so a wrong or old link reveals nothing (IDD-R-14).
 */
export default function CustomerDocumentPage() {
  const { token = "" } = useParams();
  const queryClient = useQueryClient();
  const [consent, setConsent] = useState(false);
  const [eSign, setESign] = useState(false);
  const [signerName, setSignerName] = useState("");
  const [strokes, setStrokes] = useState<Strokes>([]);
  const key = ["public-document", token];
  const doc = useQuery({
    queryKey: key,
    queryFn: () => customerDocumentsApi.publicView(token),
    retry: false,
    refetchOnWindowFocus: false,
  });
  const acknowledge = useMutation({
    mutationFn: () => customerDocumentsApi.publicAcknowledge(token),
    onSuccess: (result) => queryClient.setQueryData(key, result),
  });
  const sign = useMutation({
    mutationFn: () =>
      customerDocumentsApi.publicSign(token, {
        consent,
        electronicSignature: eSign,
        signerName: signerName.trim(),
        strokes,
      }),
    onSuccess: (result) => queryClient.setQueryData(key, result),
  });

  useEffect(() => {
    // The link is a credential: keep it out of the window title and other sites' referrers.
    document.title = doc.data
      ? `${doc.data.title} · ${doc.data.dealershipName}`
      : "Your document";
    const meta = document.createElement("meta");
    meta.name = "referrer";
    meta.content = "no-referrer";
    document.head.appendChild(meta);
    const robots = document.createElement("meta");
    robots.name = "robots";
    robots.content = "noindex, nofollow";
    document.head.appendChild(robots);
    return () => {
      meta.remove();
      robots.remove();
    };
  }, [doc.data]);

  if (doc.isLoading) {
    return (
      <main className="cd-public" aria-busy="true">
        <p role="status">Opening your document…</p>
      </main>
    );
  }
  if (doc.isError || !doc.data) {
    const rateLimited =
      doc.error instanceof ApiError && doc.error.status === 429;
    return (
      <main className="cd-public">
        <div className="cd-public-paper">
          <h1>
            {rateLimited
              ? "Please try again shortly"
              : "This link is no longer valid"}
          </h1>
          <p>
            {rateLimited
              ? "This link was opened many times in a short time. Wait a few minutes and try again."
              : "Please contact the dealership and ask for a new link."}
          </p>
        </div>
      </main>
    );
  }

  const d = doc.data;
  // The body usually opens with the title as a heading; the page already shows it as its h1.
  const first = d.blocks[0];
  const blocks =
    first?.kind === "HEADING" &&
    (first.items[0] ?? [])
      .map((s) => s.text)
      .join("")
      .trim()
      .toLowerCase() === d.title.trim().toLowerCase()
      ? d.blocks.slice(1)
      : d.blocks;
  const done = d.status === "ACKNOWLEDGED" || d.status === "SIGNED";
  const points = strokes.reduce((n, s) => n + s.length, 0);
  const readyToSign =
    (!d.consentText || consent) &&
    eSign &&
    signerName.trim().length >= 2 &&
    points >= 10;

  return (
    <main className="cd-public">
      <header className="cd-public-header">
        <p className="cd-public-from">{d.dealershipName}</p>
        <p className="text-subtle">Reference {d.reference}</p>
      </header>
      <article
        className="cd-public-paper doc-paper"
        aria-labelledby="cd-public-title"
      >
        <h1 id="cd-public-title" className="cd-public-title">
          {d.title}
        </h1>
        <DocumentBlocks blocks={blocks} />

        {done && d.receipt && (
          <section className="cd-receipt" aria-labelledby="cd-receipt-title">
            <h2 id="cd-receipt-title">
              {d.status === "SIGNED" ? "Signed" : "Acknowledged"}
            </h2>
            {d.consentText && <p>“{d.consentText}”</p>}
            {d.receipt.signature && (
              <div className="cd-receipt-signature">
                <SignatureImage
                  strokes={d.receipt.signature}
                  name={d.receipt.signerName}
                />
              </div>
            )}
            <dl className="detail-list">
              {d.receipt.signerName && (
                <div>
                  <dt>Signed by</dt>
                  <dd>{d.receipt.signerName}</dd>
                </div>
              )}
              <div>
                <dt>Date and time</dt>
                <dd>{formatDate(d.receipt.at)}</dd>
              </div>
              <div>
                <dt>Reference</dt>
                <dd>{d.receipt.reference}</dd>
              </div>
              <div>
                <dt>Document version</dt>
                <dd>{d.receipt.templateVersionNo}</dd>
              </div>
              <div>
                <dt>Document fingerprint</dt>
                <dd className="cd-mono cd-wrap">{d.receipt.bodySha256}</dd>
              </div>
            </dl>
          </section>
        )}
      </article>

      {!done && d.acknowledgementRequired && (
        <form
          className="cd-public-consent"
          onSubmit={(e) => {
            e.preventDefault();
            acknowledge.mutate();
          }}
        >
          <label className="cd-consent">
            <input
              type="checkbox"
              checked={consent}
              onChange={(e) => setConsent(e.target.checked)}
            />
            <span>{d.consentText}</span>
          </label>
          <button
            type="submit"
            className="button-primary"
            disabled={!consent || acknowledge.isPending}
          >
            I Acknowledge and Authorise
          </button>
          {acknowledge.isError && (
            <p className="form-error" role="alert">
              {acknowledge.error instanceof ApiError
                ? acknowledge.error.problem.detail
                : "That did not work. Please try again."}
            </p>
          )}
        </form>
      )}
      {!done && d.signatureRequired && (
        <form
          className="cd-public-consent cd-sign"
          aria-labelledby="cd-sign-title"
          onSubmit={(e) => {
            e.preventDefault();
            sign.mutate();
          }}
        >
          <h2 id="cd-sign-title" className="cd-sign-title">
            Sign this document
          </h2>
          <div className="field">
            <label htmlFor="cd-signer-name">Your full name</label>
            <input
              id="cd-signer-name"
              autoComplete="name"
              maxLength={160}
              value={signerName}
              onChange={(e) => setSignerName(e.target.value)}
            />
          </div>
          <div className="field">
            <p id="cd-sign-pad-label" className="cd-sign-label">
              Draw your signature in the box with your finger, a pen or the
              mouse
            </p>
            <SignaturePad
              strokes={strokes}
              onChange={setStrokes}
              labelledBy="cd-sign-pad-label"
            />
            <div className="button-row">
              <button
                type="button"
                className="button-ghost"
                disabled={strokes.length === 0}
                onClick={() => setStrokes([])}
              >
                Clear the signature
              </button>
            </div>
          </div>
          {d.consentText && (
            <label className="cd-consent">
              <input
                type="checkbox"
                checked={consent}
                onChange={(e) => setConsent(e.target.checked)}
              />
              <span>{d.consentText}</span>
            </label>
          )}
          <label className="cd-consent">
            <input
              type="checkbox"
              checked={eSign}
              onChange={(e) => setESign(e.target.checked)}
            />
            <span>
              I agree to sign this document electronically. My typed name and
              drawn signature have the same effect as signing it on paper.
            </span>
          </label>
          <button
            type="submit"
            className="button-primary"
            disabled={!readyToSign || sign.isPending}
          >
            Sign and Authorise
          </button>
          {!readyToSign && (
            <p className="text-subtle cd-hint">
              Type your name, draw your signature and tick{" "}
              {d.consentText ? "both boxes" : "the box"} to sign.
            </p>
          )}
          {sign.isError && (
            <p className="form-error" role="alert">
              {sign.error instanceof ApiError
                ? sign.error.problem.detail
                : "That did not work. Please try again."}
            </p>
          )}
        </form>
      )}

      {done && (
        <p className="notice cd-public-consent" role="status">
          Thank you. {d.dealershipName} has been told. You can print or save a
          copy for your records.
        </p>
      )}

      <div className="button-row cd-public-actions">
        <button
          type="button"
          className="button-secondary"
          onClick={() => window.print()}
        >
          Print or save as PDF
        </button>
      </div>
      {!done && d.expiresAt && (
        <p className="text-subtle cd-public-expiry">
          This link works until {formatDate(d.expiresAt)}.
        </p>
      )}
    </main>
  );
}
