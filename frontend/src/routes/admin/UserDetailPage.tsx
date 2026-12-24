import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { rolesApi, usersApi } from "@/features/admin/api";
import type { UserStatus } from "@/features/admin/types";
import { UserStatusBadge } from "@/components/feedback/UserStatusBadge";
import { ErrorState } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";
import { P, useCan, useSession } from "@/lib/permissions";
import { formatDate } from "@/lib/format";

/**
 * User detail (ROUTE-23).
 *
 * Three independent panels — profile, roles, status — because they are three separate commands with
 * three different permission implications. Combining them into one "save" would make it easy to
 * change a role while believing you were only correcting a surname.
 */
export default function UserDetailPage() {
  const { userId } = useParams<{ userId: string }>();
  const id = Number(userId);
  const canManage = useCan(P.usersManage);
  const session = useSession();
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const [actionError, setActionError] = useState<ApiError | null>(null);

  const isSelf = session.user.id === id;

  const userQuery = useQuery({
    queryKey: ["user", id],
    queryFn: () => usersApi.detail(id),
    enabled: Number.isFinite(id),
  });

  const rolesQuery = useQuery({
    queryKey: ["roles"],
    queryFn: () => rolesApi.list(),
    enabled: canManage,
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ["user", id] });
    void queryClient.invalidateQueries({ queryKey: ["users"] });
  };

  const onError = (err: unknown) => {
    setActionError(err instanceof ApiError ? err : null);
  };

  const replaceRoles = useMutation({
    mutationFn: (roleIds: number[]) => usersApi.replaceRoles(id, roleIds),
    onSuccess: invalidate,
    onError,
  });

  const changeStatus = useMutation({
    mutationFn: (vars: { status: UserStatus; reason: string; version: number }) =>
      usersApi.changeStatus(id, vars.status, vars.reason, vars.version),
    onSuccess: invalidate,
    onError,
  });

  const sendInvite = useMutation({
    mutationFn: () => usersApi.sendInvitation(id),
    onError,
  });

  const sendReset = useMutation({
    mutationFn: () => usersApi.sendPasswordReset(id),
    onError,
  });

  /**
   * The temporary password is held in memory only for as long as this page is open. It is never
   * written to storage, never logged, and the server cannot return it again.
   */
  const issueTemporaryPassword = useMutation({
    mutationFn: () =>
      usersApi.issueTemporaryPassword(id, "administrator-assisted recovery from the user detail page"),
    onError,
  });

  const resetTotp = useMutation({
    mutationFn: () =>
      usersApi.resetTotp(id, "administrator-authorised second-factor reset from the user detail page"),
    onSuccess: invalidate,
    onError,
  });

  if (userQuery.isLoading) {
    return (
      <main className="page">
        <p className="text-muted">Loading…</p>
      </main>
    );
  }

  if (userQuery.isError || !userQuery.data) {
    const apiError = userQuery.error instanceof ApiError ? userQuery.error : null;
    return (
      <main className="page">
        <ErrorState
          message={apiError?.message ?? "Could not load this user."}
          requestId={apiError?.problem.requestId}
          onRetry={() => void userQuery.refetch()}
        />
      </main>
    );
  }

  const user = userQuery.data;
  const heldRoleIds = new Set(user.roles.map((r) => r.id));
  // A new member waits for an administrator to activate dealership access (MD-11).
  const activating = user.status === "INVITED" || user.membershipStatus === "PENDING";

  function toggleRole(roleId: number) {
    const next = new Set(heldRoleIds);
    if (next.has(roleId)) {
      next.delete(roleId);
    } else {
      next.add(roleId);
    }
    if (next.size === 0) {
      setActionError(null);
      return; // A user must keep at least one role; the server enforces it too.
    }
    replaceRoles.mutate([...next]);
  }

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <Link to="/admin/users" className="back-link">
            ← Users
          </Link>
          <h1>
            {user.firstName} {user.lastName}
          </h1>
          <p className="page-subtitle">
            <code>{user.username}</code>
            {user.email ? ` · ${user.email}` : ""}
          </p>
        </div>
        <UserStatusBadge status={user.status} />
      </header>

      {actionError && (
        <div className="form-error" role="alert">
          {describeError(actionError)}
        </div>
      )}

      <section className="card">
        <h2>Profile</h2>
        <dl className="detail-list">
          <div>
            <dt>Username</dt>
            <dd>
              <code>{user.username}</code>
            </dd>
          </div>
          <div>
            <dt>Email</dt>
            <dd>{user.email ?? <span className="text-subtle">No address on file</span>}</dd>
          </div>
          <div>
            <dt>Second factor</dt>
            <dd>
              {user.totpEnrolled ? "Enrolled" : <span className="text-subtle">Not enrolled</span>}
            </dd>
          </div>
          <div>
            <dt>Last login</dt>
            <dd>{user.lastLoginAt ? formatDate(user.lastLoginAt) : "Never"}</dd>
          </div>
          <div>
            <dt>Created</dt>
            <dd>{formatDate(user.createdAt)}</dd>
          </div>
          <div>
            <dt>Password change required</dt>
            <dd>{user.mustChangePassword ? "Yes" : "No"}</dd>
          </div>
          <div>
            <dt>Dealership access</dt>
            <dd>
              {user.membershipStatus === "PENDING"
                ? "Waiting for activation"
                : user.membershipStatus === "ACTIVE"
                  ? "Active"
                  : user.membershipStatus === "SUSPENDED"
                    ? "Suspended"
                    : "None"}
            </dd>
          </div>
        </dl>
        {canManage && (
          <div className="button-row">
            {user.status === "INVITED" && (
              <button
                type="button"
                className="button-secondary"
                onClick={() => sendInvite.mutate()}
                disabled={sendInvite.isPending}
              >
                Resend invitation
              </button>
            )}
            <button
              type="button"
              className="button-secondary"
              onClick={() => sendReset.mutate()}
              disabled={sendReset.isPending}
            >
              Send password reset
            </button>
            <button
              type="button"
              className="button-secondary"
              onClick={() => issueTemporaryPassword.mutate()}
              disabled={issueTemporaryPassword.isPending}
            >
              Issue temporary password
            </button>
            <button
              type="button"
              className="button-secondary"
              onClick={() => resetTotp.mutate()}
              disabled={resetTotp.isPending || !user.totpEnrolled}
            >
              Reset authenticator
            </button>
          </div>
        )}
        {sendInvite.isSuccess && <p className="text-muted">Invitation sent.</p>}
        {sendReset.isSuccess && <p className="text-muted">Reset link sent.</p>}

        {issueTemporaryPassword.isSuccess && (
          <div className="notice notice-warning" role="status">
            <p>
              Temporary password for <strong>{user.username}</strong>. It works once, must be changed
              at the next sign-in, and expires{" "}
              {formatDate(issueTemporaryPassword.data.expiresAt)}. It cannot be shown again.
            </p>
            <p>
              <code className="secret-once">{issueTemporaryPassword.data.temporaryPassword}</code>
            </p>
          </div>
        )}
        {resetTotp.isSuccess && (
          <p className="text-muted">
            Authenticator reset. The user must enrol a new device at the next sign-in.
          </p>
        )}
      </section>

      <section className="card">
        <h2>Roles</h2>
        {isSelf && (
          <p className="text-muted">
            You cannot change your own roles. Ask another administrator.
          </p>
        )}
        {!canManage && <p className="text-muted">You do not have permission to change roles.</p>}
        <ul className="role-list">
          {(rolesQuery.data ?? []).map((role) => {
            const held = heldRoleIds.has(role.id);
            return (
              <li key={role.id} className="role-item">
                <label>
                  <input
                    type="checkbox"
                    checked={held}
                    disabled={!canManage || isSelf || replaceRoles.isPending}
                    onChange={() => toggleRole(role.id)}
                  />
                  <span>
                    <strong>{role.name}</strong>{" "}
                    <code className="text-subtle">{role.code}</code>
                    <span className="text-muted"> — {role.permissionCount} permissions</span>
                  </span>
                </label>
              </li>
            );
          })}
        </ul>
        {!rolesQuery.data && canManage && <p className="text-muted">Loading roles…</p>}
      </section>

      <section className="card">
        <h2>Account status</h2>
        {isSelf ? (
          <p className="text-muted">You cannot change your own account status.</p>
        ) : (
          <>
            <p className="text-muted">
              Suspending or disabling an account ends its sessions immediately.
            </p>
            <div className="button-row">
              {(user.status !== "ACTIVE" || user.membershipStatus === "PENDING") && (
                <button
                  type="button"
                  className="button-secondary"
                  disabled={!canManage || changeStatus.isPending}
                  onClick={() =>
                    changeStatus.mutate({
                      status: "ACTIVE",
                      reason: activating ? "activated dealership access" : "reactivated",
                      version: user.version,
                    })
                  }
                >
                  {activating ? "Activate access" : "Reactivate"}
                </button>
              )}
              {user.status === "ACTIVE" && (
                <>
                  <button
                    type="button"
                    className="button-secondary"
                    disabled={!canManage || changeStatus.isPending}
                    onClick={() => {
                      const reason = window.prompt("Reason for suspending this account:");
                      if (reason) {
                        changeStatus.mutate({
                          status: "SUSPENDED",
                          reason,
                          version: user.version,
                        });
                      }
                    }}
                  >
                    Suspend
                  </button>
                  <button
                    type="button"
                    className="button-danger"
                    disabled={!canManage || changeStatus.isPending}
                    onClick={() => {
                      const reason = window.prompt("Reason for disabling this account:");
                      if (reason) {
                        changeStatus.mutate({
                          status: "DISABLED",
                          reason,
                          version: user.version,
                        });
                      }
                    }}
                  >
                    Disable
                  </button>
                </>
              )}
            </div>
          </>
        )}
      </section>

      <button type="button" className="button-ghost" onClick={() => navigate("/admin/users")}>
        Back to users
      </button>
    </main>
  );
}

/** Human-readable explanation for each refusal the server can return. */
function describeError(error: ApiError): string {
  switch (error.code) {
    case "PRIVILEGE_ESCALATION":
      return "You cannot manage an account, or grant a role, with permissions you do not hold yourself.";
    case "SELF_ROLE_CHANGE_FORBIDDEN":
      return "You cannot change your own roles or status.";
    case "LAST_ADMIN_PROTECTED":
      return "This would remove the last active administrator. Grant another administrator first.";
    case "USER_REQUIRES_ROLE":
      return "A user must hold at least one role.";
    case "VERSION_CONFLICT":
      return "This user was changed by someone else. Reload and try again.";
    default:
      return error.message;
  }
}
