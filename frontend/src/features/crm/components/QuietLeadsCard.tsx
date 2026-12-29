import { useEffect } from "react";
import { Link, useLocation } from "react-router-dom";
import CopyButton from "@/components/ui/CopyButton";
import { useMissedNudges, useQuietLeads } from "@/features/crm/quietLeads";
import { quietText } from "@/features/crm/temperature";
import { useStepLimit } from "@/lib/useStepLimit";
import { formatDate } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

/**
 * Leads that have gone quiet (ADR-150, user 29 Dec 09:49). On My day the salesperson sees their own
 * after 48 hours with nothing recorded; `team` shows the managers the ones whose nudges were missed.
 * Recording something on the lead, or booking something, takes it off the list; nothing is
 * reassigned.
 */
export default function QuietLeadsCard({ team = false }: { team?: boolean }) {
  const allowed = useCan(team ? P.crmAssignLead : P.crmMoveLead);
  const own = useQuietLeads(allowed && !team);
  const missed = useMissedNudges(allowed && team);
  const list = team ? missed : own;
  const items = list.data ?? [];
  const rows = useStepLimit<HTMLDivElement>(items.length, 10);
  const id = team ? "missed-title" : "quiet-title";
  const { hash } = useLocation();
  const drawn = items.length > 0;
  // The bells link here, and the card is drawn only once the list has come.
  useEffect(() => {
    if (drawn && hash === `#${id}`)
      document.getElementById(id)?.scrollIntoView({ block: "start" });
  }, [drawn, hash, id]);
  // Nothing quiet: nothing to say. A failure is said.
  if (!allowed || list.isLoading || (list.data && items.length === 0))
    return null;
  return (
    <section className="card" aria-labelledby={id}>
      <div className="card-heading">
        <h2 id={id}>{team ? "Missed nudges" : "Quiet leads"}</h2>
        {items.length > 0 && (
          <span className="badge badge-warning">{items.length}</span>
        )}
      </div>
      <p className="text-muted">
        {team
          ? "Their salesperson was nudged twice and nothing has been recorded since. Nothing is reassigned automatically."
          : "Nothing recorded for 48 hours and nothing booked. Contact the customer, then record it or schedule the next step."}
      </p>
      {list.isError ? (
        <p className="form-error" role="alert">
          Could not load the quiet leads.
        </p>
      ) : (
        <div className="table-wrap">
          <table className="data-table phone-rows">
            <thead>
              <tr>
                <th scope="col">Lead</th>
                {team && <th scope="col">Salesperson</th>}
                <th scope="col">Quiet for</th>
                <th scope="col">Stage</th>
              </tr>
            </thead>
            <tbody>
              {items.slice(0, rows.limit).map((l) => (
                <tr key={l.publicId}>
                  <td>
                    <Link to={`/crm/leads/${l.publicId}`}>{l.name}</Link>
                    {l.vehicleRegistration && (
                      <span className="text-muted">
                        {" "}
                        · {l.vehicleRegistration}{" "}
                        <CopyButton text={l.vehicleRegistration} />
                      </span>
                    )}
                  </td>
                  {team && <td>{l.assignedUserName}</td>}
                  <td title={`Since ${formatDate(l.quietSince)}`}>
                    <span className="badge badge-warning">
                      {quietText(l.hoursQuiet)}
                    </span>
                  </td>
                  <td>{l.stageLabel}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {rows.more && (
        <button
          type="button"
          className="button-ghost"
          onClick={rows.showMore}
        >
          Show {Math.min(10, rows.left)} more of {rows.left}
        </button>
      )}
    </section>
  );
}
