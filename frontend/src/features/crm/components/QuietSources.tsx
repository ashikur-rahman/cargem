import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { type SourceHealth, sinceText, sourcesApi } from "@/features/crm/sources";
import { formatDate } from "@/lib/format";
import { useCan, P } from "@/lib/permissions";

function useSourceHealth(enabled: boolean) {
  return useQuery({
    queryKey: ["crm", "source-health"],
    queryFn: () => sourcesApi.health(),
    enabled,
    refetchInterval: 5 * 60_000,
  });
}

/**
 * The warning at the top of Leads and My day (ADR-107): which sources have sent no automatic lead for
 * longer than their window. Shown only to those who may assign leads; the API refuses everyone else.
 */
export function QuietSourcesWarning() {
  const canSee = useCan(P.crmAssignLead);
  const health = useSourceHealth(canSee);
  const quiet = (health.data ?? []).filter((s) => s.status === "QUIET");
  if (!canSee || quiet.length === 0) return null;
  return (
    <div className="notice notice-warning" role="status">
      <strong>
        {quiet.length === 1 ? "A lead source has gone quiet" : `${quiet.length} lead sources have gone quiet`}:
      </strong>{" "}
      {quiet
        .map((s) => `${s.label}, last automatic lead ${sinceText(s.lastAutomaticLeadAt)}`)
        .join("; ")}
      . Check the advert or the mailbox. <Link to="/crm/assignment#sources-title">Lead sources</Link>
    </div>
  );
}

const WINDOWS = [6, 12, 24, 48, 72, 168];

const WEIGHTS = [
  { value: 5, label: "5, highest" },
  { value: 4, label: "4" },
  { value: 3, label: "3, normal" },
  { value: 2, label: "2" },
  { value: 1, label: "1, lowest" },
];

const STATUS: Record<SourceHealth["status"], { text: string; badge: string }> = {
  OK: { text: "Receiving", badge: "badge-success" },
  QUIET: { text: "Quiet", badge: "badge-danger" },
  NOT_WATCHED: { text: "Not watched", badge: "badge-muted" },
};

/** The Lead sources table on the Lead assignment page; the window is editable with crm.configure. */
export function SourceHealthTable() {
  const canConfigure = useCan(P.crmConfigure);
  const queryClient = useQueryClient();
  const health = useSourceHealth(true);
  const save = useMutation({
    mutationFn: ({ code, hours }: { code: string; hours: number | null }) => sourcesApi.setWindow(code, hours),
    onSuccess: (data) => queryClient.setQueryData(["crm", "source-health"], data),
  });
  const saveWeight = useMutation({
    mutationFn: ({ code, weight }: { code: string; weight: number }) => sourcesApi.setWeight(code, weight),
    onSuccess: (data) => queryClient.setQueryData(["crm", "source-health"], data),
  });

  return (
    <section className="card" aria-labelledby="sources-title">
      <h2 id="sources-title">Lead sources</h2>
      <p className="text-muted">
        A source is quiet when it has sent no lead by email or API for longer than its window. Leads typed in by
        staff do not count, so a phoned-in enquiry cannot hide a broken advert feed.
      </p>
      <p className="text-muted">
        <strong>Weight</strong> decides the order of automatic assignment: leads from heavier sources are given out
        first, and each weight has its own turn order, so the high-value leads rotate across the sales executives
        instead of all going to one person. A change applies from the next run.
      </p>
      {health.isLoading && <p className="text-muted">Loading…</p>}
      {health.isError && (
        <p className="form-error" role="alert">
          Could not load the lead sources.
        </p>
      )}
      {health.data && (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Source</th>
                <th scope="col">Last automatic lead</th>
                <th scope="col">Leads, last 7 days</th>
                <th scope="col">Weight</th>
                <th scope="col">Warn after</th>
                <th scope="col">Status</th>
              </tr>
            </thead>
            <tbody>
              {health.data.map((s) => (
                <tr key={s.code}>
                  <td>{s.label}</td>
                  <td>{s.lastAutomaticLeadAt ? formatDate(s.lastAutomaticLeadAt) : <span className="text-subtle">Never</span>}</td>
                  <td>{s.leadsLast7Days}</td>
                  <td>
                    {canConfigure ? (
                      <select
                        aria-label={`Weight, ${s.label}`}
                        value={s.weight}
                        disabled={saveWeight.isPending}
                        onChange={(e) => saveWeight.mutate({ code: s.code, weight: Number(e.target.value) })}
                      >
                        {WEIGHTS.map((w) => (
                          <option key={w.value} value={w.value}>
                            {w.label}
                          </option>
                        ))}
                      </select>
                    ) : (
                      (WEIGHTS.find((w) => w.value === s.weight)?.label ?? s.weight)
                    )}
                  </td>
                  <td>
                    {canConfigure ? (
                      <select
                        aria-label={`Warn after, ${s.label}`}
                        value={s.quietAfterHours === undefined ? "" : String(s.quietAfterHours)}
                        disabled={save.isPending}
                        onChange={(e) =>
                          save.mutate({ code: s.code, hours: e.target.value === "" ? null : Number(e.target.value) })
                        }
                      >
                        <option value="">Default{s.lastAutomaticLeadAt ? " (48 hours)" : " (not watched)"}</option>
                        {WINDOWS.map((h) => (
                          <option key={h} value={h}>
                            {h < 48 ? `${h} hours` : `${h / 24} days`}
                          </option>
                        ))}
                        <option value="0">Do not watch</option>
                      </select>
                    ) : s.effectiveHours ? (
                      `${s.effectiveHours} hours`
                    ) : (
                      "—"
                    )}
                  </td>
                  <td>
                    <span className={`badge ${STATUS[s.status].badge}`}>{STATUS[s.status].text}</span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {saveWeight.isError && (
        <p className="form-error" role="alert">
          {saveWeight.error instanceof Error ? saveWeight.error.message : "Weight not saved."}
        </p>
      )}
      {save.isError && (
        <p className="form-error" role="alert">
          {save.error instanceof Error ? save.error.message : "Not saved."}
        </p>
      )}
    </section>
  );
}
