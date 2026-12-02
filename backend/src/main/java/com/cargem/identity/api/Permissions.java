package com.cargem.identity.api;

/**
 * The permission codes of the catalog, as compile-time constants.
 *
 * <p>Endpoints use {@code @PreAuthorize("hasAuthority('" + Permissions.INVENTORY_VIEW + "')")}. A
 * typo becomes a compile error rather than a silently unsatisfiable check. The literal strings must
 * match the migration seed in {@code V5__seed_roles_permissions.sql}; a test asserts that every
 * constant exists in the database.
 */
public final class Permissions {

  // inventory
  public static final String INVENTORY_VIEW = "inventory.view";
  public static final String INVENTORY_CREATE = "inventory.create";
  public static final String INVENTORY_UPDATE = "inventory.update";
  public static final String INVENTORY_APPROVE = "inventory.approve";
  public static final String INVENTORY_PUBLISH = "inventory.publish";
  public static final String INVENTORY_ARCHIVE = "inventory.archive";
  public static final String INVENTORY_VIEW_COST = "inventory.view_cost";
  public static final String INVENTORY_VIEW_PROFIT = "inventory.view_profit";
  public static final String INVENTORY_UPDATE_PRICING = "inventory.update_pricing";
  public static final String INVENTORY_MANAGE_DOCUMENTS = "inventory.manage_documents";
  public static final String INVENTORY_MANAGE_INSPECTION = "inventory.manage_inspection";
  public static final String INVENTORY_MANAGE_PREPARATION = "inventory.manage_preparation";
  public static final String INVENTORY_RESERVE = "inventory.reserve";
  public static final String INVENTORY_SELL = "inventory.sell";

  // procurement
  public static final String PURCHASES_VIEW = "purchases.view";
  public static final String PURCHASES_MANAGE = "purchases.manage";
  public static final String PURCHASES_APPROVE = "purchases.approve";
  public static final String SUPPLIERS_VIEW = "suppliers.view";
  public static final String SUPPLIERS_MANAGE = "suppliers.manage";

  // sales
  public static final String CUSTOMERS_VIEW = "customers.view";
  public static final String CUSTOMERS_MANAGE = "customers.manage";

  // reporting
  public static final String REPORTS_VIEW = "reports.view";
  public static final String REPORTS_EXPORT = "reports.export";

  // identity
  public static final String USERS_VIEW = "users.view";
  public static final String USERS_MANAGE = "users.manage";
  public static final String ROLES_VIEW = "roles.view";
  public static final String ROLES_MANAGE = "roles.manage";

  // other
  public static final String AUDIT_VIEW = "audit.view";
  public static final String DASHBOARD_VIEW = "dashboard.view";
  public static final String SETTINGS_VIEW = "settings.view";
  public static final String SETTINGS_MANAGE = "settings.manage";

  private Permissions() {}
}
