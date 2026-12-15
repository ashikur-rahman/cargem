import { useQuery, useQueryClient } from "@tanstack/react-query";
import { type ChangeEvent, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { emailIntakeApi } from "@/features/integrations/api";
import type { IngestionItem } from "@/features/integrations/types";
import { EmptyState, ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

const REASON_TEXT: Record<string, string> = {
  UNKNOWN_SENDER: "Sender is not a known lead source",
  FORWARDED: "A forwarded copy, not the original",
  FORMAT_MISMATCH: "Known sender, but not a lead format we recognise",
  NOTHING_TO_IDENTIFY: "No name, phone, email or registration found",
  UNREADABLE: "Not a readable email",
};

const OUTCOME_TEXT: Record<string, string> = {
  CREATED: "New lead",
  ATTACHED: "Added to an open lead",
};

/** Reads a file as base64 without the data-URL prefix. */
function toBase64(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result).replace(/^data:[^,]*,/, ""));
    reader.onerror = () => reject(new Error("The file could not be read."));
    reader.readAsDataURL(file);
  });
}

/**
 * Received lead emails and their outcome (EP-MAIL-001). Where the deployment enables the mock
 * mailbox, a user with integrations.manage can feed .eml files through the real pipeline
 * (EP-MAIL-002). The list shows no sender, subject or body: those are customer data.
 */
export default function EmailIntakePage() {
  const queryClient = useQueryClient();
  const canManage = useCan(P.integrationsManage);
  const [params, setParams] = useSearchParams();
  const state = params.get("state") ?? "";
  const [uploading, setUploading] = useState(false);
  const [results, setResults] = useState<{ name: string; item?: IngestionItem; error?: string }[]>([]);

  const list = useQuery({
    queryKey: ["integrations", "email", state],
    queryFn: () => emailIntakeApi.items(state || undefined),
  });

  async function onFiles(e: ChangeEvent<HTMLInputElement>) {
    const files = Array.from(e.target.files ?? []);
    e.target.value = "";
    if (files.length === 0) return;
    setUploading(true);
    const done: { name: string; item?: IngestionItem; error?: string }[] = [];
    for (const file of files) {
      try {
        const item = await emailIntakeApi.uploadMock(file.name, await toBase64(file));
        done.push({ name: file.name, item });
      } catch (err) {
        done.push({ name: file.name, error: err instanceof Error ? err.message : "Upload failed" });
      }
    }
    setResults(done);
    setUploading(false);
    void queryClient.invalidateQueries({ queryKey: ["integrations", "email"] });
    void queryClient.invalidateQueries({ queryKey: ["crm"] });
  }

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Email intake</h1>
          <p className="page-subtitle">Lead emails received, and what became of each one.</p>
        </div>
      </header>

      {canManage && list.data?.mockEnabled && (
        <section className="card">
          <h2>Test mailbox</h2>
          <p className="text-muted">
            Choose one or more .eml files. Each goes through the same steps a real mailbox will use.
            This control exists only where the test mailbox is switched on.
          </p>
          <div className="field">
            <label htmlFor="eml">Email files</label>
            <input id="eml" type="file" accept=".eml,message/rfc822" multiple disabled={uploading} onChange={(e) => void onFiles(e)} />
          </div>
          {uploading && <p role="status">Processing…</p>}
          {results.length > 0 && (
            <ul className="permission-list-plain" aria-label="Upload results">
              {results.map((r) => (
                <li key={r.name}>
                  <strong>{r.name}</strong>:{" "}
                  {r.error
                    ? r.error
                    : r.item?.replayed
                      ? "already received; nothing changed"
                      : r.item?.state === "IMPORTED"
                        ? OUTCOME_TEXT[r.item.leadOutcome ?? "CREATED"]
                        : `needs review (${REASON_TEXT[r.item?.reason ?? ""] ?? r.item?.reason})`}
                </li>
              ))}
            </ul>
          )}
        </section>
      )}

      <div className="toolbar">
        <div className="toolbar-field">
          <label htmlFor="state">State</label>
          <select
            id="state"
            value={state}
            onChange={(e) => setParams(e.target.value ? { state: e.target.value } : {})}
          >
            <option value="">All</option>
            <option value="IMPORTED">Imported</option>
            <option value="NEEDS_REVIEW">Needs review</option>
            <option value="FAILED">Failed</option>
          </select>
        </div>
      </div>

      {list.isLoading && <TableSkeleton rows={5} columns={6} />}
      {list.isError && (
        <ErrorState
          message="Could not load received emails."
          requestId={list.error instanceof ApiError ? list.error.problem.requestId : undefined}
          onRetry={() => void list.refetch()}
        />
      )}
      {list.data && list.data.items.length === 0 && (
        <EmptyState title="No emails received" description="Nothing has arrived yet in this view." />
      )}
      {list.data && list.data.items.length > 0 && (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Received</th>
                <th scope="col">Sender</th>
                <th scope="col">Format</th>
                <th scope="col">State</th>
                <th scope="col">Result</th>
                <th scope="col">Lead source</th>
              </tr>
            </thead>
            <tbody>
              {list.data.items.map((item) => (
                <tr key={item.id}>
                  <td>{formatDate(item.receivedAt)}</td>
                  <td>{item.parserSource ?? <span className="text-subtle">Unknown</span>}</td>
                  <td>{item.formatKey ?? <span className="text-subtle">—</span>}</td>
                  <td>
                    <span
                      className={`badge ${item.state === "IMPORTED" ? "badge-success" : item.state === "FAILED" ? "badge-warning" : "badge-info"}`}
                    >
                      {item.state === "IMPORTED" ? "Imported" : item.state === "FAILED" ? "Failed" : "Needs review"}
                    </span>
                  </td>
                  <td>
                    {item.leadPublicId ? (
                      <Link className="row-link" to={`/crm/leads/${item.leadPublicId}`}>
                        {OUTCOME_TEXT[item.leadOutcome ?? "CREATED"]}
                      </Link>
                    ) : (
                      REASON_TEXT[item.reason ?? ""] ?? item.reason ?? "—"
                    )}
                  </td>
                  <td>{item.leadSourceCode ?? "—"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </main>
  );
}
