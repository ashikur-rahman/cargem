import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { ApiError } from "@/lib/api-client";
import FieldInput from "./FieldInput";
import LinkBox from "./LinkBox";
import {
  customerDocumentsApi,
  openWhatsApp,
  whatsappNumber,
  type Channel,
  type Issued,
  type LeadDocuments,
} from "./customerDocuments";

function messageOf(error: unknown, fallback: string): string {
  return error instanceof ApiError
    ? error.problem.detail || fallback
    : fallback;
}

/**
 * Issue a reservation confirmation, deposit receipt, collection confirmation or other document from
 * the lead (DOC-01..10, EP-DOC-017). The salesperson completes the template's fields; the customer
 * opens it through a link and acknowledges or signs it, as the template says.
 */
export default function IssueDocumentPanel({
  lead,
  card,
  customerPhone,
}: {
  lead: string;
  card: LeadDocuments;
  customerPhone: string | null | undefined;
}) {
  const queryClient = useQueryClient();
  const [code, setCode] = useState("");
  const [values, setValues] = useState<Record<string, string>>({});
  const [issued, setIssued] = useState<Issued | null>(null);
  const option = card.documentOptions.find((o) => o.code === code);
  const phone = whatsappNumber(customerPhone);

  const issue = useMutation({
    mutationFn: (channel: Channel) =>
      customerDocumentsApi.issue(lead, { templateCode: code, values, channel }),
    onSuccess: (result, channel) => {
      setIssued(result);
      setValues({});
      if (channel === "WHATSAPP" && result.whatsappText) {
        openWhatsApp(phone, result.whatsappText);
      }
    },
    onSettled: () =>
      void queryClient.invalidateQueries({ queryKey: ["documents"] }),
  });

  const missing = option
    ? option.fields.filter((f) => f.required && !(values[f.key] ?? "").trim())
        .length
    : 0;
  const blocked = card.doNotContact
    ? "This customer asked not to be contacted."
    : !card.customerPublicId
      ? "Add the customer's details to this lead first."
      : null;
  const usable = card.documentOptions.filter((o) => !o.unavailableReason);
  const unavailable = card.documentOptions.filter((o) => o.unavailableReason);

  return (
    <div className="cd-block">
      <h3 className="cd-title">Issue a document</h3>
      {blocked ? (
        <p className="text-subtle">{blocked}</p>
      ) : (
        <>
          <div className="field">
            <label htmlFor="cd-issue">Document</label>
            <select
              id="cd-issue"
              value={code}
              onChange={(e) => {
                setCode(e.target.value);
                setValues({});
                setIssued(null);
                issue.reset();
              }}
            >
              <option value="">Choose…</option>
              {usable.map((o) => (
                <option key={o.code} value={o.code}>
                  {o.name}
                </option>
              ))}
            </select>
          </div>
          {unavailable.length > 0 && (
            <ul className="cd-unavailable text-subtle">
              {unavailable.map((o) => (
                <li key={o.code}>
                  {o.name}: {o.unavailableReason}
                </li>
              ))}
            </ul>
          )}
          {option && (
            <p className="text-subtle cd-hint">
              The customer{" "}
              {option.signatureRequired
                ? "signs it online (typed name and drawn signature)"
                : option.acknowledgementRequired
                  ? "confirms they have read it"
                  : "receives it to read"}
              . Its reference is given when it is issued.
            </p>
          )}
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
                type="button"
                className="button-primary"
                disabled={missing > 0 || issue.isPending || !card.hasEmail}
                title={
                  card.hasEmail
                    ? undefined
                    : "This customer has no email address"
                }
                onClick={() => issue.mutate("EMAIL")}
              >
                Email it
              </button>
              <button
                type="button"
                className="button-secondary"
                disabled={missing > 0 || issue.isPending}
                onClick={() => issue.mutate("LINK")}
              >
                Get a link to copy
              </button>
              <button
                type="button"
                className="button-secondary"
                disabled={missing > 0 || issue.isPending || !card.hasMobile}
                title={
                  card.hasMobile
                    ? undefined
                    : "This customer has no mobile number"
                }
                onClick={() => issue.mutate("WHATSAPP")}
              >
                Open in WhatsApp
              </button>
            </div>
          )}
        </>
      )}
      {issue.isError && (
        <p className="form-error" role="alert">
          {messageOf(issue.error, "The document was not issued.")}
        </p>
      )}
      {issued && (
        <p className="notice" role="status">
          {issued.document.title} {issued.document.reference} was issued
          {issue.variables === "EMAIL"
            ? " and is being emailed from your address"
            : ""}
          .
        </p>
      )}
      {issued?.link && (
        <LinkBox
          id="cd-issue-link"
          link={issued.link}
          expiresAt={issued.document.expiresAt}
          what="this one document"
        />
      )}
    </div>
  );
}
