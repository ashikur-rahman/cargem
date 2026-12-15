import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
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
  FORWARDED: "A forwarded copy whose original sender is not a known lead source",
  FORMAT_MISMATCH: "Known sender, but not a lead format we recognise",
  NOTHING_TO_IDENTIFY: "No name, phone, email or registration found",
  UNREADABLE: "Not a readable email",
  TOO_LARGE: "Too large to store (over 15 MB); it is still in the mailbox",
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

/** One received email in full: who sent it, what was found, and the text (EP-MAIL-003). */
function IngestionDetailPanel({ id, onClose }: { id: number; onClose: () => void }) {
  const queryClient = useQueryClient();
  const canManage = useCan(P.integrationsManage);
  const detail = useQuery({
    queryKey: ["integrations", "email", "item", id],
    queryFn: () => emailIntakeApi.item(id),
  });
  const retry = useMutation({
    mutationFn: () => emailIntakeApi.retry(id),
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: ["integrations", "email"] });
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
    },
  });

  const d = detail.data;
  const x = d?.extracted;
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

  return (
    <section className="card" aria-labelledby="email-detail-title">
      <div className="page-header">
        <h2 id="email-detail-title">Received email</h2>
        <button type="button" className="button-secondary" onClick={onClose}>
          Close
        </button>
      </div>
      {detail.isLoading && <p role="status">Loading…</p>}
      {detail.isError && (
        <ErrorState message="Could not load this email." onRetry={() => void detail.refetch()} />
      )}
      {d && (
        <>
          <dl className="detail-list">
            <div>
              <dt>File</dt>
              <dd>{d.fileName ?? "—"}</dd>
            </div>
            <div>
              <dt>From</dt>
              <dd>{d.sender ?? "—"}</dd>
            </div>
            {d.forwarded && (
              <>
                <div>
                  <dt>Forwarded from</dt>
                  <dd>{d.originalSender ?? "Could not tell"}</dd>
                </div>
              </>
            )}
            <div>
              <dt>Subject</dt>
              <dd>{d.subject ?? "—"}</dd>
            </div>
            <div>
              <dt>Result</dt>
              <dd>
                {d.item.state === "IMPORTED"
                  ? OUTCOME_TEXT[d.item.leadOutcome ?? "CREATED"]
                  : (REASON_TEXT[d.item.reason ?? ""] ?? d.item.reason)}
                {d.attempts > 1 && <span className="text-subtle"> (tried {d.attempts} times)</span>}
              </dd>
            </div>
            <div>
              <dt>Found</dt>
              <dd>
                {x ? (
                  found || "Nothing"
                ) : (
                  <span className="text-subtle">Nothing: the message was not read as a lead</span>
                )}
              </dd>
            </div>
          </dl>
          <div className="detail-actions">
            {d.item.leadPublicId && (
              <Link className="button-primary" to={`/crm/leads/${d.item.leadPublicId}`}>
                Open lead
              </Link>
            )}
            {canManage && d.item.state !== "IMPORTED" && (
              <button
                type="button"
                className="button-secondary"
                disabled={retry.isPending}
                onClick={() => retry.mutate()}
              >
                {retry.isPending ? "Trying…" : "Try again"}
              </button>
            )}
          </div>
          {retry.isError && (
            <p className="form-error" role="alert">
              {retry.error instanceof Error ? retry.error.message : "Could not try again."}
            </p>
          )}
          <h3>Message</h3>
          <pre className="email-text">{d.text ?? "No readable text."}</pre>
        </>
      )}
    </section>
  );
}

/**
 * The Microsoft 365 mailbox reader (EP-MAIL-005/006, ADR-102): which mailbox, when it was last
 * read, what that found, and Check now for those who may manage integrations.
 */
function MailboxPanel() {
  const queryClient = useQueryClient();
  const canManage = useCan(P.integrationsManage);
  const status = useQuery({
    queryKey: ["integrations", "email", "mailbox"],
    queryFn: () => emailIntakeApi.mailbox(),
    refetchInterval: 60_000,
  });
  const check = useMutation({
    mutationFn: () => emailIntakeApi.checkMailbox(),
    onSuccess: (s) => queryClient.setQueryData(["integrations", "email", "mailbox"], s),
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: ["integrations", "email"] });
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
    },
  });

  if (status.isLoading) return <TableSkeleton rows={2} columns={3} />;
  if (status.isError || !status.data) {
    return (
      <ErrorState message="Could not load the mailbox status." onRetry={() => void status.refetch()} />
    );
  }
  const s = status.data;
  return (
    <section className="card" aria-labelledby="mailbox-title">
      <div className="page-header">
        <h2 id="mailbox-title">Microsoft 365 mailbox</h2>
        {s.connected && (
          <span className={`badge ${s.lastError ? "badge-warning" : "badge-success"}`}>
            {s.lastError ? "Last check failed" : "Connected"}
          </span>
        )}
      </div>
      {!s.connected && (
        <p className="text-muted">
          {!s.enabled
            ? "Automatic reading is switched off on this server (M365_ENABLED=false)."
            : s.missingSettings.length > 0
              ? `Automatic reading is off: the server is missing ${s.missingSettings.join(", ")}.`
              : "No mailbox is connected for this dealership."}
        </p>
      )}
      {s.connected && (
        <>
          <dl className="detail-list">
            <div>
              <dt>Mailbox</dt>
              <dd>
                {s.mailbox} ({s.folder === "inbox" ? "Inbox" : s.folder})
              </dd>
            </div>
            <div>
              <dt>Checked every</dt>
              <dd>{s.checkEveryMinutes} minutes</dd>
            </div>
            <div>
              <dt>Last checked</dt>
              <dd>{s.lastCheckedAt ? formatDate(s.lastCheckedAt) : "Not yet"}</dd>
            </div>
            <div>
              <dt>Next check</dt>
              <dd>{s.nextCheckAt ? `about ${formatDate(s.nextCheckAt)}` : "Within a minute of start-up"}</dd>
            </div>
            <div>
              <dt>Last check found</dt>
              <dd>
                {s.lastCheck
                  ? `${s.lastCheck.added} new, ${s.lastCheck.alreadyHeld} already here${s.lastCheck.tooLarge ? `, ${s.lastCheck.tooLarge} too large` : ""}`
                  : "—"}
              </dd>
            </div>
            <div>
              <dt>Last success</dt>
              <dd>{s.lastSuccessfulAt ? formatDate(s.lastSuccessfulAt) : "Not yet"}</dd>
            </div>
          </dl>
          {s.lastError && (
            <p className="form-error" role="alert">
              {s.lastError}
            </p>
          )}
          {canManage && (
            <div className="detail-actions">
              <button
                type="button"
                className="button-secondary"
                disabled={check.isPending}
                onClick={() => check.mutate()}
              >
                {check.isPending ? "Checking…" : "Check now"}
              </button>
            </div>
          )}
          {check.isError && (
            <p className="form-error" role="alert">
              {check.error instanceof Error ? check.error.message : "The check did not run."}
            </p>
          )}
        </>
      )}
    </section>
  );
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
  const [openId, setOpenId] = useState<number | null>(null);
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
          <p className="page-subtitle">
            Lead emails received, and what became of each one. Open Details to see the message and
            what was read from it.
          </p>
        </div>
      </header>

      <MailboxPanel />

      {canManage && list.data?.mockEnabled && (
        <section className="card">
          <h2>Upload emails by hand</h2>
          <p className="text-muted">
            Choose one or more .eml files. Each goes through exactly the same steps as an email read
            from the mailbox, and an email already received either way is not made into a second
            lead. This control can be switched off on the server (MAIL_MOCK_ENABLED=false).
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
                    : r.item?.replayed && r.item.state === "IMPORTED"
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

      {openId !== null && <IngestionDetailPanel id={openId} onClose={() => setOpenId(null)} />}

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
                <th scope="col">
                  <span className="sr-only">Details</span>
                </th>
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
                  <td>
                    <button type="button" className="button-ghost" onClick={() => setOpenId(item.id)}>
                      Details
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </main>
  );
}
