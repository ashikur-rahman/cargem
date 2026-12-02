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

export async function login(email: string, password: string): Promise<LoginResponse> {
  return api.post<LoginResponse>("/auth/login", { email, password });
}

export async function logout(): Promise<void> {
  await api.post<void>("/auth/logout");
}

export async function fetchMe(): Promise<MeResponse> {
  return api.get<MeResponse>("/auth/me");
}
