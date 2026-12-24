import { useQuery } from "@tanstack/react-query";
import { useMemo } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { EmptyState, ErrorState } from "@/components/feedback/States";
import Icon from "@/components/ui/Icon";
import MessagesSwitch from "@/components/layout/MessagesSwitch";
import { crmApi } from "@/features/crm/api";
import LeadConversation from "@/features/crm/components/LeadConversation";
import {
  CHANNEL_NAMES,
  INBOX_CHANNELS,
  type InboxItem,
  inboxApi,
  isRecordedOnly,
} from "@/features/crm/inbox";
import { ApiError } from "@/lib/api-client";
import { formatShort } from "@/lib/format";

/**
 * The inbox (EP-LBC-023, client 17 Dec, after the "Messages" reference): leads with a conversation on
 * the left, newest first; the chosen lead's conversation on the right, the same panel as on the lead
 * page. Channel and the chosen lead are in the URL. SMS and WhatsApp are recorded, not delivered:
 * no provider is connected (OD-INT-7), and the page says so rather than implying otherwise.
 */
export default function InboxPage() {
  const [params, setParams] = useSearchParams();
  const channel = params.get("channel") ?? "";
  const chosen = params.get("lead") ?? "";
  const q = params.get("q") ?? "";

  function set(key: string, value: string) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    setParams(next, { replace: key !== "lead" });
  }

  const inbox = useQuery({
    queryKey: ["crm", "inbox", channel],
    queryFn: () => inboxApi.list(channel),
    refetchInterval: 60_000,
  });
  const rows = useMemo(() => {
    const needle = q.trim().toLowerCase();
    const all = inbox.data ?? [];
    return needle
      ? all.filter((r) =>
          [r.leadName, r.vehicleRegistration, r.snippet, r.subject]
            .filter(Boolean)
            .some((v) => v!.toLowerCase().includes(needle)),
        )
      : all;
  }, [inbox.data, q]);

  const lead = useQuery({
    queryKey: ["crm", "lead", chosen],
    queryFn: () => crmApi.lead(chosen),
    enabled: !!chosen,
  });

  return (
    <main className={`page page-wide messages${chosen ? " has-open" : ""}`}>
      <header className="page-header">
        <div>
          <h1>Inbox</h1>
          <p className="page-subtitle">
            Every lead's latest message, newest first.
          </p>
        </div>
      </header>
      <MessagesSwitch />

      <p className="notice inbox-notice" role="note">
        <strong>WhatsApp and SMS are not connected.</strong> Messages on those
        channels are recorded here for the team, not delivered to the customer.
        Email is sent from your own address.
      </p>

      <div className="inbox">
        <section className="card inbox-list" aria-labelledby="inbox-list-title">
          <h2 id="inbox-list-title" className="visually-hidden">
            Conversations
          </h2>
          <nav className="view-switch inbox-channels" aria-label="Channels">
            {INBOX_CHANNELS.map((c) => (
              <button
                key={c.code}
                type="button"
                className={`view-switch-item${channel === c.code ? " active" : ""}`}
                aria-pressed={channel === c.code}
                onClick={() => set("channel", c.code)}
              >
                {c.label}
              </button>
            ))}
          </nav>
          <label htmlFor="inbox-q" className="visually-hidden">
            Search conversations
          </label>
          <span className="board-search-box inbox-search">
            <Icon name="search" size={16} />
            <input
              id="inbox-q"
              type="search"
              placeholder="Name, registration or words"
              value={q}
              onChange={(e) => set("q", e.target.value)}
            />
          </span>

          {inbox.isLoading && (
            <p className="text-subtle">Loading conversations…</p>
          )}
          {inbox.isError && (
            <ErrorState
              message="Could not load the inbox."
              requestId={
                inbox.error instanceof ApiError
                  ? inbox.error.problem.requestId
                  : undefined
              }
              onRetry={() => void inbox.refetch()}
            />
          )}
          {inbox.data && rows.length === 0 && (
            <p className="text-subtle inbox-empty">
              {q || channel
                ? "No conversations match."
                : "No conversations yet."}
            </p>
          )}
          {rows.length > 0 && (
            <ul className="inbox-rows">
              {rows.map((r) => (
                <InboxRow
                  key={r.leadPublicId}
                  row={r}
                  active={r.leadPublicId === chosen}
                  onOpen={() => set("lead", r.leadPublicId)}
                />
              ))}
            </ul>
          )}
        </section>

        <div className="inbox-pane">
          {/* On a phone the list and the conversation take turns (ADR-141). */}
          {chosen && (
            <button
              type="button"
              className="button-ghost phone-back"
              onClick={() => set("lead", "")}
            >
              <Icon name="chevron-left" size={22} /> Messages
            </button>
          )}
          {!chosen && (
            <EmptyState
              title="Choose a conversation"
              description="Pick a lead on the left to read and reply to its messages."
            />
          )}
          {chosen && lead.isLoading && (
            <div className="card skeleton-block inbox-skeleton" />
          )}
          {chosen && lead.isError && (
            <ErrorState
              message="Could not open this lead."
              requestId={
                lead.error instanceof ApiError
                  ? lead.error.problem.requestId
                  : undefined
              }
              onRetry={() => void lead.refetch()}
            />
          )}
          {lead.data && chosen && (
            <>
              <div className="card inbox-pane-header">
                <div>
                  <h2 className="inbox-lead-name">{lead.data.customerName}</h2>
                  <p className="text-subtle">
                    {[
                      lead.data.stageLabel,
                      lead.data.assignedUserName ?? "Unassigned",
                    ].join(" · ")}
                  </p>
                </div>
                <Link className="button-secondary" to={`/crm/leads/${chosen}`}>
                  Open lead
                </Link>
              </div>
              <LeadConversation key={chosen} lead={lead.data} />
            </>
          )}
        </div>
      </div>
    </main>
  );
}

function InboxRow({
  row,
  active,
  onOpen,
}: {
  row: InboxItem;
  active: boolean;
  onOpen: () => void;
}) {
  const recorded = isRecordedOnly(row.channel);
  return (
    <li>
      <button
        type="button"
        className={`inbox-row${active ? " is-active" : ""}`}
        aria-current={active ? "true" : undefined}
        onClick={onOpen}
      >
        <span className="inbox-row-top">
          <span className="inbox-row-name">{row.leadName}</span>
          <time className="inbox-row-time" dateTime={row.occurredAt}>
            {formatShort(row.occurredAt)}
          </time>
        </span>
        <span className="inbox-row-meta">
          <span className="chip">
            {CHANNEL_NAMES[row.channel] ?? row.channel}
          </span>
          {recorded && (
            <span className="chip chip-muted">Recorded, not sent</span>
          )}
          {row.sendStatus === "FAILED" && (
            <span className="badge badge-danger">Not sent</span>
          )}
          {row.vehicleRegistration && (
            <span className="reg-plate inbox-plate">
              {row.vehicleRegistration}
            </span>
          )}
        </span>
        <span className="inbox-row-snippet">
          {row.direction === "INBOUND"
            ? ""
            : row.actorName
              ? `${row.actorName}: `
              : ""}
          {row.subject ? `${row.subject} — ` : ""}
          {row.snippet}
        </span>
        <span className="inbox-row-foot">
          {row.messageCount} {row.messageCount === 1 ? "message" : "messages"}
          {row.assignedUserName
            ? ` · ${row.assignedUserName}`
            : " · Unassigned"}
        </span>
      </button>
    </li>
  );
}
