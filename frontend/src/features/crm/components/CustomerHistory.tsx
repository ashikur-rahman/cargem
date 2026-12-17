import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { formatDate } from "@/lib/format";
import { describeHandOff, handOffContext, reviewApi } from "@/features/crm/reviews";

type Origin = {
  createdAt?: string | null;
  createdSite?: string | null;
  createdBy?: string | null;
  sites?: string[] | null;
};

/**
 * ADR-117 (meeting §9.7): one profile for the whole dealership. Where it began and which sites have
 * dealt with the customer since. Profiles made before this was recorded say so instead of guessing.
 */
export function CustomerOrigin({ customer }: { customer: { origin?: Origin | null } }) {
  const o = customer.origin;
  if (!o) return null;
  const notRecorded = <span className="text-subtle">Not recorded</span>;
  return (
    <section className="card" aria-labelledby="origin-title">
      <h2 id="origin-title">Profile</h2>
      <dl className="detail-list">
        <div>
          <dt>Created</dt>
          <dd>{o.createdAt ? formatDate(o.createdAt) : notRecorded}</dd>
        </div>
        <div>
          <dt>Created at site</dt>
          <dd>{o.createdSite ?? notRecorded}</dd>
        </div>
        <div>
          <dt>Created by</dt>
          <dd>{o.createdBy ?? (o.createdSite ? "Automatic capture" : notRecorded)}</dd>
        </div>
        <div>
          <dt>Sites dealt with</dt>
          <dd>{o.sites && o.sites.length > 0 ? o.sites.join(", ") : notRecorded}</dd>
        </div>
      </dl>
    </section>
  );
}

/** EP-CUST-007 (ADR-116, meeting §9.4): every hand-off on every enquiry of the customer. */
export function CustomerAssignments({ publicId }: { publicId: string }) {
  const history = useQuery({
    queryKey: ["crm", "customer", publicId, "assignments"],
    queryFn: () => reviewApi.customerAssignments(publicId),
  });
  return (
    <section className="card" aria-labelledby="assignments-title">
      <h2 id="assignments-title">Assignment history</h2>
      {history.isLoading ? (
        <p className="text-muted">Loading…</p>
      ) : history.isError ? (
        <p className="form-error" role="alert">
          Could not load the assignment history.
        </p>
      ) : !history.data || history.data.length === 0 ? (
        <p className="text-muted">No enquiry of this customer has been assigned yet.</p>
      ) : (
        <ol className="history-list">
          {history.data.map((h, i) => (
            <li key={`${h.assignment.assignedAt}-${i}`}>
              <span className="history-when">{formatDate(h.assignment.assignedAt)}</span>
              {describeHandOff(h.assignment)}
              {" · "}
              <Link to={`/crm/leads/${h.leadPublicId}`}>{h.vehicleRegistration ?? "Enquiry"}</Link>
              {handOffContext(h.assignment) && <span className="history-note">{handOffContext(h.assignment)}</span>}
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}
