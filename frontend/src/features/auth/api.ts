import { api } from "@/lib/api-client";
import type { LoginResponse, MeResponse } from "./types";

/**
 * Fetches the CSRF token before any state-changing request.
 *
 * Spring Security 6 defers token generation, so the readable cookie does not exist until something
 * asks for it. Calling this on application start means the login form's first POST already has a
 * token, instead of failing with a 403 that looks like an authorisation bug.
 */
export async function bootstrapCsrf(): Promise<void> {
  await api.get("/auth/csrf");
}

/**
 * Signs in with a username or, for accounts that have one, an email address. The two namespaces are
 * disjoint — a username can never contain `@` — so the server resolves without ambiguity.
 *
 * `totpCode` is the 6-digit authenticator code. It is optional on the wire because an account may not
 * have enrolled yet; the server refuses a missing code once one is enrolled, with the same uniform
 * error as a wrong password so the response cannot confirm a credential.
 */
export async function login(
  identifier: string,
  password: string,
  totpCode?: string,
): Promise<LoginResponse> {
  return api.post<LoginResponse>("/auth/login", { identifier, password, totpCode });
}

export async function logout(): Promise<void> {
  await api.post<void>("/auth/logout");
}

/** EP-AUTH-015: set, change or remove one's own email; answers with the refreshed session. */
export async function changeOwnEmail(email: string, currentPassword: string): Promise<MeResponse> {
  return api.post<MeResponse>("/auth/me/email", { email, currentPassword });
}

export async function changeOwnPassword(currentPassword: string, newPassword: string): Promise<void> {
  await api.post<void>("/auth/change-password", { currentPassword, newPassword });
}

export async function fetchMe(): Promise<MeResponse> {
  return api.get<MeResponse>("/auth/me");
}
