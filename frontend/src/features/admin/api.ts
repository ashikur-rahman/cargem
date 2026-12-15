import { api } from "@/lib/api-client";
import type {
  PageResponse,
  PermissionSummary,
  RoleDetail,
  RoleSummary,
  TemporaryCredential,
  UserDetail,
  UserStatus,
  UserSummary,
} from "./types";

export const usersApi = {
  list: (params: {
    q?: string | undefined;
    status?: string | undefined;
    roleCode?: string | undefined;
    page?: number;
    size?: number;
  }) => {
    const query = new URLSearchParams();
    if (params.q) query.set("q", params.q);
    if (params.status) query.set("status", params.status);
    if (params.roleCode) query.set("roleCode", params.roleCode);
    query.set("page", String(params.page ?? 0));
    query.set("size", String(params.size ?? 25));
    return api.get<PageResponse<UserSummary>>(`/users?${query.toString()}`);
  },

  detail: (id: number) => api.get<UserDetail>(`/users/${id}`),

  create: (body: {
    username: string;
    email?: string;
    firstName: string;
    lastName: string;
    jobTitle?: string;
    phone?: string;
    roleIds: number[];
  }) => api.post<UserDetail>("/users", body),

  update: (
    id: number,
    body: {
      username?: string;
      firstName?: string;
      lastName?: string;
      email?: string;
      jobTitle?: string;
      phone?: string;
      version: number;
    },
  ) => api.patch<UserDetail>(`/users/${id}`, body),

  changeStatus: (id: number, status: UserStatus, reason: string, version: number) =>
    api.post<UserDetail>(`/users/${id}/status`, { status, reason, version }),

  replaceRoles: (id: number, roleIds: number[]) =>
    api.put<UserDetail>(`/users/${id}/roles`, { roleIds }),

  sendInvitation: (id: number) => api.post<void>(`/auth/users/${id}/invitation`),

  sendPasswordReset: (id: number) => api.post<void>(`/auth/users/${id}/password-reset`),

  /**
   * Administrator-assisted recovery. The temporary password is in the response exactly once and is
   * never retrievable again — it must be handed over out of band and must not be shown on screen
   * longer than necessary.
   */
  issueTemporaryPassword: (id: number, reason: string) =>
    api.post<TemporaryCredential>(`/auth/users/${id}/temporary-password`, { reason }),

  /** Removes the second factor. The user re-enrols at the next sign-in. */
  resetTotp: (id: number, reason: string) =>
    api.post<void>(`/auth/users/${id}/totp-reset`, { reason }),
};

export const rolesApi = {
  list: () => api.get<RoleSummary[]>("/roles"),
  detail: (id: number) => api.get<RoleDetail>(`/roles/${id}`),
  permissions: () => api.get<PermissionSummary[]>("/permissions"),
  replacePermissions: (id: number, permissionCodes: string[]) =>
    api.put<RoleDetail>(`/roles/${id}/permissions`, { permissionCodes }),
  /** Refused unless the caller holds platform.roles.manage; never SYSTEM_ADMIN (MD-12). */
  remove: (id: number) => api.del<void>(`/roles/${id}`),
  create: (body: {
    code: string;
    name: string;
    description?: string;
    permissionCodes: string[];
  }) => api.post<RoleDetail>("/roles", body),
};
