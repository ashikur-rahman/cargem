package com.cargem.identity.api;

/**
 * Platform permission codes (V20 {@code platform_permissions}, MD-08). They are never held through
 * a dealership role: only through an active row in {@code platform_permission_assignments}. They
 * are kept apart from {@link Permissions}, whose constants are exactly the dealership catalogue.
 */
public final class PlatformPermissions {

  /** Assign and revoke platform permissions (never to oneself). */
  public static final String ADMIN_MANAGE = "platform.admin.manage";

  /**
   * Edit the permissions of, or delete, a shared role definition; never {@code SYSTEM_ADMIN} (MD-12
   * amendment, 2026-12-15). Not implied by {@link #ADMIN_MANAGE}.
   */
  public static final String ROLES_MANAGE = "platform.roles.manage";

  private PlatformPermissions() {}
}
