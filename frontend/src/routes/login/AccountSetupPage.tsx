import QrCode from "@/components/ui/QrCode";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { type FormEvent, useState } from "react";
import { useNavigate } from "react-router-dom";
import { api, ApiError } from "@/lib/api-client";
import { sessionKey } from "@/features/auth/hooks";
import { logout } from "@/features/auth/api";
import type { SessionRestriction } from "@/features/auth/types";

/**
 * Account set-up for a restricted session (SECURITY_DESIGN §3, `RestrictionPolicy`).
 *
 * A restricted session can do exactly one thing: replace a temporary password, or enrol an
 * authenticator. The API refuses everything else, so the application shell is not shown at all.
 * Both steps end the session on the server (the security version changes), so each one finishes by
 * sending the person back to sign in.
 */
export default function AccountSetupPage({ restriction }: { restriction: SessionRestriction }) {
  return (
    <main className="auth-layout">
      <div className="auth-card">
        {restriction === "cargem:restricted:password" ? <ChangePassword /> : <EnrolAuthenticator />}
      </div>
    </main>
  );
}

function useFinish() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  return async (notice: string) => {
    try {
      await logout();
    } catch {
      /* the server may already have ended the session; either way the user signs in again */
    }
    queryClient.setQueryData(sessionKey, null);
    queryClient.clear();
    navigate(`/login?notice=${encodeURIComponent(notice)}`, { replace: true });
  };
}

function ChangePassword() {
  const finish = useFinish();
  const [current, setCurrent] = useState("");
  const [next, setNext] = useState("");
  const [confirm, setConfirm] = useState("");
  const [localError, setLocalError] = useState<string | null>(null);

  const change = useMutation({
    mutationFn: () =>
      api.post<void>("/auth/change-password", { currentPassword: current, newPassword: next }),
    onSuccess: () => finish("password-changed"),
  });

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

  const apiError = change.error instanceof ApiError ? change.error : null;

  return (
    <>
      <header className="auth-header">
        <h1>Choose your password</h1>
        <p>Your temporary password works once. Replace it to continue.</p>
      </header>
      <form onSubmit={onSubmit} noValidate>
        <div className="field">
          <label htmlFor="current">Temporary password</label>
          <input
            id="current"
            type="password"
            autoComplete="current-password"
            value={current}
            onChange={(e) => setCurrent(e.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="new">New password</label>
          <input
            id="new"
            type="password"
            autoComplete="new-password"
            value={next}
            onChange={(e) => setNext(e.target.value)}
            aria-describedby="new-hint"
          />
          <p id="new-hint" className="field-hint">
            At least 12 characters.
          </p>
        </div>
        <div className="field">
          <label htmlFor="confirm">Repeat new password</label>
          <input
            id="confirm"
            type="password"
            autoComplete="new-password"
            value={confirm}
            onChange={(e) => setConfirm(e.target.value)}
          />
        </div>
        {(localError || apiError) && (
          <p className="form-error" role="alert">
            {localError ?? apiError?.fieldErrors[0]?.message ?? apiError?.message}
          </p>
        )}
        <button type="submit" className="button-primary" disabled={change.isPending}>
          {change.isPending ? "Saving…" : "Save password"}
        </button>
      </form>
    </>
  );
}

interface Enrolment {
  secret: string;
  otpauthUri: string;
}

function EnrolAuthenticator() {
  const finish = useFinish();
  const [code, setCode] = useState("");

  const begin = useMutation({
    mutationFn: () => api.post<Enrolment>("/auth/totp/enrol"),
  });
  const confirmCode = useMutation({
    mutationFn: () => api.post<void>("/auth/totp/confirm", { code }),
    onSuccess: () => finish("authenticator-enrolled"),
  });

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (code.length === 6) confirmCode.mutate();
  }

  const error =
    (begin.error instanceof ApiError ? begin.error : null) ??
    (confirmCode.error instanceof ApiError ? confirmCode.error : null);

  return (
    <>
      <header className="auth-header">
        <h1>Set up your authenticator</h1>
        <p>Every sign-in needs a 6-digit code from an authenticator app on your phone.</p>
      </header>

      {!begin.data ? (
        <button
          type="button"
          className="button-primary"
          disabled={begin.isPending}
          onClick={() => begin.mutate()}
        >
          {begin.isPending ? "Preparing…" : "Start set-up"}
        </button>
      ) : (
        <form onSubmit={onSubmit} noValidate>
          <ol className="setup-steps">
            <li>
              In Microsoft Authenticator or Google Authenticator, add an account and{" "}
              <strong>scan this QR code</strong>:
              <QrCode value={begin.data.otpauthUri} label="QR code for your authenticator app" />
            </li>
            <li>
              Cannot scan? Choose <strong>enter a setup key</strong> instead. Account name:{" "}
              <strong>Cargem</strong>. Key:
              <code className="secret-once">{groupSecret(begin.data.secret)}</code>
              Type: time-based.
            </li>
            <li>Enter the 6-digit code the app shows.</li>
          </ol>
          <div className="field">
            <label htmlFor="code">Authenticator code</label>
            <input
              id="code"
              inputMode="numeric"
              autoComplete="one-time-code"
              maxLength={6}
              value={code}
              onChange={(e) => setCode(e.target.value.replace(/\D/g, ""))}
            />
          </div>
          <button
            type="submit"
            className="button-primary"
            disabled={code.length !== 6 || confirmCode.isPending}
          >
            {confirmCode.isPending ? "Checking…" : "Confirm"}
          </button>
        </form>
      )}

      {error && (
        <p className="form-error" role="alert">
          {error.code === "INVALID_TOTP" || error.status === 400
            ? "That code was not accepted. Check the key and your phone's clock, then try the next code."
            : error.message}
        </p>
      )}
    </>
  );
}

/** Groups the base32 key in fours so it can be typed without losing one's place. */
function groupSecret(secret: string) {
  return secret.replace(/(.{4})/g, "$1 ").trim();
}
