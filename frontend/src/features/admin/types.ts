/** Administration shapes (API_SPECIFICATION §2.2). */

export type UserStatus = "INVITED" | "ACTIVE" | "SUSPENDED" | "DISABLED";

/**
 * An administrator-issued temporary credential. It exists in this response only: it is never stored
 * client-side, never re-fetchable, and expires at `expiresAt`.
 */
export interface TemporaryCredential {
  temporaryPassword: string;
  expiresAt: string;
}

export interface RoleSummary {
  id: number;
  code: string;
  name: string;
  description: string | null;
  system: boolean;
  permissionCount: number;
}

export interface UserSummary {
  id: number;
  publicId: string;
  /** The sign-in identity. Always present. */
  username: string;
  /** Optional contact data. */
  email: string | null;
  firstName: string;
  lastName: string;
  status: UserStatus;
  roles: string[];
  lastLoginAt: string | null;
  createdAt: string;
}

export interface UserDetail {
  id: number;
  publicId: string;
  /** The sign-in identity. Always present. */
  username: string;
  /** Optional contact data. */
  email: string | null;
  firstName: string;
  lastName: string;
  status: UserStatus;
  jobTitle: string | null;
  phone: string | null;
  roles: RoleSummary[];
  lastLoginAt: string | null;
  createdAt: string;
  updatedAt: string;
  mustChangePassword: boolean;
  /** Whether a second factor is enrolled. The secret is never returned. */
  totpEnrolled: boolean;
  /** PENDING until an administrator activates dealership access (MD-11). */
  membershipStatus: "PENDING" | "ACTIVE" | "SUSPENDED" | null;
  version: number;
}

export interface RoleDetail {
  id: number;
  code: string;
  name: string;
  description: string | null;
  system: boolean;
  userCount: number;
  permissions: string[];
}

export interface PermissionSummary {
  code: string;
  module: string;
  description: string;
  dangerous: boolean;
}

export interface PageResponse<T> {
  data: T[];
  page: number;
  size: number;
  total: number;
  totalPages: number;
}
