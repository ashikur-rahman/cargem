import { useState } from "react";
import { Link } from "react-router-dom";
import Icon from "@/components/ui/Icon";
import TableScroll from "@/components/ui/TableScroll";
import AddLeadCustomerDialog from "@/features/crm/components/AddLeadCustomerDialog";
import EditCustomerDialog from "@/features/crm/components/EditCustomerDialog";
import { SourceChip } from "@/features/crm/components/LeadTags";
import ContactLine from "@/features/crm/components/lead/ContactLine";
import type {
  CustomerDetail,
  CustomerMatch,
  LeadDetail,
} from "@/features/crm/types";
import { formatDate, formatShort } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

const MATCH_TEXT: Record<CustomerMatch, string> = {
  CREATED: "New customer created from this enquiry",
  MATCHED: "Matched to an existing customer",
  NONE: "No customer yet: the enquiry had no phone or email",
  AMBIGUOUS: "No customer linked: the details matched more than one customer",
};

/**
 * The customer at the top of the lead's left panel (ADR-158): who they are and how to reach them, where
 * the enquiry came from, and under "Lead details" what the enquiry said when it arrived.
 */
export default function LeadCustomer({
  lead: l,
  customer,
  isOpen,
  siteName,
}: {
  lead: LeadDetail;
  /** Absent without customers.view, or while the lead has no customer. */
  customer?: CustomerDetail | undefined;
  isOpen: boolean;
  /** The site handling the lead, when the board says it. */
  siteName?: string | undefined;
}) {
  const canCorrect = useCan(P.customersEditDetails);
  // customers.manage alone (a Sales Executive) may fill in what is blank, not change it (ADR-115).
  const canManage = useCan(P.customersManage);
  const canEdit = canCorrect || canManage;
  const editLabel = canCorrect ? "Edit customer details" : "Add missing details";
  const canAddCustomer = canManage && isOpen && !l.customerPublicId;
  const [editing, setEditing] = useState(false);
  const [adding, setAdding] = useState(false);
  const address = customer
    ? [
        customer.addressLine1,
        customer.addressLine2,
        customer.city,
        customer.county,
        customer.postcode,
      ]
        .filter(Boolean)
        .join(", ")
    : "";
  // ADR-135: the source the lead came in on is its primary source, first; then the others.
  const sources = [
    l.sourceCode,
    ...l.sourceTouches.map((t) => t.sourceCode),
  ].filter((s, i, all) => all.indexOf(s) === i);

  return (
    <section className="lw-block" aria-labelledby="enquiry-title">
      <h2 id="enquiry-title" className="visually-hidden">
        Customer profile
      </h2>
      <div className="lw-block-head">
        {/* The name opens the customer's own page, in place of a link beside it (user 30 Dec 12:15). */}
        <p className="lw-name">
          {l.customerPublicId ? (
            <Link
              to={`/crm/customers/${l.customerPublicId}`}
              title="Open this customer's page"
            >
              {l.customerName}
            </Link>
          ) : (
            l.customerName
          )}
        </p>
        {canEdit && customer && (
          <button
            type="button"
            className="icon-button"
            aria-label={editLabel}
            title={editLabel}
            onClick={() => setEditing(true)}
          >
            <Icon name="pencil" size={17} />
          </button>
        )}
        {canAddCustomer && (
          <button
            type="button"
            className="button-secondary lw-small"
            onClick={() => setAdding(true)}
          >
            Add customer details
          </button>
        )}
      </div>
      <ul className="lw-contact">
        <ContactLine label="Phone" value={l.customerPhone} />
        <ContactLine label="Email" value={l.customerEmail} />
        {customer && <ContactLine label="Address" value={address} />}
      </ul>
      <div className="lw-chips">
        {l.doNotContact && (
          <span className="badge badge-danger">Do not contact</span>
        )}
        {sources.map((s, i) => (
          <SourceChip
            key={s}
            code={s}
            primary={i === 0 && sources.length > 1}
            label={i === 0 ? "Source" : undefined}
          />
        ))}
        {siteName && <span className="chip">Location: {siteName}</span>}
      </div>

      <details className="lw-more">
        <summary>
          Lead details
          <span className="text-muted">Created {formatShort(l.createdAt)}</span>
          <Icon name="chevron-down" size={16} />
        </summary>
        <dl className="detail-list">
          <div>
            <dt>Created</dt>
            <dd>{formatDate(l.createdAt)}</dd>
          </div>
          <div>
            <dt>Name as received</dt>
            <dd>
              {[l.intakeFirstName, l.intakeLastName]
                .filter(Boolean)
                .join(" ") || <span className="text-subtle">Not given</span>}
            </dd>
          </div>
          <div>
            <dt>Registration as received</dt>
            <dd>
              {l.receivedRegistration ?? l.vehicleRegistration ?? (
                <span className="text-subtle">Not given</span>
              )}
            </dd>
          </div>
          <div>
            <dt>Customer</dt>
            <dd>
              {l.customerPublicId &&
              (l.customerMatch === "NONE" || l.customerMatch === "AMBIGUOUS")
                ? "Added after the enquiry arrived"
                : l.customerMatch
                  ? MATCH_TEXT[l.customerMatch]
                  : "Recorded before matching existed"}
            </dd>
          </div>
          {customer && customer.contacts.length > 0 && (
            <div>
              <dt>Other phones and emails</dt>
              <dd>{customer.contacts.map((c) => c.value).join(", ")}</dd>
            </div>
          )}
          {l.lostAt && l.notes && (
            <div>
              <dt>Note when marked lost</dt>
              <dd>{l.notes}</dd>
            </div>
          )}
        </dl>
        <h3 id="sources-title">Sources on this lead</h3>
        <TableScroll label="Sources on this lead">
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
                  <td>
                    <SourceChip code={t.sourceCode} />
                  </td>
                  <td>{t.channel}</td>
                  <td>{formatDate(t.touchedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
      </details>

      {canEdit && customer && editing && (
        <EditCustomerDialog
          customer={customer}
          open={editing}
          fillOnly={!canCorrect}
          onClose={() => setEditing(false)}
        />
      )}
      {canAddCustomer && adding && (
        <AddLeadCustomerDialog
          lead={l}
          open={adding}
          onClose={() => setAdding(false)}
        />
      )}
    </section>
  );
}
