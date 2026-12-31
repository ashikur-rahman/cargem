import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Fragment, type ChangeEvent, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { emailIntakeApi, type EmailTab } from "@/features/integrations/api";
import type { IngestionItem } from "@/features/integrations/types";
import {
  EmptyState,
  ErrorState,
  TableSkeleton,
} from "@/components/feedback/States";
import Pager from "@/components/ui/Pager";
import EmailRowDetail from "@/features/integrations/components/EmailRowDetail";
import { OUTCOME_TEXT, REASON_TEXT } from "@/features/integrations/labels";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

/** Reads a file as base64 without the data-URL prefix. */
function toBase64(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () =>
      resolve(String(reader.result).replace(/^data:[^,]*,/, ""));
    reader.onerror = () => reject(new Error("The file could not be read."));
    reader.readAsDataURL(file);
  });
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
    onSuccess: (s) =>
      queryClient.setQueryData(["integrations", "email", "mailbox"], s),
    onSettled: () => {
      void queryClient.invalidateQueries({
        queryKey: ["integrations", "email"],
      });
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
    },
  });

  if (status.isLoading) return <TableSkeleton rows={2} columns={3} />;
  if (status.isError || !status.data) {
    return (
      <ErrorState
        message="Could not load the mailbox status."
        onRetry={() => void status.refetch()}
      />
    );
  }
  const s = status.data;
  return (
    <section className="card mailbox-card" aria-labelledby="mailbox-title">
      <div className="mailbox-card-header">
        <h2 id="mailbox-title">Microsoft 365 mailbox</h2>
        {s.connected && (
          <span
            className={`badge ${s.lastError ? "badge-warning" : "badge-success"}`}
          >
            {s.lastError ? "Last check failed" : "Connected"}
          </span>
        )}
        {s.connected && canManage && (
          <button
            type="button"
            className="button-secondary mailbox-check"
            disabled={check.isPending}
            onClick={() => check.mutate()}
          >
            {check.isPending ? "Checking…" : "Check now"}
          </button>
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
          <dl className="mailbox-facts">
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
              <dd>
                {s.lastCheckedAt ? formatDate(s.lastCheckedAt) : "Not yet"}
              </dd>
            </div>
            <div>
              <dt>Next check</dt>
              <dd>
                {s.nextCheckAt
                  ? `about ${formatDate(s.nextCheckAt)}`
                  : "Within a minute of start-up"}
              </dd>
            </div>
            <div>
              <dt>Last check found</dt>
              <dd>
                {s.lastCheck
                  ? `${s.lastCheck.added} new, ${s.lastCheck.alreadyHeld} already here${s.lastCheck.tooLarge ? `, ${s.lastCheck.tooLarge} too large` : ""}${s.lastCheck.putAside ? `, ${s.lastCheck.putAside} put aside` : ""}`
                  : "—"}
              </dd>
            </div>
            <div>
              <dt>Last success</dt>
              <dd>
                {s.lastSuccessfulAt
                  ? formatDate(s.lastSuccessfulAt)
                  : "Not yet"}
              </dd>
            </div>
          </dl>
          {s.lastError && (
            <p className="form-error" role="alert">
              {s.lastError}
            </p>
          )}
          {check.isError && (
            <p className="form-error" role="alert">
              {check.error instanceof Error
                ? check.error.message
                : "The check did not run."}
            </p>
          )}
        </>
      )}
    </section>
  );
}

/** Sender's display: the reader's source when it knows one, else the address. */
function senderText(item: IngestionItem): string {
  return item.parserSource && item.parserSource !== "MANUAL"
    ? item.parserSource
    : (item.sender ?? "Unknown");
}

const STATE_BADGE: Record<string, [string, string]> = {
  IMPORTED: ["badge-success", "Lead"],
  NEEDS_REVIEW: ["badge-warning", "Review"],
  FAILED: ["badge-danger", "Failed"],
  IGNORED: ["badge-muted", "Deleted"],
};

/**
 * Received lead emails and their outcome (EP-MAIL-001), 30 to a page, each opening inside its row
 * (ADR-109). Reviewers (integrations.manage, or crm.assign_lead: System Admin, Sales Manager, Sales
 * Controller) can add an email as a lead or delete it. The mailbox card and hand upload stay with
 * integrations.view and integrations.manage.
 */
const TABS: [EmailTab, string][] = [
  ["lead", "Lead emails"],
  ["review", "Review emails"],
  ["finance", "Finance emails"],
];

/** The State list's "Received today" choice (client 17 Dec). */
const TODAY = "TODAY";

export default function EmailIntakePage() {
  const queryClient = useQueryClient();
  const canManage = useCan(P.integrationsManage);
  const canSeeMailbox = useCan(P.integrationsView);
  const canReview = useCan(P.crmAssignLead);
  const canAct = canManage || canReview;
  const [params, setParams] = useSearchParams();
  // A link kept from before the Review emails tab still opens the emails waiting for review.
  const asked = params.get("state") ?? "";
  const tab: EmailTab =
    params.get("tab") === "finance"
      ? "finance"
      : params.get("tab") === "review" || asked === "NEEDS_REVIEW"
        ? "review"
        : "lead";
  // Every email on the Review tab has the same state; only "Received today" narrows it.
  const state = tab === "review" && asked !== TODAY ? "" : asked;
  const page = Math.max(0, Number(params.get("page") ?? "0") || 0);
  const [uploading, setUploading] = useState(false);
  const [openId, setOpenId] = useState<number | null>(null);
  const [results, setResults] = useState<
    { name: string; item?: IngestionItem; error?: string }[]
  >([]);

  const list = useQuery({
    queryKey: ["integrations", "email", state, page, tab],
    // "Received today" sits in the State list but is a time filter, not a state.
    queryFn: () =>
      emailIntakeApi.items(
        state && state !== TODAY ? state : undefined,
        page,
        tab,
        state === TODAY,
      ),
  });

  function go(next: { state?: string; page?: number; tab?: EmailTab }) {
    const q: Record<string, string> = {};
    const st = next.state ?? state;
    const pg = next.page ?? 0;
    const tb = next.tab ?? tab;
    if (tb !== "lead") q.tab = tb;
    if (st) q.state = st;
    if (pg > 0) q.page = String(pg);
    setOpenId(null);
    setParams(q);
  }
  async function onFiles(e: ChangeEvent<HTMLInputElement>) {
    const files = Array.from(e.target.files ?? []);
    e.target.value = "";
    if (files.length === 0) return;
    setUploading(true);
    const done: { name: string; item?: IngestionItem; error?: string }[] = [];
    for (const file of files) {
      try {
        const item = await emailIntakeApi.uploadMock(
          file.name,
          await toBase64(file),
        );
        done.push({ name: file.name, item });
      } catch (err) {
        done.push({
          name: file.name,
          error: err instanceof Error ? err.message : "Upload failed",
        });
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
            Emails received in the sales mailbox and what became of each. Open a
            row to read it, then add it as a lead or delete it.
          </p>
        </div>
      </header>

      {canSeeMailbox && <MailboxPanel />}

      {canManage && list.data?.mockEnabled && (
        <section className="card">
          <h2>Upload emails by hand</h2>
          <p className="text-muted">
            Choose one or more .eml files. Each goes through exactly the same
            steps as an email read from the mailbox, and an email already
            received either way is not made into a second lead. This control can
            be switched off on the server (MAIL_MOCK_ENABLED=false).
          </p>
          <div className="field">
            <label htmlFor="eml">Email files</label>
            <input
              id="eml"
              type="file"
              accept=".eml,message/rfc822"
              multiple
              disabled={uploading}
              onChange={(e) => void onFiles(e)}
            />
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

      {/* The tabs and the State filter share one row (client 17 Dec). */}
      <div className="intake-bar">
        <nav className="view-switch intake-tabs" aria-label="Email lists">
          {TABS.map(([key, label]) => (
            <button
              key={key}
              type="button"
              className={`view-switch-item${tab === key ? " active" : ""}`}
              aria-current={tab === key ? "page" : undefined}
              onClick={() => go({ tab: key, state: "" })}
            >
              {label}
            </button>
          ))}
        </nav>
        <div className="intake-filter">
          <label htmlFor="state">State</label>
          <select
            id="state"
            value={state}
            onChange={(e) => go({ state: e.target.value })}
          >
            <option value="">
              {tab === "review" ? "All waiting" : "All but deleted"}
            </option>
            <option value={TODAY}>Received today</option>
            {tab !== "review" && (
              <>
                {tab === "finance" && (
                  <option value="NEEDS_REVIEW">Needs review</option>
                )}
                <option value="IMPORTED">Became a lead</option>
                <option value="FAILED">Failed</option>
                <option value="IGNORED">Deleted</option>
              </>
            )}
          </select>
        </div>
      </div>
      {tab === "review" && (
        <p className="text-muted">
          Emails that did not become a lead by themselves. Open one to add it as
          a lead or delete it; it then leaves this list.
        </p>
      )}
      {tab === "finance" && (
        <p className="text-muted">
          Emails from senders with "finance" in their address: payouts,
          proposals, agreements.
        </p>
      )}

      {list.isLoading && <TableSkeleton rows={5} columns={6} />}
      {list.isError && (
        <ErrorState
          message="Could not load received emails."
          requestId={
            list.error instanceof ApiError
              ? list.error.problem.requestId
              : undefined
          }
          onRetry={() => void list.refetch()}
        />
      )}
      {list.data && list.data.items.length === 0 && (
        <EmptyState
          title={
            tab === "review" ? "Nothing to review" : "No emails received"
          }
          description={
            tab === "review"
              ? "No email is waiting for review in this view."
              : "Nothing has arrived yet in this view."
          }
        />
      )}
      {list.data && list.data.items.length > 0 && (
        <>
          <div className="table-wrap">
            <table className="data-table intake-table">
              <thead>
                <tr>
                  <th scope="col">Received</th>
                  <th scope="col">From</th>
                  <th scope="col">Subject</th>
                  <th scope="col">State</th>
                  <th scope="col">Result</th>
                  <th scope="col">Source</th>
                  <th scope="col">
                    <span className="sr-only">Open</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {list.data.items.map((item) => {
                  const isOpen = openId === item.id;
                  const [badge, label] =
                    item.reason === "EXISTING_CUSTOMER" &&
                    item.state === "NEEDS_REVIEW"
                      ? ["badge-danger", "Duplicate"]
                      : (STATE_BADGE[item.state] ?? [
                          "badge-muted",
                          item.state,
                        ]);
                  return (
                    <Fragment key={item.id}>
                      <tr className={isOpen ? "is-open" : undefined}>
                        <td className="nowrap">
                          {formatDate(item.receivedAt)}
                        </td>
                        <td
                          className="intake-from"
                          title={item.sender ?? undefined}
                        >
                          {senderText(item)}
                        </td>
                        <td
                          className="intake-subject"
                          title={item.subject ?? undefined}
                        >
                          {item.subject ?? (
                            <span className="text-subtle">No subject</span>
                          )}
                        </td>
                        <td>
                          <span className={`badge ${badge}`}>{label}</span>
                        </td>
                        <td className="intake-result">
                          {item.leadPublicId ? (
                            <Link
                              className="row-link"
                              to={`/crm/leads/${item.leadPublicId}`}
                            >
                              {OUTCOME_TEXT[item.leadOutcome ?? "CREATED"]}
                            </Link>
                          ) : item.state === "IGNORED" ? (
                            item.clearedBySystem ? (
                              "Cleared by the system after 7 days"
                            ) : (
                              "Not a lead"
                            )
                          ) : (
                            (REASON_TEXT[item.reason ?? ""] ??
                            item.reason ??
                            "—")
                          )}
                        </td>
                        <td>{item.leadSourceCode ?? "—"}</td>
                        <td>
                          <button
                            type="button"
                            className="button-ghost"
                            aria-expanded={isOpen}
                            aria-controls={`email-${item.id}`}
                            onClick={() => setOpenId(isOpen ? null : item.id)}
                          >
                            {isOpen ? "Close" : "Details"}
                          </button>
                        </td>
                      </tr>
                      {isOpen && (
                        <tr className="intake-open-row" id={`email-${item.id}`}>
                          <td colSpan={7}>
                            <EmailRowDetail id={item.id} canAct={canAct} />
                          </td>
                        </tr>
                      )}
                    </Fragment>
                  );
                })}
              </tbody>
            </table>
          </div>
          <Pager
            page={list.data.page}
            totalPages={Math.ceil(list.data.total / list.data.pageSize)}
            total={list.data.total}
            noun="emails"
            onPage={(p) => go({ page: p })}
          />
        </>
      )}
    </main>
  );
}
