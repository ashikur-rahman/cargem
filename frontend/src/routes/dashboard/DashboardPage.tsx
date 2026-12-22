import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { activitiesApi, bookingLink } from "@/features/crm/activities";
import { crmApi } from "@/features/crm/api";
import { ReviewDueCard } from "@/features/crm/components/LeadReview";
import { useReviewDue } from "@/features/crm/reviews";
import LeadAlertsBell from "@/features/crm/components/LeadAlertsBell";
import type { LeadBoard } from "@/features/crm/types";
import Icon, { type IconName } from "@/components/ui/Icon";
import { stageIcon } from "@/features/crm/stageIcons";
import { ErrorState, TableSkeleton } from "@/components/feedback/States";
import NewEnquiryButton from "@/features/crm/components/NewEnquiryButton";
import { formatDate, londonDay } from "@/lib/format";
import { useCan, useSession, P } from "@/lib/permissions";

/**
 * Dashboard (ROUTE-05, meeting 2026-12-17 §4). Every number is read from the existing CRM endpoints
 * and says what it counts; nothing is invented. Scope follows the server: someone who assigns leads
 * sees the dealership's team, a salesperson sees their own leads (the board is scoped by the API).
 * Figures that need modules not built yet (reservations, deposits, deal value) are not shown.
 */
export default function DashboardPage() {
  const session = useSession();
  const canViewLeads = useCan(P.crmViewLead);
  const canAssign = useCan(P.crmAssignLead);
  const canViewReports = useCan(P.reportsView);

  const board = useQuery({
    queryKey: ["crm", "board", false],
    queryFn: () => crmApi.board(false),
    enabled: canViewLeads,
  });
  const day = useQuery({
    queryKey: ["crm", "my-day", "me"],
    queryFn: () => activitiesApi.myDay(),
    enabled: canViewLeads,
  });
  const review = useReviewDue(canAssign);

  const greeting = greet(new Date());
  const header = (
    <header className="page-header">
      <div>
        {/* The lead warnings as a bell beside the greeting (client 22 Dec). */}
        <div className="page-title-row">
          <h1>
            {greeting}, {session.user.firstName}
          </h1>
          <LeadAlertsBell title="Dashboard alerts" />
        </div>
        <p className="page-subtitle">
          {new Intl.DateTimeFormat("en-GB", {
            weekday: "long",
            day: "numeric",
            month: "long",
            timeZone: "Europe/London",
          }).format(new Date())}
          {canViewLeads && (canAssign ? " · Team view" : " · Your leads")}
        </p>
      </div>
      {canViewLeads && <NewEnquiryButton />}
    </header>
  );

  if (!canViewLeads) {
    return (
      <main className="page">
        {header}
        <section className="card">
          <h2>Welcome</h2>
          <p className="text-muted">
            Your role has no sales pipeline. Use the menu to reach the pages you
            can work on.
          </p>
        </section>
      </main>
    );
  }

  if (board.isLoading || day.isLoading) {
    return (
      <main className="page">
        {header}
        <TableSkeleton rows={6} columns={4} />
      </main>
    );
  }
  if (board.isError || !board.data) {
    return (
      <main className="page">
        {header}
        <ErrorState
          message="Could not load the dashboard."
          onRetry={() => void board.refetch()}
        />
      </main>
    );
  }

  const b = board.data;
  const open = b.columns.flatMap((c) =>
    c.leads.filter((l) => l.open !== false),
  );
  const unassigned = open.filter((l) => l.assignedUserId == null).length;
  const breached = open.filter((l) => l.ageing === "BREACHED").length;
  // Leads that came in today, London time (client 17 Dec), counted once per customer profile
  // (client 18 Dec): one person asking about three cars is one. A lead with no profile counts alone.
  const today = londonDay(new Date());
  const newToday = new Set(
    b.columns
      .flatMap((c) => c.leads)
      .filter((l) => londonDay(l.createdAt) === today)
      .map((l) => l.customerPublicId ?? l.publicId),
  ).size;
  const d = day.data;

  return (
    <main className="page dashboard">
      {header}

      <section className="kpi-grid" aria-label="Key figures">
        <Kpi
          icon="workflow"
          value={b.totalOpen}
          label="Open leads"
          help={
            canAssign
              ? "Not won or lost, all salespeople"
              : "Assigned to you, not won or lost"
          }
          feature
        />
        <Kpi
          icon="sprout"
          value={newToday}
          label="New leads today"
          help={
            canAssign
              ? "Customers who enquired since midnight"
              : "Your customers who enquired since midnight"
          }
          to="/crm/leads?received=today"
        />
        {canAssign && (
          <Kpi
            icon="user-plus"
            value={unassigned}
            label="Unassigned"
            help="Open leads nobody holds yet"
            warn={unassigned > 0}
          />
        )}
        <Kpi
          icon="calendar-x"
          value={breached}
          label="Over time in stage"
          help="Past the stage's day limit"
          warn={breached > 0}
        />
        {d && (
          <Kpi
            icon="alarm-clock"
            value={d.overdue}
            label="Overdue follow-ups"
            help="Your follow-ups past their time"
            warn={d.overdue > 0}
          />
        )}
        {d && (
          <Kpi
            icon="calendar-check"
            value={d.dueToday}
            label="Due today"
            help="Your follow-ups from now to tonight"
          />
        )}
        {canAssign && (
          <Kpi
            icon="clock"
            value={review.data?.length ?? 0}
            label="48-hour review"
            help="Held 48 h without a reservation"
            warn={(review.data?.length ?? 0) > 0}
          />
        )}
      </section>

      <div className="dash-grid">
        <PipelineCard board={b} />
        {canAssign ? <BySalesperson board={b} /> : <NewestLeads board={b} />}
      </div>

      {canAssign && <ReviewDueCard limit={5} />}

      <div className="dash-grid">
        <section className="card" aria-labelledby="followups-title">
          <div className="card-heading">
            <h2 id="followups-title">Your follow-ups</h2>
            <Link to="/crm/my-day">My day</Link>
          </div>
          {!d || d.overdueAndToday.length === 0 ? (
            <p className="text-muted">Nothing overdue or due today.</p>
          ) : (
            <ul className="dash-list">
              {d.overdueAndToday.slice(0, 6).map((a) => (
                <li key={a.id}>
                  <span
                    className={a.overdue ? "chip chip-down" : "chip chip-hl"}
                  >
                    {a.overdue ? "Overdue" : "Today"}
                  </span>
                  <span className="dash-list-main">
                    <Link to={bookingLink(a) ?? "/crm/my-day"}>
                      {a.leadName}
                    </Link>
                    <span className="text-muted">
                      {" "}
                      · {a.typeLabel}: {a.subject}
                    </span>
                  </span>
                  <span className="text-muted">{formatDate(a.dueAt)}</span>
                </li>
              ))}
            </ul>
          )}
        </section>
        {canAssign ? <NewestLeads board={b} /> : null}
        {canViewReports && canAssign && (
          <section className="card" aria-labelledby="reports-title">
            <h2 id="reports-title">Sales performance</h2>
            <p className="text-muted">
              Conversion by source, salesperson and team, with date filters and
              print.
            </p>
            <Link to="/crm/reports" className="button-secondary">
              Open reports
            </Link>
          </section>
        )}
      </div>
    </main>
  );
}

function greet(now: Date): string {
  const hour = Number(
    new Intl.DateTimeFormat("en-GB", {
      hour: "numeric",
      hour12: false,
      timeZone: "Europe/London",
    }).format(now),
  );
  return hour < 12
    ? "Good morning"
    : hour < 18
      ? "Good afternoon"
      : "Good evening";
}

function Kpi({
  icon,
  value,
  label,
  help,
  warn = false,
  feature = false,
  to,
}: {
  to?: string;
  icon: IconName;
  value: number;
  label: string;
  help: string;
  warn?: boolean;
  feature?: boolean;
}) {
  const body = (
    <>
      <div className="kpi-top">
        <span className="kpi-label">{label}</span>
        <span className="kpi-icon">
          <Icon name={icon} size={16} />
        </span>
      </div>
      <span className="kpi-value">{value}</span>
      <span className={warn ? "chip chip-warn" : "kpi-help"}>{help}</span>
    </>
  );
  const className = `kpi-card${feature ? " kpi-feature" : ""}`;
  return to ? (
    <Link to={to} state={{ chosen: true }} className={`${className} kpi-link`}>
      {body}
    </Link>
  ) : (
    <div className={className}>{body}</div>
  );
}

/** Open leads in each stage of the board, as bars, linking to the board. */
function PipelineCard({ board }: { board: LeadBoard }) {
  const stages = board.columns.filter((c) => c.code !== "WON");
  const largest = Math.max(1, ...stages.map((c) => c.count));
  return (
    <section className="card" aria-labelledby="pipeline-title">
      <div className="card-heading">
        <h2 id="pipeline-title">Pipeline by stage</h2>
        <Link to="/crm/leads?view=board">Open the board</Link>
      </div>
      <p className="text-muted">{board.totalOpen} open leads</p>
      <ul className="stage-bars">
        {stages.map((c) => (
          <li key={c.code} className="stage-bar">
            <span className="stage-label-with-icon">
              <Icon name={stageIcon(c.code)} size={14} />
              {c.label}
            </span>
            <span className="stage-bar-track" aria-hidden="true">
              <span
                className="stage-bar-fill"
                style={{
                  width: `${(c.count / largest) * 100}%`,
                  display: "block",
                }}
              />
            </span>
            <strong>{c.count}</strong>
          </li>
        ))}
      </ul>
    </section>
  );
}

/** Open leads held by each salesperson: the lead distribution a manager balances. */
function BySalesperson({ board }: { board: LeadBoard }) {
  const counts = new Map<string, number>();
  for (const c of board.columns) {
    for (const l of c.leads) {
      if (l.open === false) continue;
      const who = l.assignedUserName ?? "Unassigned";
      counts.set(who, (counts.get(who) ?? 0) + 1);
    }
  }
  const rows = [...counts.entries()].sort((a, b) => b[1] - a[1]);
  const largest = Math.max(1, ...rows.map((r) => r[1]));
  return (
    <section className="card" aria-labelledby="distribution-title">
      <div className="card-heading">
        <h2 id="distribution-title">Open leads by salesperson</h2>
        <Link to="/crm/assignment">Lead assignment</Link>
      </div>
      {rows.length === 0 ? (
        <p className="text-muted">No open leads.</p>
      ) : (
        <ul className="stage-bars">
          {rows.map(([who, n]) => (
            <li key={who} className="stage-bar">
              <span>{who}</span>
              <span className="stage-bar-track" aria-hidden="true">
                <span
                  className="stage-bar-fill dash-fill-2"
                  style={{ width: `${(n / largest) * 100}%`, display: "block" }}
                />
              </span>
              <strong>{n}</strong>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

/** The five newest open leads in scope. */
function NewestLeads({ board }: { board: LeadBoard }) {
  const newest = board.columns
    .flatMap((c) => c.leads.filter((l) => l.open !== false))
    .filter((l) => l.createdAt)
    .sort((x, y) => (y.createdAt ?? "").localeCompare(x.createdAt ?? ""))
    .slice(0, 5);
  return (
    <section className="card" aria-labelledby="newest-title">
      <div className="card-heading">
        <h2 id="newest-title">Newest leads</h2>
        <Link to="/crm/leads">All leads</Link>
      </div>
      {newest.length === 0 ? (
        <p className="text-muted">No open leads.</p>
      ) : (
        <ul className="dash-list">
          {newest.map((l) => (
            <li key={l.publicId}>
              <span className="avatar-tile" aria-hidden="true">
                {(l.customerName ?? "?").charAt(0).toUpperCase()}
              </span>
              <span className="dash-list-main">
                <Link to={`/crm/leads/${l.publicId}`}>{l.customerName}</Link>
                <span className="text-muted">
                  {" "}
                  · {l.stageLabel}
                  {l.assignedUserName
                    ? ` · ${l.assignedUserName}`
                    : " · Unassigned"}
                </span>
              </span>
              {l.createdAt && (
                <span className="text-muted">{formatDate(l.createdAt)}</span>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
