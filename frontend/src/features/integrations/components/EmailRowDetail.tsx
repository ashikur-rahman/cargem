import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router-dom";
import { ErrorState } from "@/components/feedback/States";
import { emailIntakeApi } from "@/features/integrations/api";
import { REASON_TEXT, OUTCOME_TEXT } from "@/features/integrations/labels";
import AddLeadDialog from "./AddLeadDialog";

/**
 * One received email, opened inside its row (EP-MAIL-003): what was read from it, the message,
 * and the review actions (ADR-109): Add as lead, Delete, Try again.
 */
export default function EmailRowDetail({ id, canAct }: { id: number; canAct: boolean }) {
  const queryClient = useQueryClient();
  const [adding, setAdding] = useState(false);
  const detail = useQuery({
    queryKey: ["integrations", "email", "item", id],
    queryFn: () => emailIntakeApi.item(id),
  });
  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ["integrations", "email"] });
    void queryClient.invalidateQueries({ queryKey: ["crm"] });
  };
  const retry = useMutation({ mutationFn: () => emailIntakeApi.retry(id), onSettled: refresh });
  const dismiss = useMutation({ mutationFn: () => emailIntakeApi.dismiss(id), onSettled: refresh });

  if (detail.isLoading) return <p role="status">Loading…</p>;
  if (detail.isError || !detail.data) {
    return <ErrorState message="Could not load this email." onRetry={() => void detail.refetch()} />;
  }
  const d = detail.data;
  const x = d.extracted;
  const found = x
    ? [
        [x.firstName, x.lastName].filter(Boolean).join(" "),
        x.email,
        x.phone,
        x.vehicleRegistration && `Reg ${x.vehicleRegistration}`,
        x.reference && `Ref ${x.reference}`,
      ]
        .filter(Boolean)
        .join(" · ")
    : "";
  const open = d.item.state === "NEEDS_REVIEW" || d.item.state === "FAILED";
  const error = retry.error ?? dismiss.error;

  return (
    <div className="email-detail">
      <dl className="email-detail-facts">
        <div>
          <dt>From</dt>
          <dd>{d.sender ?? "—"}</dd>
        </div>
        {d.forwarded && (
          <div>
            <dt>Forwarded from</dt>
            <dd>{d.originalSender ?? "Could not tell"}</dd>
          </div>
        )}
        <div>
          <dt>Result</dt>
          <dd>
            {d.item.state === "IMPORTED"
              ? OUTCOME_TEXT[d.item.leadOutcome ?? "CREATED"]
              : d.item.state === "IGNORED"
                ? "Deleted after review"
                : (REASON_TEXT[d.item.reason ?? ""] ?? d.item.reason)}
            {d.attempts > 1 && <span className="text-subtle"> (tried {d.attempts} times)</span>}
          </dd>
        </div>
        {d.existingCustomers && d.existingCustomers.length > 0 && (
          <div>
            <dt>Already a customer</dt>
            <dd>
              {d.existingCustomers.map((c, i) => (
                <span key={c.publicId}>
                  {i > 0 && ", "}
                  <Link className="row-link" to={`/crm/customers/${c.publicId}`}>
                    {c.name || "Unnamed customer"}
                  </Link>
                </span>
              ))}
            </dd>
          </div>
        )}
        <div>
          <dt>Found</dt>
          <dd>{found || <span className="text-subtle">No name, phone or email found</span>}</dd>
        </div>
      </dl>
      <div className="detail-actions">
        {d.item.leadPublicId && (
          <Link className="button-primary" to={`/crm/leads/${d.item.leadPublicId}`}>
            Open lead
          </Link>
        )}
        {canAct && open && (
          <>
            <button type="button" className="button-primary" onClick={() => setAdding(true)}>
              Add as lead
            </button>
            <button
              type="button"
              className="button-secondary"
              disabled={retry.isPending}
              onClick={() => retry.mutate()}
            >
              {retry.isPending ? "Trying…" : "Try again"}
            </button>
            <button
              type="button"
              className="button-danger"
              disabled={dismiss.isPending}
              onClick={() => {
                if (window.confirm("Delete this email from the list? It is not a lead.")) dismiss.mutate();
              }}
            >
              {dismiss.isPending ? "Deleting…" : "Delete"}
            </button>
          </>
        )}
      </div>
      {error && (
        <p className="form-error" role="alert">
          {error instanceof Error ? error.message : "That did not work."}
        </p>
      )}
      <pre className="email-text">{d.text ?? "No readable text."}</pre>
      {adding && <AddLeadDialog detail={d} open={adding} onClose={() => setAdding(false)} />}
    </div>
  );
}
