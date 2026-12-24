import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { useSearchParams } from "react-router-dom";
import TableScroll from "@/components/ui/TableScroll";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import { BarChart, Donut } from "@/features/crm/components/reports/Charts";
import { MonthlyTable } from "@/features/crm/components/reports/MonthlyTable";
import { DrillDialog, LeadTable } from "@/features/crm/components/reports/ReportLeads";
import Pager from "@/components/ui/Pager";
import { type PrintInfo, ReportSection } from "@/features/crm/components/reports/ReportSection";
import { printReport, STAGE_COLOURS } from "@/features/crm/print";
import {
  type Drill,
  filtersText,
  MONTHS,
  type Overview,
  periodText,
  type ReportFilters,
  reportsApi,
} from "@/features/crm/reports";
import { ApiError } from "@/lib/api-client";
import { formatDate } from "@/lib/format";
import ForbiddenPage from "@/routes/errors/ForbiddenPage";
import { StatCard } from "@/features/crm/components/StatCard";

/**
 * Sales performance and analytics (US-CRM-051, ADR-108). Six sections over one set of filters kept
 * in the URL. The server computes every figure; each one opens the leads behind it, and each section
 * prints on its own.
 */
export default function SalesReportsPage() {
  const [params, setParams] = useSearchParams();
  const filters: ReportFilters = {
    from: params.get("from") ?? undefined,
    to: params.get("to") ?? undefined,
    userId: params.get("user") ?? undefined,
    teamId: params.get("team") ?? undefined,
    source: params.get("source") ?? undefined,
  };
  const [drill, setDrill] = useState<Drill | null>(null);

  const overview = useQuery({
    queryKey: ["crm", "reports", "overview", filters],
    queryFn: () => reportsApi.overview(filters),
    staleTime: 30_000,
  });

  function setParam(key: string, value: string | undefined) {
    const next = new URLSearchParams(params);
    if (value) next.set(key, value);
    else next.delete(key);
    setParams(next, { replace: true });
  }

  if (overview.isLoading) return <TableSkeleton rows={8} columns={4} />;
  if (overview.error instanceof ApiError && overview.error.isForbidden) return <ForbiddenPage />;
  if (overview.isError || !overview.data) {
    return (
      <ErrorState
        message={overview.error instanceof ApiError ? overview.error.message : "Could not load the sales reports."}
        onRetry={() => void overview.refetch()}
      />
    );
  }
  const o = overview.data;
  const scope = filtersText(filters, o.options);
  const generatedAt = formatDate(o.generatedAt);
  const now: PrintInfo = { filters: scope, period: "Position now", generatedAt };
  const inPeriod: PrintInfo = { filters: scope, period: `Period: ${periodText(o.period)}`, generatedAt };
  const open = (d: Omit<Drill, "filters">, f: ReportFilters = filters) => setDrill({ ...d, filters: f });

  return (
    <main className="page report-page">
      <header className="page-header">
        <div>
          <h1>Sales performance</h1>
          <p className="page-subtitle">
            {scope} · Period {periodText(o.period)} · Figures as at {generatedAt}
          </p>
        </div>
        <div className="report-actions no-print">
          <button type="button" className="button-ghost" onClick={() => void overview.refetch()}>
            Refresh
          </button>
          <button type="button" className="button-primary" onClick={() => printReport(null)}>
            Print all
          </button>
        </div>
      </header>
      <div className="print-only print-header report-page-print-header">
        <strong>Cargem · Sales performance</strong>
        <span>{scope}</span>
        <span>Period: {periodText(o.period)}</span>
        <span>Generated {generatedAt}</span>
      </div>

      <FilterBar filters={filters} overview={o} setParam={setParam} onThisMonth={() => {
        const next = new URLSearchParams(params);
        next.delete("from");
        next.delete("to");
        setParams(next, { replace: true });
      }} />

      <section className="stat-grid" aria-label="Headline figures">
        <StatCard value={o.stages.total} label="Open leads" help="Not won or lost, now" />
        <StatCard value={o.workload.unassigned} label="Unassigned" help="Open leads nobody holds" alert={o.workload.unassigned > 0} />
        <StatCard value={o.outcomes.sold} label="Sold" help={`Won in ${periodText(o.period)}, by anyone`} />
        <StatCard value={o.outcomes.lost} label="Lost" help={`Lost in ${periodText(o.period)}, by anyone`} />
      </section>

      <div className="report-grid">
        <ReportSection
          id="rpt-workload"
          title="Leads per sales executive"
          description="Open leads each sales executive holds now. Click a bar to see the leads."
          print={now}
        >
          {o.workload.people.length === 0 ? (
            <p className="text-muted">No sales executives match these filters.</p>
          ) : (
            <BarChart
              rows={o.workload.people.map((p) => ({ key: String(p.userId), label: p.name, value: p.count }))}
              axisLabel="Open leads held now"
              unit="open leads"
              onSelect={(r) =>
                open({ title: `Open leads: ${r.label}`, metric: "OPEN", userId: r.key })
              }
            />
          )}
          <p className="text-muted report-note">
            {o.workload.salespeopleTotal} held by sales executives
            {!filters.userId && !filters.teamId && (
              <>
                {" · "}
                <button
                  type="button"
                  className="link-button"
                  disabled={o.workload.unassigned === 0}
                  onClick={() => open({ title: "Unassigned open leads", metric: "UNASSIGNED" })}
                >
                  {o.workload.unassigned} unassigned
                </button>
                {` · ${o.workload.otherStaff} held by managers or other staff`}
              </>
            )}
          </p>
        </ReportSection>

        <ReportSection
          id="rpt-stages"
          title="Leads by pipeline stage"
          description="Open leads by the stage they are in now. Click a stage to see the leads."
          print={now}
        >
          <Donut
            slices={o.stages.stages.map((s, i) => ({
              key: s.code,
              label: s.label,
              value: s.count,
              percent: s.percent,
              colour: STAGE_COLOURS[i % STAGE_COLOURS.length] ?? "var(--c2)",
            }))}
            total={o.stages.total}
            centreLabel="open leads"
            ariaLabel={`${o.stages.total} open leads by stage: ${o.stages.stages.map((s) => `${s.label} ${s.count}`).join(", ")}`}
            onSelect={(s) => open({ title: `Open leads in ${s.label}`, metric: "STAGE", stage: s.key })}
          />
        </ReportSection>

        <PipelineSection overview={o} filters={filters} print={now} params={params} setParam={setParam} onDrill={setDrill} />

        <OutcomeSection overview={o} print={inPeriod} onOpen={open} />

        <LostReasonsSection overview={o} print={inPeriod} />

        <SourceOutcomeSection overview={o} print={inPeriod} />

        <SlowSection filters={filters} print={{ ...now, period: "Last 24 hours, rolling" }} />

        <MonthlySection filters={filters} scope={scope} params={params} setParam={setParam} onDrill={setDrill} />
      </div>

      <DrillDialog drill={drill} onClose={() => setDrill(null)} />
    </main>
  );
}

function FilterBar({
  filters,
  overview,
  setParam,
  onThisMonth,
}: {
  filters: ReportFilters;
  overview: Overview;
  setParam: (key: string, value: string | undefined) => void;
  onThisMonth: () => void;
}) {
  return (
    <section className="card report-filters no-print" aria-label="Filters">
      <div className="toolbar">
        <div className="toolbar-field">
          <label htmlFor="rpt-from">From</label>
          <input id="rpt-from" type="date" value={filters.from ?? overview.period.from} onChange={(e) => setParam("from", e.target.value || undefined)} />
        </div>
        <div className="toolbar-field">
          <label htmlFor="rpt-to">To</label>
          <input id="rpt-to" type="date" value={filters.to ?? overview.period.to} onChange={(e) => setParam("to", e.target.value || undefined)} />
        </div>
        <div className="toolbar-field">
          <label htmlFor="rpt-team">Team</label>
          <select id="rpt-team" value={filters.teamId ?? ""} onChange={(e) => setParam("team", e.target.value || undefined)}>
            <option value="">All teams</option>
            {overview.options.teams.map((t) => (
              <option key={t.id} value={t.id}>
                {t.label}
              </option>
            ))}
          </select>
        </div>
        <div className="toolbar-field">
          <label htmlFor="rpt-user">Sales executive</label>
          <select id="rpt-user" value={filters.userId ?? ""} onChange={(e) => setParam("user", e.target.value || undefined)}>
            <option value="">All sales executives</option>
            {overview.options.salespeople.map((t) => (
              <option key={t.id} value={t.id}>
                {t.label}
              </option>
            ))}
          </select>
        </div>
        <div className="toolbar-field">
          <label htmlFor="rpt-source">Lead source</label>
          <select id="rpt-source" value={filters.source ?? ""} onChange={(e) => setParam("source", e.target.value || undefined)}>
            <option value="">All sources</option>
            {overview.options.sources.map((t) => (
              <option key={t.id} value={t.id}>
                {t.label}
              </option>
            ))}
          </select>
        </div>
        <button type="button" className="button-secondary" onClick={onThisMonth}>
          This month
        </button>
      </div>
      <p className="text-muted report-note">
        The period applies to Sold and lost. Workload, stages and the slowest-moving leads show the position now; the
        monthly table has its own month.
        {overview.options.teams.length === 0 && " No teams are set up yet, so only All teams is offered."}
      </p>
    </section>
  );
}

function PipelineSection({
  overview,
  filters,
  print,
  params,
  setParam,
  onDrill,
}: {
  overview: Overview;
  filters: ReportFilters;
  print: PrintInfo;
  params: URLSearchParams;
  setParam: (key: string, value: string | undefined) => void;
  onDrill: (d: Drill) => void;
}) {
  const people = overview.options.salespeople;
  const chosen = params.get("exec") ?? filters.userId ?? (overview.workload.people[0] ? String(overview.workload.people[0].userId) : people[0]?.id);
  const name = people.find((p) => p.id === chosen)?.label ?? "";
  const [search, setSearch] = useState("");
  const pipeline = useQuery({
    queryKey: ["crm", "reports", "pipeline", chosen, filters.source],
    queryFn: () => reportsApi.pipeline(chosen ?? "", filters.source),
    enabled: chosen !== undefined,
    staleTime: 30_000,
  });

  return (
    <ReportSection
      id="rpt-pipeline"
      title={name ? `Pipeline: ${name}` : "One sales executive's pipeline"}
      description="Open leads one sales executive holds now, by stage. Click a stage to see the leads."
      print={print}
      actions={
        <div className="toolbar-field exec-picker">
          <label htmlFor="rpt-exec">Sales executive</label>
          <input
            id="rpt-exec"
            list="rpt-exec-list"
            placeholder="Type a name"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              const match = people.find((p) => p.label.toLowerCase() === e.target.value.trim().toLowerCase());
              if (match) setParam("exec", match.id);
            }}
          />
          <datalist id="rpt-exec-list">
            {people.map((p) => (
              <option key={p.id} value={p.label} />
            ))}
          </datalist>
        </div>
      }
    >
      {chosen === undefined ? (
        <p className="text-muted">There are no sales executives yet.</p>
      ) : pipeline.isLoading ? (
        <TableSkeleton rows={4} columns={2} />
      ) : pipeline.isError || !pipeline.data ? (
        <ErrorState message="Could not load this pipeline." onRetry={() => void pipeline.refetch()} />
      ) : (
        <>
          <p className="report-note">
            <strong>{pipeline.data.name}</strong> holds <strong>{pipeline.data.stages.total}</strong> open lead
            {pipeline.data.stages.total === 1 ? "" : "s"}.
          </p>
          <BarChart
            rows={pipeline.data.stages.stages.map((s, i) => ({
              key: s.code,
              label: `${s.label}${s.percent ? ` (${s.percent}%)` : ""}`,
              value: s.count,
              colour: STAGE_COLOURS[i % STAGE_COLOURS.length],
            }))}
            axisLabel="Open leads in the stage now"
            unit="open leads"
            onSelect={(r) =>
              onDrill({
                title: `${pipeline.data.name}: ${r.label}`,
                metric: "STAGE",
                stage: r.key,
                userId: chosen,
                filters: { source: filters.source },
              })
            }
          />
        </>
      )}
    </ReportSection>
  );
}

function OutcomeSection({
  overview,
  print,
  onOpen,
}: {
  overview: Overview;
  print: PrintInfo;
  onOpen: (d: Omit<Drill, "filters">) => void;
}) {
  const out = overview.outcomes;
  return (
    <ReportSection
      id="rpt-outcomes"
      title="Sold and lost"
      description={`Leads won or lost in ${periodText(overview.period)}. Open leads are in neither.`}
      print={print}
    >
      {out.total === 0 ? (
        <p className="text-muted">No lead was won or lost in this period.</p>
      ) : (
        <Donut
          slices={[
            { key: "SOLD", label: "Sold", value: out.sold, percent: out.soldPercent, colour: "var(--chart-good)" },
            { key: "LOST", label: "Lost", value: out.lost, percent: out.lostPercent, colour: "var(--chart-bad)" },
          ]}
          total={out.total}
          centreLabel="completed"
          ariaLabel={`${out.total} completed: ${out.sold} sold, ${out.lost} lost`}
          onSelect={(s) =>
            onOpen({ title: `${s.label} in ${periodText(overview.period)}`, metric: s.key === "SOLD" ? "SOLD" : "LOST" })
          }
        />
      )}
    </ReportSection>
  );
}

/** Why leads were lost in the period (client 17 Dec, after the "why we lose" reference). */
function LostReasonsSection({ overview, print }: { overview: Overview; print: PrintInfo }) {
  const reasons = overview.lostReasons ?? [];
  const total = reasons.reduce((n, r) => n + r.count, 0);
  return (
    <ReportSection
      id="rpt-lost-reasons"
      title="Why leads were lost"
      description={`The reason recorded when each lead was marked lost in ${periodText(overview.period)}.`}
      print={print}
    >
      {total === 0 ? (
        <p className="text-muted">No lead was lost in this period.</p>
      ) : (
        <Donut
          slices={reasons.map((r, i) => ({
            key: r.label,
            label: r.label,
            value: r.count,
            percent: r.percent,
            colour: STAGE_COLOURS[i % STAGE_COLOURS.length] ?? "var(--c2)",
          }))}
          total={total}
          centreLabel="lost"
          ariaLabel={`${total} lost: ${reasons.map((r) => `${r.label} ${r.count}`).join(", ")}`}
        />
      )}
    </ReportSection>
  );
}

/** Sold and lost by lead source in the period (client 17 Dec, after the "won by source" reference). */
function SourceOutcomeSection({ overview, print }: { overview: Overview; print: PrintInfo }) {
  const rows = overview.bySource ?? [];
  const top = Math.max(1, ...rows.map((r) => r.sold + r.lost));
  return (
    <ReportSection
      id="rpt-by-source"
      title="Sold and lost by source"
      description={`Where the leads won or lost in ${periodText(overview.period)} came from. The win rate is sold out of sold and lost.`}
      print={print}
    >
      {rows.length === 0 ? (
        <p className="text-muted">No lead was won or lost in this period.</p>
      ) : (
        <TableScroll label="Sold and lost by source">
          <table className="data-table source-outcomes">
            <thead>
              <tr>
                <th scope="col">Source</th>
                <th scope="col" className="num">
                  Sold
                </th>
                <th scope="col" className="num">
                  Lost
                </th>
                <th scope="col" className="num">
                  Win rate
                </th>
                <th scope="col">
                  <span className="visually-hidden">Sold and lost, as bars</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {rows.map((r) => {
                const done = r.sold + r.lost;
                return (
                  <tr key={r.label}>
                    <th scope="row">{r.label}</th>
                    <td className="num">{r.sold}</td>
                    <td className="num">{r.lost}</td>
                    <td className="num">{done ? `${Math.round((r.sold / done) * 100)}%` : "–"}</td>
                    <td aria-hidden="true">
                      <span className="source-bar">
                        <span className="source-bar-sold" style={{ width: `${(r.sold / top) * 100}%` }} />
                        <span className="source-bar-lost" style={{ width: `${(r.lost / top) * 100}%` }} />
                      </span>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </TableScroll>
      )}
    </ReportSection>
  );
}

function SlowSection({ filters, print }: { filters: ReportFilters; print: PrintInfo }) {
  const [page, setPage] = useState(0);
  const slow = useQuery({
    queryKey: ["crm", "reports", "slow", filters.userId, filters.teamId, filters.source, page],
    queryFn: () => reportsApi.slowLeads(filters, page),
    staleTime: 30_000,
  });
  return (
    <ReportSection
      id="rpt-slow"
      title="Slowest-moving leads"
      description="Open leads with no action by a salesperson in the last 24 hours, longest first. An action is a message, a note, a stage move or a completed follow-up; assignment and incoming emails do not count."
      print={print}
      className="report-wide"
    >
      {slow.isLoading ? (
        <TableSkeleton rows={5} columns={6} />
      ) : slow.isError || !slow.data ? (
        <ErrorState message="Could not load the slowest-moving leads." onRetry={() => void slow.refetch()} />
      ) : slow.data.total === 0 ? (
        <p className="text-muted">Every open lead has had a salesperson action in the last 24 hours.</p>
      ) : (
        <>
          <p className="report-note">
            <strong>{slow.data.total}</strong> lead{slow.data.total === 1 ? "" : "s"} waiting. “Never contacted” means
            no salesperson has acted on it since it arrived; its wait is counted from then.
          </p>
          <LeadTable leads={slow.data.data} mode="slow" />
          <Pager page={slow.data.page} totalPages={slow.data.totalPages} total={slow.data.total} onPage={setPage} />
        </>
      )}
    </ReportSection>
  );
}

/**
 * Won leads (cars sold) by team for the month (ADR-110), summed from the same rows as the table, so a
 * team's bar equals its members' won column. People in no team are one "No team" bar.
 */
function TeamWins({ rows, label }: { rows: { team?: string; won: number }[]; label: string }) {
  if (!rows.some((r) => r.team)) {
    return (
      <p className="report-note text-muted">
        No sales executive is in a team yet, so there is no team chart. Set teams up under Teams.
      </p>
    );
  }
  const byTeam = new Map<string, number>();
  for (const r of rows) {
    const team = r.team || "No team";
    byTeam.set(team, (byTeam.get(team) ?? 0) + r.won);
  }
  const bars = [...byTeam.entries()]
    .sort((a, b) => (a[0] === "No team" ? 1 : b[0] === "No team" ? -1 : b[1] - a[1] || a[0].localeCompare(b[0])))
    .map(([team, won], i) => ({
      key: team,
      label: team,
      value: won,
      colour: team === "No team" ? "var(--color-border-strong)" : (STAGE_COLOURS[i % STAGE_COLOURS.length] ?? "var(--c2)"),
    }));
  return (
    <div className="team-wins">
      <h3>Won leads by team: {label}</h3>
      <BarChart rows={bars} axisLabel="Leads won (cars sold) in the month" unit="won" />
    </div>
  );
}

function MonthlySection({
  filters,
  scope,
  params,
  setParam,
  onDrill,
}: {
  filters: ReportFilters;
  scope: string;
  params: URLSearchParams;
  setParam: (key: string, value: string | undefined) => void;
  onDrill: (d: Drill) => void;
}) {
  const today = new Date();
  const thisYear = Number(new Intl.DateTimeFormat("en-GB", { year: "numeric", timeZone: "Europe/London" }).format(today));
  const thisMonth = Number(new Intl.DateTimeFormat("en-GB", { month: "numeric", timeZone: "Europe/London" }).format(today));
  const year = Number(params.get("year") ?? thisYear);
  const month = Number(params.get("month") ?? thisMonth);
  const monthly = useQuery({
    queryKey: ["crm", "reports", "monthly", year, month, filters.userId, filters.teamId, filters.source],
    queryFn: () => reportsApi.monthly(filters, year, month),
    staleTime: 30_000,
  });
  const years = Array.from({ length: 5 }, (_, i) => thisYear - i);
  const label = `${MONTHS[month - 1] ?? ""} ${year}`;
  const asAt = monthly.data
    ? year === thisYear && month === thisMonth
      ? `month to date; work in progress as at ${formatDate(monthly.data.inProgressAt)}`
      : "work in progress at the end of the month"
    : "";

  return (
    <ReportSection
      id="rpt-monthly"
      title={`Monthly performance: ${label}`}
      description="Only sales executives are listed. Assigned counts leads given to them in the month; won and lost count outcomes in the month, credited to whoever held the lead at that moment. Click a number to see the leads."
      print={{
        filters: scope,
        period: `Month: ${label}${asAt ? ` (${asAt})` : ""}`,
        generatedAt: monthly.data ? formatDate(monthly.data.generatedAt) : "",
      }}
      className="report-wide"
      actions={
        <>
          <div className="toolbar-field">
            <label htmlFor="rpt-month">Month</label>
            <select id="rpt-month" value={month} onChange={(e) => setParam("month", e.target.value)}>
              {MONTHS.map((m, i) =>
                year === thisYear && i + 1 > thisMonth ? null : (
                  <option key={m} value={i + 1}>
                    {m}
                  </option>
                ),
              )}
            </select>
          </div>
          <div className="toolbar-field">
            <label htmlFor="rpt-year">Year</label>
            <select
              id="rpt-year"
              value={year}
              onChange={(e) => {
                const next = Number(e.target.value);
                setParam("year", String(next));
                if (next === thisYear && month > thisMonth) setParam("month", String(thisMonth));
              }}
            >
              {years.map((y) => (
                <option key={y} value={y}>
                  {y}
                </option>
              ))}
            </select>
          </div>
        </>
      }
    >
      {monthly.isLoading ? (
        <TableSkeleton rows={5} columns={6} />
      ) : monthly.isError || !monthly.data ? (
        <ErrorState
          message={monthly.error instanceof ApiError ? monthly.error.message : "Could not load the monthly table."}
          onRetry={() => void monthly.refetch()}
        />
      ) : (
        <>
          <p className="report-note text-muted">
            {label}: {periodText(monthly.data.period)}, {asAt}.
          </p>
          <MonthlyTable data={monthly.data} filters={filters} onDrill={onDrill} />
          <TeamWins rows={monthly.data.rows} label={label} />
        </>
      )}
    </ReportSection>
  );
}
