import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useSearchParams } from "react-router-dom";
import { gatewayApi } from "@/features/integrations/api";
import type { GatewayConnector } from "@/features/integrations/types";
import { EmptyState, ErrorState, TableSkeleton } from "@/components/feedback/States";
import Pager from "@/components/ui/Pager";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

const PROVIDER_NAME: Record<string, string> = {
  AUTOTRADER: "Autotrader deals",
  CARGURUS: "CarGurus leads",
};

const STATE_TEXT: Record<string, { label: string; badge: string }> = {
  IMPORTED: { label: "Became a lead", badge: "badge-success" },
  NEEDS_REVIEW: { label: "Needs review", badge: "badge-warning" },
  FAILED: { label: "Failed", badge: "badge-danger" },
  IGNORED: { label: "Deleted", badge: "badge-muted" },
};

const OUTCOME_TEXT: Record<string, string> = {
  CREATED: "New lead",
  ATTACHED: "Added to an open lead",
  UPDATED: "Update noted on the lead",
};

const REASON_TEXT: Record<string, string> = {
  NO_CONTACT: "No name, email, phone or registration",
  CAPTURE_FAILED: "Could not be made a lead",
};

/**
 * One provider (EP-GW-001/002, ADR-132): sandbox or live, when it last fetched, what that found,
 * any error and back-off, and Poll now for those who may manage integrations.
 */
function ConnectorCard({ connector: c }: { connector: GatewayConnector }) {
  const queryClient = useQueryClient();
  const canManage = useCan(P.integrationsManage);
  const poll = useMutation({
    mutationFn: () => gatewayApi.poll(c.code),
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: ["integrations", "gateway"] });
      void queryClient.invalidateQueries({ queryKey: ["crm"] });
    },
  });
  const name = PROVIDER_NAME[c.provider] ?? c.provider;
  const titleId = `gateway-${c.code}`;
  return (
    <section className="card mailbox-card" aria-labelledby={titleId}>
      <div className="mailbox-card-header">
        <h2 id={titleId}>{name}</h2>
        {c.configured && (
          <span className={`badge ${c.environment === "production" ? "badge-success" : "badge-warning"}`}>
            {c.environment === "production" ? "Live" : "Sandbox"}
          </span>
        )}
        {c.configured && c.lastCheckedAt && (
          <span className={`badge ${c.lastError ? "badge-danger" : "badge-success"}`}>
            {c.lastError ? "Last fetch failed" : "Working"}
          </span>
        )}
        {c.configured && canManage && (
          <button
            type="button"
            className="button-secondary mailbox-check"
            disabled={poll.isPending}
            onClick={() => poll.mutate()}
          >
            {poll.isPending ? "Fetching…" : "Poll now"}
          </button>
        )}
      </div>
      {!c.configured && (
        <p className="text-muted">
          {c.missingSettings && c.missingSettings.length > 0
            ? `Not connected: the server is missing ${c.missingSettings.join(", ")}.`
            : "Not connected for this dealership."}
        </p>
      )}
      {c.configured && (
        <>
          {c.environment !== "production" && (
            <p className="text-muted">
              Sandbox: leads made from these records are test leads. They are kept off the
              board, reports, routing and notifications.
            </p>
          )}
          <dl className="mailbox-facts">
            <div>
              <dt>Fetches</dt>
              <dd>
                {c.scheduled
                  ? `Every ${c.checkEveryMinutes} minutes`
                  : "Only on Poll now (scheduled fetching is off)"}
              </dd>
            </div>
            <div>
              <dt>Last fetched</dt>
              <dd>{c.lastCheckedAt ? formatDate(c.lastCheckedAt) : "Not yet"}</dd>
            </div>
            <div>
              <dt>Next fetch</dt>
              <dd>{c.nextCheckAt ? `about ${formatDate(c.nextCheckAt)}` : "—"}</dd>
            </div>
            <div>
              <dt>Last fetch found</dt>
              <dd>
                {c.lastCheck
                  ? `${c.lastCheck.listed} listed, ${c.lastCheck.added} new or changed, ${c.lastCheck.alreadyHeld} already here${c.lastCheck.failed ? `, ${c.lastCheck.failed} failed` : ""}`
                  : "—"}
              </dd>
            </div>
            <div>
              <dt>Last success</dt>
              <dd>{c.lastSuccessfulAt ? formatDate(c.lastSuccessfulAt) : "Not yet"}</dd>
            </div>
            <div>
              <dt>Records held</dt>
              <dd>{c.received}</dd>
            </div>
          </dl>
          {c.lastError && (
            <p className="form-error" role="alert">
              {c.lastError}
              {c.backoffUntil ? `. Waiting until ${formatDate(c.backoffUntil)} before the next scheduled fetch.` : ""}
            </p>
          )}
          {poll.isError && (
            <p className="form-error" role="alert">
              {poll.error instanceof ApiError ? poll.error.message : "The fetch could not be started."}
            </p>
          )}
        </>
      )}
    </section>
  );
}

/** EP-GW-003: what one provider sent, newest first. */
function ReceivedList({ code }: { code: string }) {
  const [params, setParams] = useSearchParams();
  const page = Number(params.get("page") ?? "0") || 0;
  const list = useQuery({
    queryKey: ["integrations", "gateway", "items", code, page],
    queryFn: () => gatewayApi.items(code, page),
  });
  if (list.isLoading) return <TableSkeleton rows={4} columns={5} />;
  if (list.isError || !list.data) {
    return <ErrorState message="Could not load the records received." onRetry={() => void list.refetch()} />;
  }
  if (list.data.items.length === 0) {
    return (
      <EmptyState
        title="Nothing received yet"
        description="Records appear here after the first fetch."
      />
    );
  }
  return (
    <>
      <div className="table-wrap">
        <table className="data-table intake-table">
          <caption className="sr-only">Records received, newest first</caption>
          <thead>
            <tr>
              <th scope="col">Received</th>
              <th scope="col">Provider reference</th>
              <th scope="col">State</th>
              <th scope="col">Result</th>
            </tr>
          </thead>
          <tbody>
            {list.data.items.map((item) => {
              const state = STATE_TEXT[item.state] ?? { label: item.state, badge: "badge-muted" };
              return (
                <tr key={item.id}>
                  <td>{formatDate(item.receivedAt)}</td>
                  <td>
                    <code>{item.externalRef}</code>
                    {item.sandbox && <span className="badge badge-warning gateway-sandbox">Sandbox</span>}
                  </td>
                  <td>
                    <span className={`badge ${state.badge}`}>{state.label}</span>
                  </td>
                  <td>
                    {item.leadPublicId ? (
                      <Link className="row-link" to={`/crm/leads/${item.leadPublicId}`}>
                        {OUTCOME_TEXT[item.leadOutcome ?? "CREATED"] ?? item.leadOutcome}
                      </Link>
                    ) : (
                      (REASON_TEXT[item.failureDetail ?? ""] ?? item.failureDetail ?? "—")
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      <Pager
        page={list.data.page}
        totalPages={Math.ceil(list.data.total / list.data.pageSize)}
        total={list.data.total}
        noun="records"
        onPage={(p) => setParams({ page: String(p) })}
      />
    </>
  );
}

/**
 * The lead API gateway (ADR-132): leads pulled from or pushed by marketplace APIs, kept apart from
 * Email intake (D1) but made into leads by the same rules.
 */
export default function LeadGatewayPage() {
  const connectors = useQuery({
    queryKey: ["integrations", "gateway", "connectors"],
    queryFn: () => gatewayApi.connectors(),
    refetchInterval: 60_000,
  });
  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Lead API gateway</h1>
          <p className="page-subtitle">
            Leads fetched from marketplace APIs, such as Autotrader deals. Each record becomes a
            lead once; later changes to it are noted on that lead.
          </p>
        </div>
      </header>
      {connectors.isLoading && <TableSkeleton rows={3} columns={3} />}
      {connectors.isError && (
        <ErrorState
          message="Could not load the gateway providers."
          onRetry={() => void connectors.refetch()}
        />
      )}
      {connectors.data?.map((c) => (
        <div key={c.code} className="gateway-provider">
          <ConnectorCard connector={c} />
          {c.configured && (
            <section className="card" aria-label={`${PROVIDER_NAME[c.provider] ?? c.provider} received`}>
              <h2>Received</h2>
              <ReceivedList code={c.code} />
            </section>
          )}
        </div>
      ))}
    </main>
  );
}
