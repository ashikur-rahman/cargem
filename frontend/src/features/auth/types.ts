/** Response shapes for authentication (API_SPECIFICATION §2.1). */

export interface UserSummary {
  id: number;
  publicId: string;
  /** The sign-in identity. Always present. */
  username: string;
  /** Optional contact data: a staff member may have no personal address. */
  email: string | null;
  firstName: string;
  lastName: string;
  status: "INVITED" | "ACTIVE" | "SUSPENDED" | "DISABLED";
  mustChangePassword: boolean;
}

/**
 * Null for a full session. Otherwise the session exists only to replace a temporary password or to
 * enrol a second factor, and the API refuses everything else with 403 RESTRICTED_SESSION.
 */
export type SessionRestriction =
  | null
  | "cargem:restricted:password"
  | "cargem:restricted:totp";

export interface MeResponse {
  user: UserSummary;
  roles: string[];
  permissions: string[];
  restriction: SessionRestriction;
  lastLoginAt: string | null;
  sessionExpiresAt: string | null;
}

export interface LoginResponse {
  user: UserSummary;
  roles: string[];
  permissions: string[];
  restriction: SessionRestriction;
  expiresAt: string;
}

export interface CsrfResponse {
  token: string;
  headerName: string;
}
