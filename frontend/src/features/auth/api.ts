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
 */
export async function login(identifier: string, password: string): Promise<LoginResponse> {
  return api.post<LoginResponse>("/auth/login", { identifier, password });
}

export async function logout(): Promise<void> {
  await api.post<void>("/auth/logout");
}

export async function fetchMe(): Promise<MeResponse> {
  return api.get<MeResponse>("/auth/me");
}
