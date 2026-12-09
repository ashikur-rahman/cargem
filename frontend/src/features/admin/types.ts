/** Administration shapes (API_SPECIFICATION §2.2). */

export type UserStatus = "INVITED" | "ACTIVE" | "SUSPENDED" | "DISABLED";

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
