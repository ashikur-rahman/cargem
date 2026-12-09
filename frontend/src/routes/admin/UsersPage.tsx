import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router-dom";
import { usersApi } from "@/features/admin/api";
import type { UserStatus } from "@/features/admin/types";
import { UserStatusBadge } from "@/components/feedback/UserStatusBadge";
import { EmptyState, ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { useCan, P } from "@/lib/permissions";

/**
 * User list (ROUTE-22).
 *
 * Filters live in component state and are applied server-side; the result count is the server's,
 * not a client-side estimate, so "Showing 1-25 of 84" is truthful.
 */
export default function UsersPage() {
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState<"" | UserStatus>("");
  const [page, setPage] = useState(0);
  const canManage = useCan(P.usersManage);

  const { data, isLoading, isError, error, refetch } = useQuery({
    queryKey: ["users", { query, status, page }],
    queryFn: () =>
      usersApi.list({ q: query, status: status || undefined, page, size: 25 }),
  });

  const apiError = error instanceof ApiError ? error : null;

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Users</h1>
          <p className="page-subtitle">
            Staff accounts, their roles and access state
          </p>
        </div>
        {canManage && (
          <Link to="/admin/users/new" className="button-primary">
            Invite user
          </Link>
        )}
      </header>

      <div className="toolbar">
        <div className="field toolbar-field">
          <label htmlFor="user-search">Search</label>
          <input
            id="user-search"
            type="search"
            placeholder="Name or email"
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
              setPage(0);
            }}
          />
        </div>

        <div className="field toolbar-field">
          <label htmlFor="user-status">Status</label>
          <select
            id="user-status"
            value={status}
            onChange={(e) => {
              setStatus(e.target.value as "" | UserStatus);
              setPage(0);
            }}
          >
            <option value="">All</option>
            <option value="ACTIVE">Active</option>
            <option value="INVITED">Invited</option>
            <option value="SUSPENDED">Suspended</option>
            <option value="DISABLED">Disabled</option>
          </select>
        </div>
      </div>

      {isLoading && <TableSkeleton rows={6} columns={5} />}

      {isError && (
        <ErrorState
          message={apiError?.message ?? "Could not load users."}
          requestId={apiError?.problem.requestId}
          onRetry={() => void refetch()}
        />
      )}

      {data && data.data.length === 0 && (
        <EmptyState
          title={query || status ? "No users match these filters" : "No users yet"}
          description={
            query || status
              ? "Try a different search, or clear the filters."
              : "Invite the first member of staff to get started."
          }
        />
      )}

      {data && data.data.length > 0 && (
        <>
          <div className="table-wrap">
            <table className="data-table">
              <caption className="visually-hidden">
                Staff accounts, their roles and access state
              </caption>
              <thead>
                <tr>
                  <th scope="col">Name</th>
                  <th scope="col">Username</th>
                  <th scope="col">Email</th>
                  <th scope="col">Roles</th>
                  <th scope="col">Status</th>
                  <th scope="col">Last login</th>
                </tr>
              </thead>
              <tbody>
                {data.data.map((user) => (
                  <tr key={user.id}>
                    <td>
                      <Link to={`/admin/users/${user.id}`} className="row-link">
                        {user.firstName} {user.lastName}
                      </Link>
                    </td>
                    <td>
                      <code>{user.username}</code>
                    </td>
                    <td className="text-muted">
                      {user.email ?? <span className="text-subtle">No address</span>}
                    </td>
                    <td>
                      <span className="chip-list">
                        {user.roles.map((role) => (
                          <span key={role} className="chip chip-sm">
                            {role}
                          </span>
                        ))}
                      </span>
                    </td>
                    <td>
                      <UserStatusBadge status={user.status} />
                    </td>
                    <td className="text-muted">
                      {user.lastLoginAt ? formatDate(user.lastLoginAt) : "Never"}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <nav className="pagination" aria-label="Pagination">
            <span className="text-muted">
              Showing {data.page * data.size + 1}–{data.page * data.size + data.data.length} of{" "}
              {data.total}
            </span>
            <div className="pagination-controls">
              <button
                type="button"
                className="button-secondary"
                disabled={data.page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                Previous
              </button>
              <button
                type="button"
                className="button-secondary"
                disabled={data.page >= data.totalPages - 1}
                onClick={() => setPage((p) => p + 1)}
              >
                Next
              </button>
            </div>
          </nav>
        </>
      )}
    </main>
  );
}

/** en-GB formatting with an absolute date and time; never a raw ISO string in the UI. */
export function formatDate(iso: string): string {
  return new Intl.DateTimeFormat("en-GB", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    timeZone: "Europe/London",
  }).format(new Date(iso));
}
