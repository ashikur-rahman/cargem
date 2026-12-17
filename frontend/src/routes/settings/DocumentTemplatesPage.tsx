import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { templatesApi, TRIGGER_LABEL } from "@/features/documents/api";
import {
  EmptyState,
  ErrorState,
  TableSkeleton,
} from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import "@/styles/documents.css";

/**
 * Settings → Document templates (ADR-121, EP-DOC-001). Customer documents and the emails that go
 * with them, each edited here and versioned. Everyone with documents.read_templates may look;
 * only documents.manage_templates may change one.
 */
export default function DocumentTemplatesPage() {
  const { data, isLoading, isError, error, refetch } = useQuery({
    queryKey: ["documents", "templates"],
    queryFn: () => templatesApi.list(),
  });
  const templates = data?.templates ?? [];
  const groups: {
    kind: "DOCUMENT" | "MESSAGE";
    title: string;
    hint: string;
  }[] = [
    {
      kind: "DOCUMENT",
      title: "Customer documents",
      hint: "Opened by the customer from a secure link",
    },
    {
      kind: "MESSAGE",
      title: "Emails and messages",
      hint: "Sent to the customer by email or WhatsApp",
    },
  ];

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Document templates</h1>
          <p className="page-subtitle">
            The wording of every customer document and email. Each change is
            saved as a new version; anything already sent keeps the wording it
            was sent with.
          </p>
        </div>
      </header>

      {isLoading && <TableSkeleton rows={6} columns={4} />}
      {isError && (
        <ErrorState
          message={
            error instanceof ApiError
              ? error.message
              : "Could not load the templates."
          }
          requestId={
            error instanceof ApiError ? error.problem.requestId : undefined
          }
          onRetry={() => void refetch()}
        />
      )}
      {data && templates.length === 0 && (
        <EmptyState
          title="No templates"
          description="This dealership has no document templates yet."
        />
      )}

      {templates.length > 0 &&
        groups.map((g) => {
          const rows = templates.filter((t) => t.kind === g.kind);
          return (
            <section
              key={g.kind}
              className="card"
              aria-labelledby={`tpl-${g.kind}`}
            >
              <div className="card-heading">
                <h2 id={`tpl-${g.kind}`}>{g.title}</h2>
                <span className="text-subtle">{g.hint}</span>
              </div>
              <div className="table-wrap">
                <table className="data-table">
                  <caption className="visually-hidden">{g.title}</caption>
                  <thead>
                    <tr>
                      <th scope="col">Template</th>
                      <th scope="col">Sent when</th>
                      <th scope="col">Version</th>
                      <th scope="col">Last changed</th>
                      <th scope="col">Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {rows.map((t) => (
                      <tr key={t.id}>
                        <td>
                          <Link
                            to={`/settings/documents/${t.id}`}
                            className="row-link"
                          >
                            {t.name}
                          </Link>
                          {t.description && (
                            <div className="text-subtle tpl-desc">
                              {t.description}
                            </div>
                          )}
                        </td>
                        <td>{TRIGGER_LABEL[t.triggerCode] ?? t.triggerCode}</td>
                        <td>v{t.versionNo}</td>
                        <td>{formatDate(t.updatedAt)}</td>
                        <td>
                          {!t.active ? (
                            <span className="badge badge-muted">Inactive</span>
                          ) : t.unavailableReason ? (
                            <span
                              className="badge badge-warning"
                              title={t.unavailableReason}
                            >
                              Not available yet
                            </span>
                          ) : (
                            <span className="badge badge-success">Active</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>
          );
        })}
    </main>
  );
}
