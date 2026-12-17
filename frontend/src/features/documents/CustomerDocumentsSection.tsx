import { useQuery } from "@tanstack/react-query";
import { formatDate } from "@/lib/format";
import {
  DOCUMENT_STATUS,
  FINANCE_STATUS,
  IDD_STATUS,
  customerDocumentsApi,
} from "./customerDocuments";
import "@/styles/documents.css";

/**
 * The customer profile's documents section (IDD-R-13, PROF-R-1): the IDD and consent, every
 * document issued, and finance applications, whichever lead they came from. It stays after a lead
 * closes. Uploads join it in Phase 4.
 */
export default function CustomerDocumentsSection({
  customerPublicId,
}: {
  customerPublicId: string;
}) {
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
      {docs.isLoading && <p className="text-muted">Loading…</p>}
      {docs.isError && (
        <p className="form-error" role="alert">
          Could not load the customer's documents.
        </p>
      )}
      {docs.data && (
        <>
          {(docs.data.idd.status === "ACKNOWLEDGED" ||
            docs.data.idd.status === "SIGNED") &&
            docs.data.idd.acknowledgedAt && (
              <p className="cd-note">
                Permission for a credit check given on{" "}
                {formatDate(docs.data.idd.acknowledgedAt)}
                {docs.data.idd.validUntil && (
                  <>, valid until {formatDate(docs.data.idd.validUntil)}</>
                )}
                .
              </p>
            )}
          {docs.data.documents.length === 0 ? (
            <p className="text-muted">
              No documents have been sent to this customer yet.
            </p>
          ) : (
            <div className="table-wrap">
              <table className="data-table">
                <thead>
                  <tr>
                    <th scope="col">Document</th>
                    <th scope="col">Reference</th>
                    <th scope="col">Status</th>
                    <th scope="col">Issued</th>
                    <th scope="col">Completed</th>
                  </tr>
                </thead>
                <tbody>
                  {docs.data.documents.map((d) => (
                    <tr key={d.publicId}>
                      <td>{d.title}</td>
                      <td>{d.reference}</td>
                      <td>{DOCUMENT_STATUS[d.status]}</td>
                      <td>{formatDate(d.createdAt)}</td>
                      <td>{d.completedAt ? formatDate(d.completedAt) : "—"}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          {docs.data.financeApplications.length > 0 && (
            <ul className="cd-docs">
              {docs.data.financeApplications.map((f, i) => (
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
        </>
      )}
    </section>
  );
}
