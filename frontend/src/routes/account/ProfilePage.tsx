import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { useNavigate } from "react-router-dom";
import { changeOwnEmail, changeOwnPassword, logout } from "@/features/auth/api";
import { sessionKey } from "@/features/auth/hooks";
import { ApiError } from "@/lib/api-client";
import { useSession } from "@/lib/permissions";
import MyLeave from "@/features/crm/components/leave/MyLeave";

/**
 * My profile (`/account`), for every signed-in user whatever their role: who they are, their email
 * (the address lead emails are sent from, ADR-085, set with EP-AUTH-015) and a password change
 * (EP-AUTH-007). Both need the current password.
 */
export default function ProfilePage() {
  const session = useSession();
  const user = session.user;
  return (
    <main className="page">
      <header className="page-header">
        <div>
          <h1>My profile</h1>
          <p className="page-subtitle">Your account details</p>
        </div>
      </header>

      <section className="card" aria-labelledby="me-title">
        <h2 id="me-title">Account</h2>
        <dl className="detail-list">
          <div>
            <dt>Name</dt>
            <dd>
              {user.firstName} {user.lastName}
            </dd>
          </div>
          <div>
            <dt>Username</dt>
            <dd>{user.username}</dd>
          </div>
          <div>
            <dt>Roles</dt>
            <dd>{session.roles.join(", ") || <span className="text-subtle">None</span>}</dd>
          </div>
          <div>
            <dt>Email</dt>
            <dd>{user.email ?? <span className="text-subtle">Not set</span>}</dd>
          </div>
        </dl>
        <p className="text-subtle">Your name and roles are changed by an administrator.</p>
      </section>

      <MyLeave />
      <EmailForm current={user.email} />
      <PasswordForm />
    </main>
  );
}

function EmailForm({ current }: { current: string | null }) {
  const queryClient = useQueryClient();
  const [email, setEmail] = useState(current ?? "");
  const [password, setPassword] = useState("");
  const [saved, setSaved] = useState(false);
  const change = useMutation({
    mutationFn: () => changeOwnEmail(email.trim(), password),
    onSuccess: (me) => {
      queryClient.setQueryData(sessionKey, me);
      setPassword("");
      setSaved(true);
    },
  });
  const apiError = change.error instanceof ApiError ? change.error : null;

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setSaved(false);
    change.mutate();
  }

  return (
    <section className="card" aria-labelledby="email-title">
      <h2 id="email-title">Email address</h2>
      <p className="text-subtle">
        Emails you send to customers go from this address, and replies come back to it. Leave it
        empty to remove it.
      </p>
      <form onSubmit={onSubmit} className="form-narrow" noValidate>
        <div className="field">
          <label htmlFor="profile-email">Email</label>
          <input
            id="profile-email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="profile-email-password">Current password</label>
          <input
            id="profile-email-password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </div>
        {apiError && (
          <p className="form-error" role="alert">
            {apiError.code === "INVALID_CURRENT_PASSWORD"
              ? "That is not your current password."
              : apiError.message}
          </p>
        )}
        {saved && (
          <p className="notice" role="status">
            Email saved.
          </p>
        )}
        <button
          type="submit"
          className="button-primary"
          disabled={!password || change.isPending || email.trim() === (current ?? "")}
        >
          {change.isPending ? "Saving…" : "Save email"}
        </button>
      </form>
    </section>
  );
}

function PasswordForm() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const [current, setCurrent] = useState("");
  const [next, setNext] = useState("");
  const [confirm, setConfirm] = useState("");
  const [localError, setLocalError] = useState<string | null>(null);
  const change = useMutation({
    mutationFn: () => changeOwnPassword(current, next),
    onSuccess: async () => {
      // A password change signs out every session, this one included: sign in again.
      try {
        await logout();
      } catch {
        /* already ended by the server */
      }
      queryClient.setQueryData(sessionKey, null);
      queryClient.clear();
      navigate("/login?notice=password-changed", { replace: true });
    },
  });
  const apiError = change.error instanceof ApiError ? change.error : null;

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setLocalError(null);
    if (next.length < 12) {
      setLocalError("The new password must be at least 12 characters.");
      return;
    }
    if (next !== confirm) {
      setLocalError("The two new passwords do not match.");
      return;
    }
    change.mutate();
  }

  return (
    <section className="card" aria-labelledby="password-title">
      <h2 id="password-title">Change password</h2>
      <p className="text-subtle">After the change you sign in again with the new password.</p>
      <form onSubmit={onSubmit} className="form-narrow" noValidate>
        <div className="field">
          <label htmlFor="pw-current">Current password</label>
          <input
            id="pw-current"
            type="password"
            autoComplete="current-password"
            value={current}
            onChange={(e) => setCurrent(e.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="pw-new">New password</label>
          <input
            id="pw-new"
            type="password"
            autoComplete="new-password"
            value={next}
            onChange={(e) => setNext(e.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="pw-confirm">Repeat the new password</label>
          <input
            id="pw-confirm"
            type="password"
            autoComplete="new-password"
            value={confirm}
            onChange={(e) => setConfirm(e.target.value)}
          />
        </div>
        {(localError || apiError) && (
          <p className="form-error" role="alert">
            {localError ??
              (apiError?.code === "INVALID_CURRENT_PASSWORD"
                ? "That is not your current password."
                : apiError?.message)}
          </p>
        )}
        <button
          type="submit"
          className="button-primary"
          disabled={!current || !next || change.isPending}
        >
          {change.isPending ? "Changing…" : "Change password"}
        </button>
      </form>
    </section>
  );
}
