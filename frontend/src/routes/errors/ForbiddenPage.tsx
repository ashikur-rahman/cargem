import { Link } from "react-router-dom";

/** 403 page (ROUTE-28). Explains the situation in human terms, without leaking the permission code. */
export default function ForbiddenPage() {
  return (
    <main className="page">
      <div className="state-empty">
        <h1>You do not have access to this page</h1>
        <p className="text-muted">
          Your account does not include the permission required here. If you need it, ask an
          administrator.
        </p>
        <Link to="/dashboard" className="button-primary">
          Go to dashboard
        </Link>
      </div>
    </main>
  );
}
