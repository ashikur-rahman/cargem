/** Response shapes for authentication (API_SPECIFICATION §2.1). */

export interface UserSummary {
  id: number;
  publicId: string;
  email: string;
  firstName: string;
  lastName: string;
  status: "INVITED" | "ACTIVE" | "SUSPENDED" | "DISABLED";
  mustChangePassword: boolean;
}

export interface MeResponse {
  user: UserSummary;
  roles: string[];
  permissions: string[];
  lastLoginAt: string | null;
  sessionExpiresAt: string | null;
}

export interface LoginResponse {
  user: UserSummary;
  roles: string[];
  permissions: string[];
  expiresAt: string;
}

export interface CsrfResponse {
  token: string;
  headerName: string;
}
