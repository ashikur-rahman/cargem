import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { rolesApi } from "@/features/admin/api";
import { ErrorState } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { P, useCan } from "@/lib/permissions";

/**
 * Role permission editor (ROUTE-25).
 *
 * Permissions are grouped by module because a flat list of 31 checkboxes is hard to reason about
 * and easy to mis-click. SYSTEM_ADMIN renders read-only with an explanation rather than a disabled
 * form, so the restriction is visible instead of mysterious.
 */
export default function RoleDetailPage() {
  const { roleId } = useParams<{ roleId: string }>();
  const id = Number(roleId);
  // Role definitions are shared by every dealership: editing one is a platform act (MD-12).
  const canManage = useCan(P.platformRolesManage);
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const [selected, setSelected] = useState<Set<string> | null>(null);
  const [error, setError] = useState<ApiError | null>(null);

  const roleQuery = useQuery({
    queryKey: ["role", id],
    queryFn: () => rolesApi.detail(id),
    enabled: Number.isFinite(id),
  });

  const catalogQuery = useQuery({
    queryKey: ["permissions"],
    queryFn: () => rolesApi.permissions(),
  });

  const save = useMutation({
    mutationFn: (codes: string[]) => rolesApi.replacePermissions(id, codes),
    onSuccess: (updated) => {
      setSelected(new Set(updated.permissions));
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ["role", id] });
      void queryClient.invalidateQueries({ queryKey: ["roles"] });
    },
    onError: (err) => setError(err instanceof ApiError ? err : null),
  });

  const remove = useMutation({
    mutationFn: () => rolesApi.remove(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["roles"] });
      navigate("/admin/roles", { replace: true });
    },
    onError: (err) => setError(err instanceof ApiError ? err : null),
  });

  if (roleQuery.isLoading || catalogQuery.isLoading) {
    return (
      <main className="page">
        <p className="text-muted">Loading…</p>
      </main>
    );
  }

  if (roleQuery.isError || !roleQuery.data) {
    const apiError = roleQuery.error instanceof ApiError ? roleError(roleQuery.error) : null;
    return (
      <main className="page">
        <ErrorState
          message={apiError?.message ?? "Could not load this role."}
          requestId={apiError?.problem.requestId}
          onRetry={() => void roleQuery.refetch()}
        />
      </main>
    );
  }

  const role = roleQuery.data;
  const current = selected ?? new Set(role.permissions);
  const readOnly = !canManage || role.system;

  const byModule = new Map<string, typeof catalogQuery.data>();
  for (const permission of catalogQuery.data ?? []) {
    const list = byModule.get(permission.module) ?? [];
    list.push(permission);
    byModule.set(permission.module, list);
  }

  function toggle(code: string) {
    const next = new Set(current);
    if (next.has(code)) {
      next.delete(code);
    } else {
      next.add(code);
    }
    setSelected(next);
  }

  const dirty = selected !== null && setsDiffer(selected, new Set(role.permissions));

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <Link to="/admin/roles" className="back-link">
            ← Roles
          </Link>
          <h1>{role.name}</h1>
          <p className="page-subtitle">
            <code>{role.code}</code> · {role.userCount} user{role.userCount === 1 ? "" : "s"}
          </p>
        </div>
        {role.system && <span className="badge badge-info">System role</span>}
        {!readOnly && (
          <button
            type="button"
            className="button-danger"
            disabled={remove.isPending}
            onClick={() => {
              if (
                window.confirm(
                  `Delete the role "${role.name}" for every dealership? This cannot be undone.`,
                )
              ) {
                remove.mutate();
              }
            }}
          >
            {remove.isPending ? "Deleting…" : "Delete role"}
          </button>
        )}
      </header>

      {!canManage && !role.system && (
        <p className="notice">
          Role definitions are shared by every dealership. Only a platform administrator with
          role-editing permission can change or delete them.
        </p>
      )}

      {role.system && (
        <p className="notice">
          This is the system administrator role. Its permissions are fixed so that the platform can
          always be administered; they cannot be edited here.
        </p>
      )}

      {error && (
        <div className="form-error" role="alert">
          {error.code === "PRIVILEGE_ESCALATION"
            ? "You cannot grant permissions you do not hold yourself."
            : error.code === "ROLE_IN_USE"
              ? "This role is still given to people. Move them to another role first."
              : error.message}
        </div>
      )}

      <div className="permission-groups">
        {[...byModule.entries()]
          .sort(([a], [b]) => a.localeCompare(b))
          .map(([module, permissions]) => (
            <section key={module} className="card">
              <h2>{module}</h2>
              <ul className="permission-list-plain">
                {(permissions ?? []).map((permission) => (
                  <li key={permission.code}>
                    <label>
                      <input
                        type="checkbox"
                        checked={current.has(permission.code)}
                        disabled={readOnly || save.isPending}
                        onChange={() => toggle(permission.code)}
                      />
                      <span>
                        <code>{permission.code}</code>
                        {permission.dangerous && (
                          <span className="badge badge-warning badge-tiny">Sensitive</span>
                        )}
                        <span className="text-muted"> — {permission.description}</span>
                      </span>
                    </label>
                  </li>
                ))}
              </ul>
            </section>
          ))}
      </div>

      {!readOnly && (
        <div className="save-bar">
          <span className="text-muted">{current.size} selected</span>
          <div className="button-row">
            <button
              type="button"
              className="button-secondary"
              disabled={!dirty || save.isPending}
              onClick={() => setSelected(null)}
            >
              Reset
            </button>
            <button
              type="button"
              className="button-primary"
              disabled={!dirty || save.isPending}
              onClick={() => save.mutate([...current])}
            >
              {save.isPending ? "Saving…" : "Save permissions"}
            </button>
          </div>
        </div>
      )}
    </main>
  );
}

function setsDiffer(a: Set<string>, b: Set<string>): boolean {
  if (a.size !== b.size) return true;
  for (const value of a) if (!b.has(value)) return true;
  return false;
}

function roleError(err: unknown): ApiError | null {
  return err instanceof ApiError ? err : null;
}
