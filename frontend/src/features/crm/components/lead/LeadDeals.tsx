import { useState } from "react";
import Icon from "@/components/ui/Icon";
import TableScroll from "@/components/ui/TableScroll";
import CorrectDepositDialog from "@/features/crm/components/CorrectDepositDialog";
import { RegPlate } from "@/features/crm/components/LeadTags";
import { correctionLines, typedDeposits } from "@/features/crm/deposits";
import { DEPOSIT_METHODS } from "@/features/crm/stageDetails";
import type { LeadDetail } from "@/features/crm/types";
import { FINANCE_STATUS, type Finance } from "@/features/documents/customerDocuments";
import { formatDate, formatMoney } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

/**
 * The Quotes & deals tab (ADR-158): what was paid on the lead and what is still needed before it can
 * be won, with the finance status. Cargem has no quotes yet and the tab says so.
 */
export default function LeadDeals({
  lead: l,
  outcome,
  finance,
  onDocuments,
}: {
  lead: LeadDetail;
  /** "Won", "Lost: reason", or the stage of an open lead. */
  outcome: string;
  finance?: Finance | undefined;
  /** Opens the Documents tab, where finance is handled. */
  onDocuments: () => void;
}) {
  const [correcting, setCorrecting] = useState(false);
  // ADR-146: a Sales Manager or System Admin puts right a deposit that was typed wrongly, also on a
  // lead that was moved back or lost.
  const canCorrect = useCan(P.crmConfigure);
  const correctable = canCorrect ? typedDeposits(l.deposits) : [];
  const deposits = l.deposits ?? [];
  const corrections = correctionLines(l.deposits);
  const needed = l.onRecord?.neededForWon;
  const isOpen = !l.wonAt && !l.lostAt;
  const closedAt = l.wonAt ?? l.lostAt;
  const financeStatus = finance && FINANCE_STATUS[finance.status];

  return (
    <div className="lw-pane">
      <section aria-labelledby="deal-title">
        <h2 id="deal-title">Deal</h2>
        <dl className="detail-list">
          <div>
            <dt>{isOpen ? "Stage" : "Outcome"}</dt>
            <dd>
              {outcome}
              {closedAt && (
                <span className="history-note">{formatDate(closedAt)}</span>
              )}
            </dd>
          </div>
          {isOpen && (
            <div>
              <dt>Still needed before Won</dt>
              <dd>{needed ? formatMoney(needed) : "Nothing, the deposit is recorded"}</dd>
            </div>
          )}
          <div>
            <dt>Finance</dt>
            <dd className="lw-inline">
              {financeStatus ? (
                <span className={`badge ${financeStatus.tone}`}>
                  {financeStatus.label}
                </span>
              ) : (
                <span className="text-subtle">None</span>
              )}
              <button type="button" className="long-text-more" onClick={onDocuments}>
                Open documents and finance
              </button>
            </dd>
          </div>
        </dl>
      </section>

      <section aria-labelledby="deposits-title">
        <div className="lw-pane-head">
          <h2 id="deposits-title">Deposits</h2>
          {correctable.length > 0 && (
            <button
              type="button"
              className="button-secondary lw-small"
              onClick={() => setCorrecting(true)}
            >
              <Icon name="pencil" size={13} /> Correct deposit
            </button>
          )}
        </div>
        {deposits.length === 0 ? (
          <p className="text-subtle">
            No deposit recorded. It is asked for when the lead moves to
            Reserved / Deposit.
          </p>
        ) : (
          <TableScroll label="Deposits">
            <table className="data-table">
              <thead>
                <tr>
                  <th scope="col">Amount</th>
                  <th scope="col">Paid by</th>
                  <th scope="col">Car</th>
                  <th scope="col">When</th>
                  <th scope="col">Recorded by</th>
                </tr>
              </thead>
              <tbody>
                {deposits.map((d) => (
                  <tr key={d.id}>
                    <td>
                      <strong>{formatMoney(d.amount)}</strong>
                    </td>
                    <td>
                      {DEPOSIT_METHODS.find((m) => m.code === d.method)?.label ??
                        "Reservation email"}
                    </td>
                    <td>
                      {d.registration ? (
                        <RegPlate vrm={d.registration} copy={false} />
                      ) : (
                        <span className="text-subtle">None</span>
                      )}
                    </td>
                    <td>{formatDate(d.reservedAt)}</td>
                    <td>
                      {d.recordedByName ?? (
                        <span className="text-subtle">
                          {d.method ? "Not recorded" : "System"}
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </TableScroll>
        )}
        {corrections.length > 0 && (
          <ul className="history-list lw-corrections" aria-label="Corrections">
            {corrections.map((c, i) => (
              <li key={`${c.at}-${i}`}>
                Corrected from {c.from} to {c.to}
                <span className="history-note">
                  {c.reason} · by {c.by ?? "a former user"} · {formatDate(c.at)}
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section aria-labelledby="quotes-title">
        <h2 id="quotes-title">Quotes</h2>
        <p className="text-subtle">
          Cargem does not make quotes yet, so there are none to show here.
        </p>
      </section>

      {correcting && correctable.length > 0 && (
        <CorrectDepositDialog
          leadPublicId={l.publicId}
          deposits={correctable}
          onClose={() => setCorrecting(false)}
        />
      )}
    </div>
  );
}
