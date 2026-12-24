import { useQuery } from "@tanstack/react-query";
import { useMemo, useState } from "react";
import TableScroll from "@/components/ui/TableScroll";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { formatDate } from "@/lib/format";
import CustomerUploadsPanel from "./CustomerUploadsPanel";
import DocumentCopyDialog from "./DocumentCopyDialog";
import { SignedPdfLink } from "./EvidenceDetails";
import {
  CHANNEL_LABEL,
  DOCUMENT_STATUS,
  FINANCE_STATUS,
  IDD_STATUS,
  customerDocumentsApi,
  type CustomerDocuments,
  type DocumentStatus,
} from "./customerDocuments";
import "@/styles/documents.css";

type Tab = "consent" | "issued" | "signed" | "uploads" | "history";

const TABS: { id: Tab; label: string }[] = [
  { id: "consent", label: "Finance and consent" },
  { id: "issued", label: "Issued documents" },
  { id: "signed", label: "Signed receipts" },
  { id: "uploads", label: "Uploaded documents" },
  { id: "history", label: "Communication history" },
];

function Consent({ data }: { data: CustomerDocuments }) {
  const idd = data.idd;
  return (
    <div className="cd-block">
      <p>
        <span className={`badge ${IDD_STATUS[idd.status].tone}`}>
          IDD: {IDD_STATUS[idd.status].label}
        </span>
      </p>
      {(idd.status === "ACKNOWLEDGED" || idd.status === "SIGNED") &&
      idd.acknowledgedAt ? (
        <p className="cd-note">
          Permission for a credit check given on{" "}
          {formatDate(idd.acknowledgedAt)}
          {idd.validUntil && <>, valid until {formatDate(idd.validUntil)}</>}.
        </p>
      ) : (
        <p className="text-subtle cd-note">
          The customer has not given permission for a credit check. Send the IDD
          from one of their leads.
        </p>
      )}
      {data.financeApplications.length === 0 ? (
        <p className="text-subtle">No finance applications.</p>
      ) : (
        <ul className="cd-docs">
          {data.financeApplications.map((f, i) => (
            <li key={f.publicId ?? i}>
              <span className="cd-doc-name">Finance application</span>
              <span className={`badge ${FINANCE_STATUS[f.status].tone}`}>
                {FINANCE_STATUS[f.status].label}
              </span>
              {f.history[0] && (
                <span className="text-subtle">
                  updated {formatDate(f.history[0].changedAt)}
                </span>
              )}
            </li>
          ))}
        </ul>
      )}
      <p className="text-subtle cd-hint">
        Reservations and deposits: these arrive with the reservation screens.
      </p>
    </div>
  );
}

function Issued({
  data,
  onlyCompleted,
  onOpen,
}: {
  data: CustomerDocuments;
  onlyCompleted: boolean;
  onOpen: (id: string) => void;
}) {
  const [type, setType] = useState("");
  const [status, setStatus] = useState<DocumentStatus | "">("");
  const types = useMemo(
    () =>
      Array.from(
        new Map(data.documents.map((d) => [d.templateCode, d.title])),
      ).sort((a, b) => a[1].localeCompare(b[1])),
    [data.documents],
  );
  const rows = data.documents.filter(
    (d) =>
      (!onlyCompleted ||
        d.status === "SIGNED" ||
        d.status === "ACKNOWLEDGED") &&
      (!type || d.templateCode === type) &&
      (!status || d.status === status),
  );
  return (
    <div className="cd-block">
      <div className="cd-filters">
        <div className="field">
          <label htmlFor="cd-filter-type">Type</label>
          <select
            id="cd-filter-type"
            value={type}
            onChange={(e) => setType(e.target.value)}
          >
            <option value="">All types</option>
            {types.map(([code, title]) => (
              <option key={code} value={code}>
                {title}
              </option>
            ))}
          </select>
        </div>
        {!onlyCompleted && (
          <div className="field">
            <label htmlFor="cd-filter-status">Status</label>
            <select
              id="cd-filter-status"
              value={status}
              onChange={(e) => setStatus(e.target.value as DocumentStatus | "")}
            >
              <option value="">All statuses</option>
              {(Object.keys(DOCUMENT_STATUS) as DocumentStatus[]).map((s) => (
                <option key={s} value={s}>
                  {DOCUMENT_STATUS[s]}
                </option>
              ))}
            </select>
          </div>
        )}
      </div>
      {rows.length === 0 ? (
        <p className="text-subtle">
          {data.documents.length === 0
            ? "No documents have been sent to this customer yet."
            : onlyCompleted
              ? "Nothing has been signed or acknowledged yet."
              : "No documents match these filters."}
        </p>
      ) : (
        <TableScroll label="Documents">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Document</th>
                <th scope="col">Reference</th>
                <th scope="col">Status</th>
                <th scope="col">Issued</th>
                <th scope="col">Completed</th>
                <th scope="col">
                  <span className="visually-hidden">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {rows.map((d) => (
                <tr key={d.publicId}>
                  <td>{d.title}</td>
                  <td>{d.reference}</td>
                  <td>{DOCUMENT_STATUS[d.status]}</td>
                  <td>{formatDate(d.createdAt)}</td>
                  <td>{d.completedAt ? formatDate(d.completedAt) : "—"}</td>
                  <td>
                    <div className="button-row cd-row-actions">
                      <button
                        type="button"
                        className="button-ghost button-small"
                        onClick={() => onOpen(d.publicId)}
                      >
                        Open
                      </button>
                      {(d.status === "SIGNED" ||
                        d.status === "ACKNOWLEDGED") && (
                        <SignedPdfLink documentPublicId={d.publicId} small />
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </TableScroll>
      )}
    </div>
  );
}

function History({ data }: { data: CustomerDocuments }) {
  const rows = [
    ...data.documents.flatMap((d) =>
      d.deliveries.map((x) => ({ ...x, what: `${d.title} (${d.reference})` })),
    ),
    ...data.messages.map((x) => ({
      ...x,
      what: x.subject ?? x.templateCode,
    })),
  ].sort((a, b) => b.sentAt.localeCompare(a.sentAt));
  if (rows.length === 0) {
    return <p className="text-subtle">Nothing has been sent yet.</p>;
  }
  return (
    <TableScroll label="Sent to the customer">
      <table className="data-table">
        <thead>
          <tr>
            <th scope="col">When</th>
            <th scope="col">What</th>
            <th scope="col">How</th>
            <th scope="col">By</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((r, i) => (
            <tr key={`${r.sentAt}-${i}`}>
              <td>{formatDate(r.sentAt)}</td>
              <td>{r.what}</td>
              <td>{CHANNEL_LABEL[r.channel]}</td>
              <td>{r.sentByName}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </TableScroll>
  );
}

/**
 * The customer profile's document centre (PROF-R-1..3, M-CUSTOMER-DOCUMENTS §9): consent and
 * finance, every document issued with filters, signed receipts, uploads and their review, and
 * everything sent — whichever lead it came from. It stays after a lead closes.
 */
export default function CustomerDocumentsSection({
  customerPublicId,
}: {
  customerPublicId: string;
}) {
  const [tab, setTab] = useState<Tab>("consent");
  const [open, setOpen] = useState<string | null>(null);
  const docs = useQuery({
    queryKey: ["documents", "customer", customerPublicId],
    queryFn: () => customerDocumentsApi.customer(customerPublicId),
  });

  return (
    <section className="card" aria-labelledby="cd-customer-title">
      <div className="card-heading">
        <h2 id="cd-customer-title">Documents and consent</h2>
        {docs.data && (
          <span className={`badge ${IDD_STATUS[docs.data.idd.status].tone}`}>
            IDD: {IDD_STATUS[docs.data.idd.status].label}
          </span>
        )}
      </div>
      <div className="cd-tabs" role="tablist" aria-label="Customer documents">
        {TABS.map((t) => (
          <button
            key={t.id}
            type="button"
            role="tab"
            id={`cd-tab-${t.id}`}
            aria-selected={tab === t.id}
            aria-controls="cd-tab-panel"
            className={tab === t.id ? "cd-tab cd-tab-active" : "cd-tab"}
            onClick={() => setTab(t.id)}
          >
            {t.label}
            {docs.data &&
              t.id === "issued" &&
              ` (${docs.data.documents.length})`}
          </button>
        ))}
      </div>
      <div id="cd-tab-panel" role="tabpanel" aria-labelledby={`cd-tab-${tab}`}>
        {tab === "uploads" ? (
          <CustomerUploadsPanel customerPublicId={customerPublicId} />
        ) : (
          <>
            {docs.isLoading && <TableSkeleton rows={3} columns={4} />}
            {docs.isError && (
              <ErrorState
                message="Could not load the customer's documents."
                onRetry={() => void docs.refetch()}
              />
            )}
            {docs.data && tab === "consent" && <Consent data={docs.data} />}
            {docs.data && (tab === "issued" || tab === "signed") && (
              <Issued
                key={tab}
                data={docs.data}
                onlyCompleted={tab === "signed"}
                onOpen={setOpen}
              />
            )}
            {docs.data && tab === "history" && <History data={docs.data} />}
          </>
        )}
      </div>
      <DocumentCopyDialog
        documentPublicId={open}
        onClose={() => setOpen(null)}
      />
    </section>
  );
}
