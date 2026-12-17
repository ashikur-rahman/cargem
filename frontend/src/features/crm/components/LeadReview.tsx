import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { useCan, P } from "@/lib/permissions";
import { formatDate } from "@/lib/format";
import { REVIEW_KEY as KEY, reviewApi, useReviewDue } from "@/features/crm/reviews";


/**
 * The manager's notice that leads have passed 48 hours without a reservation or deposit (ADR-118,
 * MD-07). Shown on My day and the dashboard; nothing here reassigns a lead.
 */
export function ReviewDueNotice() {
  const canSee = useCan(P.crmAssignLead);
  const due = useReviewDue(canSee);
  const count = due.data?.length ?? 0;
  if (!canSee || count === 0) return null;
  return (
    <div className="notice notice-warning" role="status">
      <strong>
        {count === 1 ? "1 lead has" : `${count} leads have`} passed 48 hours without a reservation or deposit.
      </strong>{" "}
      <a href="#review-title">Review them</a>
    </div>
  );
}

/** The list a manager works through: each lead, who holds it, for how long, and a Reviewed button. */
export function ReviewDueCard({ limit }: { limit?: number }) {
  const canSee = useCan(P.crmAssignLead);
  const queryClient = useQueryClient();
  const due = useReviewDue(canSee);
  const review = useMutation({
    mutationFn: (publicId: string) => reviewApi.review(publicId),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: KEY }),
  });
  if (!canSee) return null;
  const items = limit ? (due.data ?? []).slice(0, limit) : (due.data ?? []);
  return (
    <section className="card" aria-labelledby="review-title">
      <div className="card-heading">
        <h2 id="review-title">48-hour review</h2>
        {due.data && due.data.length > 0 && <span className="badge badge-warning">{due.data.length}</span>}
      </div>
      <p className="text-muted">
        Leads held 48 hours or more without reaching Reserved / Deposit. Nothing is reassigned automatically; open the
        lead to reassign it, or mark it reviewed.
      </p>
      {due.isLoading ? (
        <p className="text-muted">Loading…</p>
      ) : due.isError ? (
        <p className="form-error" role="alert">
          Could not load the leads due for review.
        </p>
      ) : items.length === 0 ? (
        <p className="text-muted">No lead is waiting for review.</p>
      ) : (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Lead</th>
                <th scope="col">Salesperson</th>
                <th scope="col">Held</th>
                <th scope="col">Stage</th>
                <th scope="col">Action</th>
              </tr>
            </thead>
            <tbody>
              {items.map((r) => (
                <tr key={r.publicId}>
                  <td>
                    <Link to={`/crm/leads/${r.publicId}`}>{r.name}</Link>
                    {r.vehicleRegistration && <span className="text-muted"> · {r.vehicleRegistration}</span>}
                    {r.siteName && <span className="text-muted"> · {r.siteName}</span>}
                  </td>
                  <td>{r.assignedUserName}</td>
                  <td title={`Since ${formatDate(r.heldSince)}`}>
                    <span className="badge badge-warning">{holdText(r.hoursHeld)}</span>
                  </td>
                  <td>{r.stageLabel}</td>
                  <td>
                    <button
                      type="button"
                      className="button-secondary"
                      disabled={review.isPending}
                      onClick={() => review.mutate(r.publicId)}
                    >
                      Reviewed
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {limit && due.data && due.data.length > limit && (
        <p>
          <Link to="/crm/my-day#review-title">All {due.data.length} leads due for review</Link>
        </p>
      )}
    </section>
  );
}

function holdText(hours: number): string {
  if (hours < 72) return `${hours} h`;
  const days = Math.floor(hours / 24);
  return `${days} days`;
}
