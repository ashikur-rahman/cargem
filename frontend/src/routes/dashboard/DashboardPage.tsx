import { useSessionQuery } from "@/features/auth/hooks";

/**
 * Authenticated landing page (ROUTE-05 placeholder).
 *
 * MS-0 scope: prove the session, permission list and layout work end to end. The real dashboard
 * arrives in MS-6; this page deliberately shows what the server returned rather than inventing
 * metrics.
 */
export default function DashboardPage() {
  const { data: session, isLoading, isError } = useSessionQuery();

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Dashboard</h1>
          <p className="page-subtitle">
            {session ? `Signed in as ${session.user.firstName} ${session.user.lastName}` : ""}
          </p>
        </div>
      </header>

      {isLoading && <p className="text-muted">Loading…</p>}

      {isError && (
        <div className="state-error" role="alert">
          <h2>Something went wrong</h2>
          <p>We could not load your session. Please refresh.</p>
        </div>
      )}

      {session && (
        <section className="cards">
          <article className="card">
            <h2>Roles</h2>
            <ul className="chip-list">
              {session.roles.map((role) => (
                <li key={role} className="chip">
                  {role}
                </li>
              ))}
            </ul>
          </article>

          <article className="card">
            <h2>Permissions ({session.permissions.length})</h2>
            <ul className="permission-list">
              {session.permissions.slice(0, 8).map((permission) => (
                <li key={permission}>
                  <code>{permission}</code>
                </li>
              ))}
              {session.permissions.length > 8 && (
                <li className="text-muted">and {session.permissions.length - 8} more…</li>
              )}
            </ul>
          </article>

          <article className="card">
            <h2>Next milestone</h2>
            <p className="text-muted">
              The walking skeleton is live. Vehicle inventory, lifecycle and sales arrive in the
              next milestones.
            </p>
          </article>
        </section>
      )}
    </main>
  );
}
