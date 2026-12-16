import { useMemo, useState } from "react";
import type { Drill, Monthly, MonthlyRow, ReportFilters } from "@/features/crm/reports";

type Column = "name" | "team" | "assigned" | "won" | "lost" | "inProgress";
const PAGE = 10;

const COLUMNS: { key: Column; label: string; metric?: Drill["metric"]; help: string }[] = [
  { key: "name", label: "Sales executive", help: "" },
  { key: "team", label: "Team", help: "" },
  { key: "assigned", label: "Leads assigned", metric: "ASSIGNED", help: "Given to them in the month" },
  { key: "won", label: "Leads won", metric: "WON", help: "Sold in the month while theirs" },
  { key: "lost", label: "Leads lost", metric: "MONTH_LOST", help: "Lost in the month while theirs" },
  { key: "inProgress", label: "Work in progress", metric: "WIP", help: "Open and theirs at month end" },
];

/**
 * Section 6, the monthly table (ADR-108). The server sends one row per salesperson and the totals;
 * this component only searches, sorts and pages them, and opens the leads behind a number.
 */
export function MonthlyTable({
  data,
  filters,
  onDrill,
}: {
  data: Monthly;
  filters: ReportFilters;
  onDrill: (d: Drill) => void;
}) {
  const [search, setSearch] = useState("");
  const [sort, setSort] = useState<{ key: Column; desc: boolean }>({ key: "name", desc: false });
  const [page, setPage] = useState(0);

  const rows = useMemo(() => {
    const term = search.trim().toLowerCase();
    const found = data.rows.filter((r) => r.name.toLowerCase().includes(term));
    const value = (r: MonthlyRow) => (sort.key === "team" ? (r.team ?? "") : r[sort.key]);
    return [...found].sort((a, b) => {
      const x = value(a);
      const y = value(b);
      const c = typeof x === "number" && typeof y === "number" ? x - y : String(x).localeCompare(String(y));
      return sort.desc ? -c : c;
    });
  }, [data.rows, search, sort]);
  const pages = Math.max(1, Math.ceil(rows.length / PAGE));
  const current = Math.min(page, pages - 1);
  const onPage = (i: number) => i >= current * PAGE && i < current * PAGE + PAGE;

  const drill = (metric: Drill["metric"], label: string, row?: MonthlyRow) =>
    onDrill({
      title: `${label}${row ? `: ${row.name}` : ", all shown"} (${data.period.from.slice(0, 7)})`,
      metric,
      year: data.year,
      month: data.month,
      ...(row ? { userId: String(row.userId) } : {}),
      filters: { userId: filters.userId, teamId: filters.teamId, source: filters.source },
    });

  const cell = (n: number, metric: Drill["metric"], label: string, row?: MonthlyRow) =>
    n === 0 ? (
      <span className="zero">0</span>
    ) : (
      <button type="button" className="link-button" onClick={() => drill(metric, label, row)} aria-label={`${label}: ${n}. Show the leads`}>
        {n}
      </button>
    );

  return (
    <>
      <div className="toolbar no-print">
        <div className="toolbar-field">
          <label htmlFor="monthly-search">Find a salesperson</label>
          <input
            id="monthly-search"
            type="search"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
          />
        </div>
      </div>
      {data.rows.length === 0 ? (
        <p className="text-muted">No sales executives match these filters.</p>
      ) : (
        <div className="table-wrap">
          <table className="data-table report-table monthly-table">
            <thead>
              <tr>
                {COLUMNS.map((c) => {
                  const active = sort.key === c.key;
                  return (
                    <th
                      key={c.key}
                      scope="col"
                      aria-sort={active ? (sort.desc ? "descending" : "ascending") : "none"}
                      className={c.metric ? "numeric" : undefined}
                    >
                      <button
                        type="button"
                        className="sort-button"
                        onClick={() => setSort({ key: c.key, desc: active ? !sort.desc : c.metric !== undefined })}
                      >
                        {c.label}
                        <span aria-hidden="true">{active ? (sort.desc ? " ↓" : " ↑") : " ⇅"}</span>
                      </button>
                      {c.help && <span className="th-help">{c.help}</span>}
                    </th>
                  );
                })}
              </tr>
            </thead>
            <tbody>
              {/* Every row is rendered so a printout has them all; rows off this page are hidden on screen. */}
              {rows.map((r, i) => (
                <tr key={r.userId} className={onPage(i) ? undefined : "off-page"}>
                  <th scope="row">{r.name}</th>
                  <td className="nowrap">{r.team ?? <span className="text-muted">No team</span>}</td>
                  <td className="numeric">{cell(r.assigned, "ASSIGNED", "Leads assigned", r)}</td>
                  <td className="numeric">{cell(r.won, "WON", "Leads won", r)}</td>
                  <td className="numeric">{cell(r.lost, "MONTH_LOST", "Leads lost", r)}</td>
                  <td className="numeric">{cell(r.inProgress, "WIP", "Work in progress", r)}</td>
                </tr>
              ))}
              {rows.length === 0 && (
                <tr>
                  <td colSpan={6} className="text-muted">
                    No salesperson matches “{search}”.
                  </td>
                </tr>
              )}
            </tbody>
            <tfoot>
              <tr>
                <th scope="row">Total</th>
                <td className="text-muted nowrap">Each lead once</td>
                <td className="numeric">{cell(data.totals.assigned, "ASSIGNED", "Leads assigned")}</td>
                <td className="numeric">{cell(data.totals.won, "WON", "Leads won")}</td>
                <td className="numeric">{cell(data.totals.lost, "MONTH_LOST", "Leads lost")}</td>
                <td className="numeric">{cell(data.totals.inProgress, "WIP", "Work in progress")}</td>
              </tr>
            </tfoot>
          </table>
        </div>
      )}
      {pages > 1 && (
        <nav className="pager no-print" aria-label="Pages">
          <button type="button" className="button-secondary" disabled={current === 0} onClick={() => setPage(current - 1)}>
            Previous
          </button>
          <span className="text-muted">
            Page {current + 1} of {pages}
          </span>
          <button type="button" className="button-secondary" disabled={current + 1 >= pages} onClick={() => setPage(current + 1)}>
            Next
          </button>
        </nav>
      )}
    </>
  );
}
