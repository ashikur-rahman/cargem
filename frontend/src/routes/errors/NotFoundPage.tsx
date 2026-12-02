import { Link } from "react-router-dom";

/** 404 page (ROUTE-29). */
export default function NotFoundPage() {
  return (
    <main className="page">
      <div className="state-empty">
        <h1>Page not found</h1>
        <p className="text-muted">The page you were looking for does not exist.</p>
        <Link to="/dashboard" className="button-primary">
          Go to dashboard
        </Link>
      </div>
    </main>
  );
}
