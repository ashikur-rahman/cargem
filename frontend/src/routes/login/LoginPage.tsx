import { useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { useLoginMutation } from "@/features/auth/hooks";
import { ApiError } from "@/lib/api-client";

/**
 * Sign-in page (ROUTE-01).
 *
 * Error copy is deliberately vague for bad credentials: the server refuses to say whether the account
 * exists, and the UI must not undo that by guessing. It says "username or password" because an
 * identifier may be either and the message must not imply that an address is required.
 */
export default function LoginPage() {
  const [identifier, setIdentifier] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<ApiError | null>(null);
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const login = useLoginMutation();

  const returnTo = safeReturnTo(params.get("returnTo"));

  function onSubmit(event: React.FormEvent) {
    event.preventDefault();
    setError(null);
    login.mutate(
      { identifier: identifier.trim(), password },
      {
        onSuccess: () => navigate(returnTo, { replace: true }),
        onError: (err) => setError(err instanceof ApiError ? err : null),
      },
    );
  }

  return (
    <main className="auth-layout">
      <div className="auth-card">
        <header className="auth-header">
          <h1>Cargem Inventory</h1>
          <p>Sign in to continue</p>
        </header>

        <form onSubmit={onSubmit} noValidate>
          <div className="field">
            <label htmlFor="identifier">Username or email</label>
            <input
              id="identifier"
              name="identifier"
              type="text"
              autoComplete="username"
              autoCapitalize="none"
              autoCorrect="off"
              spellCheck={false}
              autoFocus
              required
              value={identifier}
              onChange={(e) => setIdentifier(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="password">Password</label>
            <input
              id="password"
              name="password"
              type="password"
              autoComplete="current-password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          {error && (
            <p className="form-error" role="alert">
              {error.code === "ACCOUNT_LOCKED"
                ? "This account is temporarily locked. Try again in 15 minutes."
                : error.code === "RATE_LIMITED"
                  ? "Too many attempts. Please wait a minute."
                  : "Invalid username or password."}
            </p>
          )}

          <button type="submit" className="button-primary" disabled={login.isPending}>
            {login.isPending ? "Signing in…" : "Sign in"}
          </button>
        </form>

        <footer className="auth-footer">
          <a href="/forgot-password">Forgot your password?</a>
        </footer>
      </div>
    </main>
  );
}

/**
 * Only allow a same-origin, relative path. An absolute URL here is the classic open-redirect: an
 * attacker mails a link with ?returnTo=https://evil.example and the app politely forwards the user
 * there after a genuine login.
 */
function safeReturnTo(candidate: string | null): string {
  if (!candidate) return "/dashboard";
  if (!candidate.startsWith("/") || candidate.startsWith("//")) return "/dashboard";
  return candidate;
}
