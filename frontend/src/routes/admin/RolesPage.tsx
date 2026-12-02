import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { rolesApi } from "@/features/admin/api";
import { EmptyState, ErrorState, TableSkeleton } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";

/** Role list (ROUTE-24). */
export default function RolesPage() {
  const { data, isLoading, isError, error, refetch } = useQuery({
    queryKey: ["roles"],
    queryFn: () => rolesApi.list(),
  });

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Roles</h1>
          <p className="page-subtitle">Named bundles of permissions</p>
        </div>
      </header>

      {isLoading && <TableSkeleton rows={5} columns={4} />}

      {isError && (
        <ErrorState
          message={error instanceof ApiError ? error.message : "Could not load roles."}
          requestId={error instanceof ApiError ? error.problem.requestId : undefined}
          onRetry={() => void refetch()}
        />
      )}

      {data && data.length === 0 && (
        <EmptyState title="No roles" description="No roles are defined." />
      )}

      {data && data.length > 0 && (
        <div className="table-wrap">
          <table className="data-table">
            <caption className="visually-hidden">Roles and their permission counts</caption>
            <thead>
              <tr>
                <th scope="col">Role</th>
                <th scope="col">Code</th>
                <th scope="col">Permissions</th>
                <th scope="col">Users</th>
                <th scope="col"></th>
              </tr>
            </thead>
            <tbody>
              {data.map((role) => (
                <tr key={role.id}>
                  <td>
                    <Link to={`/admin/roles/${role.id}`} className="row-link">
                      {role.name}
                    </Link>
                  </td>
                  <td>
                    <code className="text-muted">{role.code}</code>
                  </td>
                  <td>{role.permissionCount}</td>
                  <td>{"\u2014"}</td>
                  <td>
                    {role.system && <span className="badge badge-info">System</span>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </main>
  );
}
