import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { rolesApi, usersApi } from "@/features/admin/api";
import { ErrorState } from "@/components/feedback/States";
import { ApiError } from "@/lib/api-client";

/**
 * Create a staff account (ROUTE-22, `POST /api/v1/users`).
 *
 * The username is the sign-in identity; the email is optional contact data (ADR-073). The account is
 * created INVITED with no usable password. Access is then given from the user's detail page:
 * activate the account and issue a one-time temporary password (administrator-assisted, never
 * emailed).
 */
export default function NewUserPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [username, setUsername] = useState("");
  const [email, setEmail] = useState("");
  const [firstName, setFirstName] = useState("");
  const [lastName, setLastName] = useState("");
  const [jobTitle, setJobTitle] = useState("");
  const [roleIds, setRoleIds] = useState<Set<number>>(new Set());
  const [localError, setLocalError] = useState<string | null>(null);

  const rolesQuery = useQuery({ queryKey: ["roles"], queryFn: () => rolesApi.list() });

  const create = useMutation({
    mutationFn: () =>
      usersApi.create({
        username: username.trim(),
        ...(email.trim() ? { email: email.trim() } : {}),
        firstName: firstName.trim(),
        lastName: lastName.trim(),
        ...(jobTitle.trim() ? { jobTitle: jobTitle.trim() } : {}),
        roleIds: [...roleIds],
      }),
    onSuccess: (user) => {
      void queryClient.invalidateQueries({ queryKey: ["users"] });
      navigate(`/admin/users/${user.id}`);
    },
  });

  function toggleRole(id: number) {
    const next = new Set(roleIds);
    if (next.has(id)) next.delete(id);
    else next.add(id);
    setRoleIds(next);
  }

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setLocalError(null);
    if (!username.trim() || !firstName.trim() || !lastName.trim()) {
      setLocalError("Username, first name and last name are required.");
      return;
    }
    if (roleIds.size === 0) {
      setLocalError("Choose at least one role.");
      return;
    }
    create.mutate();
  }

  const apiError = create.error instanceof ApiError ? create.error : null;

  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>Invite user</h1>
          <p className="page-subtitle">
            Create the account, then activate it and issue a temporary password from its page.
          </p>
        </div>
        <Link to="/admin/users" className="button-ghost">
          Cancel
        </Link>
      </header>

      <form className="card" onSubmit={onSubmit} noValidate>
        <div className="field">
          <label htmlFor="username">Username</label>
          <input
            id="username"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
            required
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            aria-describedby="username-hint"
          />
          <p id="username-hint" className="field-hint">
            Used to sign in. 3–64 letters, digits, dots, underscores or hyphens.
          </p>
        </div>
        <div className="field">
          <label htmlFor="email">Email (optional)</label>
          <input
            id="email"
            type="email"
            autoCapitalize="none"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="firstName">First name</label>
          <input
            id="firstName"
            required
            value={firstName}
            onChange={(e) => setFirstName(e.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="lastName">Last name</label>
          <input
            id="lastName"
            required
            value={lastName}
            onChange={(e) => setLastName(e.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="jobTitle">Job title (optional)</label>
          <input id="jobTitle" value={jobTitle} onChange={(e) => setJobTitle(e.target.value)} />
        </div>

        <fieldset className="field">
          <legend>Roles</legend>
          {rolesQuery.isLoading && <p className="text-muted">Loading roles…</p>}
          {rolesQuery.isError && (
            <ErrorState
              message="Could not load roles."
              onRetry={() => void rolesQuery.refetch()}
            />
          )}
          <ul className="role-list">
            {(rolesQuery.data ?? []).map((role) => (
              <li key={role.id} className="role-item">
                <label>
                  <input
                    type="checkbox"
                    checked={roleIds.has(role.id)}
                    onChange={() => toggleRole(role.id)}
                  />
                  <span>
                    {role.name} <code className="text-subtle">{role.code}</code>
                  </span>
                </label>
              </li>
            ))}
          </ul>
        </fieldset>

        {(localError || apiError) && (
          <div className="form-error" role="alert">
            <p>{localError ?? apiError?.message}</p>
            {apiError?.fieldErrors.map((f) => (
              <p key={f.field}>
                {f.field}: {f.message}
              </p>
            ))}
          </div>
        )}

        <div className="button-row">
          <button type="submit" className="button-primary" disabled={create.isPending}>
            {create.isPending ? "Creating…" : "Create user"}
          </button>
        </div>
      </form>
    </main>
  );
}
