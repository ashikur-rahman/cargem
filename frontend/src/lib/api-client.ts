/**
 * API client.
 *
 * Concerns kept deliberately in one place so no component ever hand-rolls a fetch:
 *  - the CSRF token is read from the readable `XSRF-TOKEN` cookie and echoed as a header, which is
 *    what Spring Security expects and why the cookie is not HttpOnly;
 *  - every response is same-origin and credentials are always included, because the session cookie
 *    is the only credential;
 *  - a problem+json error is turned into a typed `ApiError`, never a raw Response.
 */

export interface ProblemDetail {
  type: string;
  title: string;
  status: number;
  code: string;
  detail?: string;
  instance?: string;
  requestId?: string;
  timestamp?: string;
  fieldErrors?: { field: string; message: string }[];
  unmetRequirements?: { code: string; message: string }[];
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly problem: ProblemDetail;

  constructor(problem: ProblemDetail) {
    super(problem.detail ?? problem.title);
    this.name = "ApiError";
    this.status = problem.status;
    this.code = problem.code;
    this.problem = problem;
  }

  get isUnauthenticated(): boolean {
    return this.status === 401;
  }

  get isForbidden(): boolean {
    return this.status === 403;
  }

  get fieldErrors() {
    return this.problem.fieldErrors ?? [];
  }
}

function readCookie(name: string): string | null {
  const match = document.cookie.match(new RegExp(`(?:^|; )${name}=([^;]*)`));
  return match?.[1] ? decodeURIComponent(match[1]) : null;
}

const BASE = "/api/v1";

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = { Accept: "application/json" };

  const form = body instanceof FormData;
  if (body !== undefined && !form) {
    headers["Content-Type"] = "application/json";
  }

  if (method !== "GET" && method !== "HEAD") {
    const token = readCookie("XSRF-TOKEN");
    if (token) {
      headers["X-XSRF-TOKEN"] = token;
    }
  }

  const init: RequestInit = {
    method,
    headers,
    credentials: "same-origin",
  };
  if (body !== undefined) {
    // A FormData body is a file upload; the browser sets the multipart boundary itself.
    init.body = form ? (body as FormData) : JSON.stringify(body);
  }

  const response = await fetch(BASE + path, init);

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  const payload = text ? JSON.parse(text) : null;

  if (!response.ok) {
    // A non-JSON failure (proxy error, HTML error page) still becomes a typed error.
    const problem: ProblemDetail =
      payload && typeof payload === "object" && "code" in payload
        ? (payload as ProblemDetail)
        : {
            type: "about:blank",
            title: response.statusText || "Request failed",
            status: response.status,
            code: "INTERNAL_ERROR",
            detail: "The server did not return a valid error response.",
          };
    throw new ApiError(problem);
  }

  return payload as T;
}

export const api = {
  get: <T>(path: string) => request<T>("GET", path),
  post: <T>(path: string, body?: unknown) => request<T>("POST", path, body),
  upload: <T>(path: string, form: FormData) => request<T>("POST", path, form),
  patch: <T>(path: string, body?: unknown) => request<T>("PATCH", path, body),
  put: <T>(path: string, body?: unknown) => request<T>("PUT", path, body),
  del: <T>(path: string) => request<T>("DELETE", path),
};
