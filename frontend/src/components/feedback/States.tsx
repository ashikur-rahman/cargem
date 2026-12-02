import type { ReactNode } from "react";

/** Standard empty state: what is missing, and what to do about it. */
export function EmptyState({
  title,
  description,
  action,
}: {
  title: string;
  description: string;
  action?: ReactNode | undefined;
}) {
  return (
    <div className="state-empty">
      <h2>{title}</h2>
      <p className="text-muted">{description}</p>
      {action}
    </div>
  );
}

/** Standard error state, showing the request id so support can correlate it with the logs. */
export function ErrorState({
  title = "Something went wrong",
  message,
  requestId,
  onRetry,
}: {
  title?: string;
  message: string;
  requestId?: string | undefined;
  onRetry?: (() => void) | undefined;
}) {
  return (
    <div className="state-error" role="alert">
      <h2>{title}</h2>
      <p>{message}</p>
      {requestId && <p className="text-subtle">Reference: {requestId}</p>}
      {onRetry && (
        <button type="button" className="button-secondary" onClick={onRetry}>
          Try again
        </button>
      )}
    </div>
  );
}

/** Skeleton rows for a table while data loads. */
export function TableSkeleton({ rows = 5, columns = 4 }: { rows?: number; columns?: number }) {
  return (
    <div className="skeleton-table" aria-hidden="true">
      {Array.from({ length: rows }).map((_, r) => (
        <div key={r} className="skeleton-row">
          {Array.from({ length: columns }).map((_, c) => (
            <span key={c} className="skeleton-cell" />
          ))}
        </div>
      ))}
    </div>
  );
}
