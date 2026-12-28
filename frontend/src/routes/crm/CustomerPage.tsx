import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import TableScroll from "@/components/ui/TableScroll";
import FollowUps from "@/features/crm/components/FollowUps";
import CustomerContacts from "@/features/crm/components/CustomerContacts";
import EditCustomerDialog from "@/features/crm/components/EditCustomerDialog";
import CustomerDocumentsSection from "@/features/documents/CustomerDocumentsSection";
import { RegPlate } from "@/features/crm/components/LeadTags";
import { useCan, P } from "@/lib/permissions";
import { crmApi } from "@/features/crm/api";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import {
  CustomerAssignments,
  CustomerOrigin,
} from "@/features/crm/components/CustomerHistory";
import ForbiddenPage from "@/routes/errors/ForbiddenPage";
import NotFoundPage from "@/routes/errors/NotFoundPage";

/**
 * Customer 360 (EP-CUST-002): contact details, vehicles of interest, every enquiry and every source
 * that touched the customer. Enquiries and sources are absent for a user without crm.view_lead.
 */
export default function CustomerPage() {
  const { publicId = "" } = useParams();
  const canCorrect = useCan(P.customersEditDetails);
  // customers.manage alone (a Sales Executive) may fill in what is blank, not change it (ADR-115).
  const canManage = useCan(P.customersManage);
  const canEdit = canCorrect || canManage;
  // ADR-137: bookings on this customer, for those who book (a salesperson sees their own).
  const canFollowUp = useCan(P.crmManageActivity);
  const canDiary = useCan(P.diaryUse);
  const canBook = canFollowUp || canDiary;
  const canViewLeads = useCan(P.crmViewLead);
  const [editing, setEditing] = useState(false);
  const customer = useQuery({
    queryKey: ["crm", "customer", publicId],
    queryFn: () => crmApi.customer(publicId),
  });
  const options = useQuery({
    queryKey: ["crm", "options"],
    queryFn: () => crmApi.options(),
  });
  const changes = useQuery({
    queryKey: ["crm", "customer", publicId, "changes"],
    queryFn: () => crmApi.customerChanges(publicId),
  });
  const stageLabel = (code: string) =>
    options.data?.stages.find((s) => s.code === code)?.label ?? code;

  if (customer.isLoading) return <TableSkeleton rows={6} columns={2} />;
  if (customer.error instanceof ApiError && customer.error.isForbidden)
    return <ForbiddenPage />;
  if (customer.error instanceof ApiError && customer.error.status === 404)
    return <NotFoundPage />;
  if (customer.isError || !customer.data) {
    return (
      <ErrorState
        message="Could not load this customer."
        onRetry={() => void customer.refetch()}
      />
    );
  }

  const c = customer.data;
  const name =
    [c.firstName, c.lastName].filter(Boolean).join(" ") ||
    c.companyName ||
    c.mobile ||
    "Customer";
  const address = [c.addressLine1, c.addressLine2, c.city, c.county, c.postcode]
    .filter(Boolean)
    .join(", ");
  const openCount = c.enquiries?.filter((e) => e.open).length ?? 0;

  return (
    <main className="page">
      {canViewLeads ? (
        <Link to="/crm/leads" className="back-link">
          Back to leads
        </Link>
      ) : (
        <Link to="/crm/diary" className="back-link">
          Back to diary
        </Link>
      )}
      <header className="page-header">
        <div>
          <h1>{name}</h1>
          <p className="page-subtitle">
            Customer
            {c.enquiries &&
              ` · ${openCount} open ${openCount === 1 ? "enquiry" : "enquiries"}`}
          </p>
        </div>
        {canEdit && (
          <button
            type="button"
            className="button-secondary"
            onClick={() => setEditing(true)}
          >
            {canCorrect ? "Edit details" : "Add missing details"}
          </button>
        )}
      </header>
      {canEdit && editing && (
        <EditCustomerDialog
          customer={c}
          open={editing}
          fillOnly={!canCorrect}
          onClose={() => setEditing(false)}
        />
      )}

      <section className="card">
        <h2>Contact</h2>
        <dl className="detail-list">
          <div>
            <dt>Email</dt>
            <dd>{c.email ?? <span className="text-subtle">None</span>}</dd>
          </div>
          <div>
            <dt>Mobile</dt>
            <dd>{c.mobile ?? <span className="text-subtle">None</span>}</dd>
          </div>
          <div>
            <dt>Telephone</dt>
            <dd>{c.telephone ?? <span className="text-subtle">None</span>}</dd>
          </div>
          <div>
            <dt>Address</dt>
            <dd>{address || <span className="text-subtle">None</span>}</dd>
          </div>
          <div>
            <dt>Vehicles of interest</dt>
            <dd>
              {c.vrms.length > 0 ? (
                <span className="plate-list">
                  {c.vrms.map((v) => (
                    <RegPlate key={v} vrm={v} />
                  ))}
                </span>
              ) : (
                <span className="text-subtle">None</span>
              )}
            </dd>
          </div>
        </dl>
      </section>

      {canBook && (
        <FollowUps
          target={{
            customerPublicId: publicId,
            name,
            vehicleRegistration: c.vrms[0],
            registrations: c.vrms,
          }}
        />
      )}

      <CustomerContacts customer={c} canEdit={canCorrect} canAdd={canEdit} />

      <CustomerOrigin customer={c} />

      <CustomerDocumentsSection customerPublicId={publicId} />

      {c.enquiries && <CustomerAssignments publicId={publicId} />}

      <section className="card" aria-labelledby="changes-title">
        <h2 id="changes-title">Changes</h2>
        {changes.isError ? (
          <p className="form-error" role="alert">
            Could not load the changes.
          </p>
        ) : !changes.data || changes.data.length === 0 ? (
          <p className="text-muted">
            No changes since this customer was created.
          </p>
        ) : (
          <ol className="history-list">
            {changes.data.map((ch, i) => (
              <li key={`${ch.at}-${i}`}>
                <span className="history-when">{formatDate(ch.at)}</span>
                {ch.what}
                <span className="history-note">by {ch.by}</span>
              </li>
            ))}
          </ol>
        )}
      </section>

      {c.enquiries && (
        <section className="card">
          <h2>Enquiries</h2>
          <TableScroll label="Enquiries">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Registration</th>
                  <th scope="col">First source</th>
                  <th scope="col">Stage</th>
                  <th scope="col">Assigned to</th>
                  <th scope="col">Status</th>
                  <th scope="col">Created</th>
                </tr>
              </thead>
              <tbody>
                {c.enquiries.length === 0 && (
                  <tr>
                    <td colSpan={6} className="text-subtle">
                      No enquiries yet.
                    </td>
                  </tr>
                )}
                {c.enquiries.map((e) => (
                  <tr key={e.publicId}>
                    <td>
                      <Link
                        className="row-link"
                        to={`/crm/leads/${e.publicId}`}
                      >
                        {e.vehicleRegistration ? (
                          <span className="reg-plate">{e.vehicleRegistration}</span>
                        ) : (
                          "None"
                        )}
                      </Link>
                    </td>
                    <td>{e.sourceCode}</td>
                    <td>{stageLabel(e.stageCode)}</td>
                    <td>
                      {e.assignedUserName ?? (
                        <span className="text-subtle">Unassigned</span>
                      )}
                    </td>
                    <td>
                      {e.outcome === "WON"
                        ? "Won"
                        : e.outcome === "LOST"
                          ? "Lost"
                          : e.open
                            ? "Open"
                            : "Closed"}
                    </td>
                    <td>{formatDate(e.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </TableScroll>
        </section>
      )}

      {c.sources && (
        <section className="card">
          <h2>Sources that brought this customer in</h2>
          <TableScroll label="Sources">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Source</th>
                  <th scope="col">Times</th>
                  <th scope="col">First</th>
                  <th scope="col">Latest</th>
                </tr>
              </thead>
              <tbody>
                {c.sources.length === 0 && (
                  <tr>
                    <td colSpan={4} className="text-subtle">
                      No sources recorded.
                    </td>
                  </tr>
                )}
                {c.sources.map((s) => (
                  <tr key={s.sourceCode}>
                    <td>{s.sourceCode}</td>
                    <td>{s.touches}</td>
                    <td>{formatDate(s.firstTouchedAt)}</td>
                    <td>{formatDate(s.lastTouchedAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </TableScroll>
        </section>
      )}
    </main>
  );
}
