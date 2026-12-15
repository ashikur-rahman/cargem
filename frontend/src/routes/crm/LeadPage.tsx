import { useQuery } from "@tanstack/react-query";
import { Link, useParams, useSearchParams } from "react-router-dom";
import { crmApi } from "@/features/crm/api";
import type { CustomerMatch } from "@/features/crm/types";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import ForbiddenPage from "@/routes/errors/ForbiddenPage";
import NotFoundPage from "@/routes/errors/NotFoundPage";

const MATCH_TEXT: Record<CustomerMatch, string> = {
  CREATED: "New customer created from this enquiry",
  MATCHED: "Matched to an existing customer",
  NONE: "No customer yet: the enquiry had no phone or email",
  AMBIGUOUS: "No customer linked: the details matched more than one customer",
};

/**
 * The lead screen (EP-LEAD-002): what the enquiry said, how its customer was resolved, every source
 * that brought it in, and every other enquiry of the same customer (LEAD-R-27).
 */
export default function LeadPage() {
  const { publicId = "" } = useParams();
  const [params] = useSearchParams();
  const lead = useQuery({ queryKey: ["crm", "lead", publicId], queryFn: () => crmApi.lead(publicId) });

  if (lead.isLoading) return <TableSkeleton rows={6} columns={2} />;
  if (lead.error instanceof ApiError && lead.error.isForbidden) return <ForbiddenPage />;
  if (lead.error instanceof ApiError && lead.error.status === 404) return <NotFoundPage />;
  if (lead.isError || !lead.data) {
    return (
      <ErrorState
        message="Could not load this lead."
        onRetry={() => void lead.refetch()}
      />
    );
  }

  const l = lead.data;
  const outcome = params.get("outcome");

  return (
    <main className="page">
      <Link to="/crm/leads" className="back-link">
        Back to leads
      </Link>
      <header className="page-header">
        <div>
          <h1>{l.customerName}</h1>
          <p className="page-subtitle">
            {l.stageLabel} · first source {l.sourceCode}
          </p>
        </div>
      </header>

      {outcome === "ATTACHED" && (
        <div className="notice" role="status">
          This enquiry repeats an open lead for the same customer and vehicle, so it was added to this
          lead as a new source instead of creating a duplicate.
        </div>
      )}
      {outcome === "CREATED" && (
        <div className="notice" role="status">
          New lead created.
        </div>
      )}

      <section className="card">
        <h2>Enquiry</h2>
        <dl className="detail-list">
          <div>
            <dt>Name as received</dt>
            <dd>
              {[l.intakeFirstName, l.intakeLastName].filter(Boolean).join(" ") || (
                <span className="text-subtle">Not given</span>
              )}
            </dd>
          </div>
          <div>
            <dt>Registration as received</dt>
            <dd>{l.vehicleRegistration ?? <span className="text-subtle">Not given</span>}</dd>
          </div>
          <div>
            <dt>In stock</dt>
            <dd>{l.stockVehicleLinked ? "Linked to a stock vehicle" : "No stock match"}</dd>
          </div>
          <div>
            <dt>Customer</dt>
            <dd>
              {l.customerMatch ? MATCH_TEXT[l.customerMatch] : "Recorded before matching existed"}
              {l.customerPublicId && (
                <>
                  {" · "}
                  <Link to={`/crm/customers/${l.customerPublicId}`}>Open customer</Link>
                </>
              )}
            </dd>
          </div>
          <div>
            <dt>Email</dt>
            <dd>{l.customerEmail ?? <span className="text-subtle">None</span>}</dd>
          </div>
          <div>
            <dt>Phone</dt>
            <dd>{l.customerPhone ?? <span className="text-subtle">None</span>}</dd>
          </div>
          <div>
            <dt>Created</dt>
            <dd>{formatDate(l.createdAt)}</dd>
          </div>
        </dl>
      </section>

      <section className="card">
        <h2>Sources on this lead</h2>
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Source</th>
                <th scope="col">Channel</th>
                <th scope="col">When</th>
              </tr>
            </thead>
            <tbody>
              {l.sourceTouches.map((t, i) => (
                <tr key={`${t.touchedAt}-${i}`}>
                  <td>{t.sourceCode}</td>
                  <td>{t.channel}</td>
                  <td>{formatDate(t.touchedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {l.customerEnquiries.length > 0 && (
        <section className="card">
          <h2>All enquiries from this customer</h2>
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Registration</th>
                  <th scope="col">Source</th>
                  <th scope="col">Stage</th>
                  <th scope="col">Status</th>
                  <th scope="col">Created</th>
                </tr>
              </thead>
              <tbody>
                {l.customerEnquiries.map((e) => (
                  <tr key={e.publicId}>
                    <td>
                      {e.publicId === l.publicId ? (
                        <strong>{e.vehicleRegistration ?? "None"} (this lead)</strong>
                      ) : (
                        <Link className="row-link" to={`/crm/leads/${e.publicId}`}>
                          {e.vehicleRegistration ?? "None"}
                        </Link>
                      )}
                    </td>
                    <td>{e.sourceCode}</td>
                    <td>{e.stageCode}</td>
                    <td>{e.open ? "Open" : "Closed"}</td>
                    <td>{formatDate(e.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </main>
  );
}
