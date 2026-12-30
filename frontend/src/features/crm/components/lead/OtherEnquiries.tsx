import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router-dom";
import { ErrorState } from "@/components/feedback/States";
import Dialog from "@/components/ui/Dialog";
import Icon from "@/components/ui/Icon";
import { crmApi } from "@/features/crm/api";
import { withCorrections } from "@/features/crm/deposits";
import { RegPlate, SourceChip } from "@/features/crm/components/LeadTags";
import TimelineList from "@/features/crm/components/lead/TimelineList";
import type {
  LeadDetail,
  PreviousEnquiry,
  StatusChange,
} from "@/features/crm/types";
import { isSystemReason, stageStepBy } from "@/features/crm/reviews";
import { formatDate, formatDateOnly } from "@/lib/format";

/** A customer who enquires often has a list; the rest opens on request. */
const FIRST = 3;

/**
 * EP-LBC-028 (ADR-135, client 21 Dec): the customer's other enquiries, newest first, each opening a
 * dialog with its sources, registrations, status changes, who had it and its messages. Whoever may
 * open this lead reads them, a Sales Executive included; an earlier lead that was a colleague's still
 * cannot be opened, so it has no link. A later enquiry, when this one is closed, is listed above them.
 */
export default function OtherEnquiries({ lead }: { lead: LeadDetail }) {
  const previous = useQuery({
    queryKey: ["crm", "lead", lead.publicId, "previous"],
    queryFn: () => crmApi.previousEnquiries(lead.publicId),
    enabled: !!lead.customerPublicId,
  });
  const [opened, setOpened] = useState<PreviousEnquiry | null>(null);
  const [all, setAll] = useState(false);
  const later = lead.customerEnquiries.filter(
    (e) => e.publicId !== lead.publicId && e.createdAt > lead.createdAt,
  );
  const earlier = previous.data ?? [];
  const shown = all ? earlier : earlier.slice(0, FIRST);
  // Said beside the heading, so nothing moves when most customers turn out to have no other enquiry.
  const inLine =
    earlier.length + later.length > 0
      ? undefined
      : previous.isLoading
        ? "Loading…"
        : previous.isSuccess
          ? "None"
          : undefined;

  return (
    <section
      className={inLine ? "lw-others lw-line" : "lw-others"}
      aria-labelledby="previous-title"
    >
      <h3 id="previous-title">Other enquiries</h3>
      {inLine && <p className="text-subtle">{inLine}</p>}
      {later.length > 0 && (
        <ul className="lw-rows" aria-label="Newer enquiries">
          {later.map((e) => {
            const row = (
              <Row
                vrm={e.vehicleRegistration}
                outcome={["badge-info", "Newer enquiry"]}
                facts={[e.sourceCode, formatDateOnly(e.createdAt)]}
              />
            );
            return (
              <li key={e.publicId}>
                {e.openable ? (
                  <Link className="lw-row" to={`/crm/leads/${e.publicId}`}>
                    {row}
                    <Icon name="chevron-right" size={16} />
                  </Link>
                ) : (
                  <span className="lw-row">{row}</span>
                )}
              </li>
            );
          })}
        </ul>
      )}
      {!lead.customerPublicId && (
        <p className="text-subtle">
          Without a customer, earlier enquiries cannot be found.
        </p>
      )}
      {previous.isError && (
        <ErrorState
          message="Could not load the earlier enquiries."
          onRetry={() => void previous.refetch()}
        />
      )}
      {shown.length > 0 && (
        <ol className="lw-rows" aria-label="Earlier enquiries, newest first">
          {shown.map((p) => (
            <li key={p.publicId}>
              <button
                type="button"
                className="lw-row"
                aria-haspopup="dialog"
                onClick={() => setOpened(p)}
              >
                <Row
                  vrm={p.vehicleRegistration}
                  outcome={outcomeOf(p)}
                  facts={[
                    ...(p.sourceCode ? [p.sourceCode] : []),
                    p.assignedUserName ?? "Unassigned",
                    formatDateOnly(p.createdAt),
                  ]}
                />
                <Icon name="chevron-right" size={16} />
              </button>
            </li>
          ))}
        </ol>
      )}
      {earlier.length > FIRST && (
        <button
          type="button"
          className="long-text-more"
          aria-expanded={all}
          onClick={() => setAll((a) => !a)}
        >
          {all ? "Show fewer" : `Show all ${earlier.length} earlier enquiries`}
        </button>
      )}
      {opened && (
        <Dialog
          open
          wide
          title={`Enquiry of ${formatDate(opened.createdAt)}`}
          onClose={() => setOpened(null)}
        >
          <Enquiry enquiry={opened} />
        </Dialog>
      )}
    </section>
  );
}

/** One enquiry in the list: its car, how it ended, where it came from, and who had it when. */
function Row({
  vrm,
  outcome: [tone, text],
  facts,
}: {
  vrm?: string | undefined;
  outcome: [string, string];
  facts: string[];
}) {
  return (
    <>
      <span className="lw-thumb is-small" aria-hidden="true">
        <Icon name="car" size={18} />
      </span>
      <span className="lw-row-text">
        <span className="lw-row-car">
          {vrm ? <RegPlate vrm={vrm} copy={false} /> : "No registration"}
          <span className={`badge ${tone}`}>{text}</span>
        </span>
        <span className="lw-row-facts">{facts.join(" · ")}</span>
      </span>
    </>
  );
}

function outcomeOf(p: PreviousEnquiry): [string, string] {
  if (p.outcome === "WON") return ["badge-success", "Won"];
  if (p.outcome === "LOST")
    return ["badge-danger", p.lostReason ? `Lost: ${p.lostReason}` : "Lost"];
  return ["badge-muted", `Open: ${p.stageLabel}`];
}

function Change({ change: c }: { change: StatusChange }) {
  return (
    <li>
      <span className="history-when">{formatDate(c.at)}</span>
      {c.fromStageLabel ? `${c.fromStageLabel} to ${c.toStageLabel ?? ""}` : `Created in ${c.toStageLabel ?? ""}`}
      {c.actorName ? (
        <span className="text-subtle"> by {c.actorName}</span>
      ) : (
        isSystemReason(c.reason) && <span className="text-subtle"> {stageStepBy(c)}</span>
      )}
      {/* A move the system made says why, such as "Reservation email" (ADR-136); one a person made
          says what the stage asked for (ADR-145). */}
      {c.fromStageLabel && c.reason && !isSystemReason(c.reason) && (
        <span className="history-note">
          {[c.reason, c.note].filter(Boolean).join(": ")}
        </span>
      )}
    </li>
  );
}

function Enquiry({ enquiry: p }: { enquiry: PreviousEnquiry }) {
  const [badge, outcome] = outcomeOf(p);
  const sources = [
    p.sourceCode,
    ...p.sourceTouches.map((t) => t.sourceCode),
  ].filter((s, i, all): s is string => !!s && all.indexOf(s) === i);
  return (
    <div className="previous-body">
      <p className="lw-chips">
        <span className={`badge ${badge}`}>{outcome}</span>
        <span className="text-subtle">
          {p.assignedUserName ? `with ${p.assignedUserName}` : "unassigned"}
        </span>
        {p.openable && (
          <Link className="row-link" to={`/crm/leads/${p.publicId}`}>
            Open this lead
          </Link>
        )}
      </p>
      <dl className="detail-list">
        <div>
          <dt>Registrations</dt>
          <dd className="lead-tags">
            {p.registrations.length === 0 ? (
              <span className="text-subtle">None</span>
            ) : (
              p.registrations.map((v) => (
                <RegPlate key={v} vrm={v} primary={v === p.vehicleRegistration} />
              ))
            )}
          </dd>
        </div>
        <div>
          <dt>Sources</dt>
          <dd className="lead-tags">
            {sources.map((s) => (
              <SourceChip key={s} code={s} primary={s === p.sourceCode && sources.length > 1} />
            ))}
          </dd>
        </div>
        {p.closedAt && (
          <div>
            <dt>{p.outcome === "WON" ? "Won" : "Lost"}</dt>
            <dd>
              {formatDate(p.closedAt)}
              {p.lostNote && <span className="history-note">{p.lostNote}</span>}
            </dd>
          </div>
        )}
      </dl>

      <h3 className="previous-heading">Status changes</h3>
      {p.statusChanges.length === 0 ? (
        <p className="text-subtle">None recorded.</p>
      ) : (
        <ol className="history-list">
          {withCorrections(p.statusChanges, p.deposits).map((step, i) =>
            step.correction ? (
              // ADR-146: a move above or below still says what was typed first.
              <li key={`${step.correction.at}-${i}`}>
                <span className="history-when">{formatDate(step.correction.at)}</span>
                Deposit corrected: {step.correction.from} to {step.correction.to}
                {step.correction.by && <span className="text-subtle"> by {step.correction.by}</span>}
                <span className="history-note">{step.correction.reason}</span>
              </li>
            ) : (
              <Change key={`${step.change.at}-${i}`} change={step.change} />
            ),
          )}
        </ol>
      )}

      <h3 className="previous-heading">Who had it</h3>
      {p.assignments.length === 0 ? (
        <p className="text-subtle">Never assigned.</p>
      ) : (
        <ol className="history-list">
          {p.assignments.map((a, i) => (
            <li key={`${a.assignedAt}-${i}`}>
              <span className="history-when">{formatDate(a.assignedAt)}</span>
              {a.toUserName ? `Given to ${a.toUserName}` : "Unassigned"}
              {a.actorName && <span className="text-subtle"> by {a.actorName}</span>}
              {a.reason && <span className="history-note">{a.reason}</span>}
            </li>
          ))}
        </ol>
      )}

      <h3 className="previous-heading">Communication</h3>
      {p.messages.length === 0 ? (
        <p className="text-subtle">No messages.</p>
      ) : (
        <TimelineList
          full
          entries={p.messages.map((m) => ({ key: String(m.id), at: m.occurredAt, message: m }))}
          label={`Messages of the enquiry of ${formatDate(p.createdAt)}, oldest first`}
        />
      )}
    </div>
  );
}
