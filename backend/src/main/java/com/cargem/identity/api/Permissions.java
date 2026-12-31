package com.cargem.identity.api;

/**
 * The permission codes of the catalog, as compile-time constants.
 *
 * <p>Endpoints use {@code @PreAuthorize("hasAuthority('" + Permissions.INVENTORY_VIEW + "')")}. A
 * typo becomes a compile error rather than a silently unsatisfiable check. The literal strings must
 * match the migration seeds — V5 (31 codes) plus V14 (the documents, pipeline and integration
 * codes) — and {@code PermissionsCatalogTest} asserts that every constant exists in the catalog.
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
  public static final String CUSTOMERS_EDIT_DETAILS = "customers.edit_details";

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

  // documents (ADR-065)
  public static final String DOCUMENTS_READ_TEMPLATES = "documents.read_templates";
  public static final String DOCUMENTS_MANAGE_TEMPLATES = "documents.manage_templates";
  public static final String DOCUMENTS_GENERATE = "documents.generate";
  public static final String DOCUMENTS_ACKNOWLEDGE = "documents.acknowledge";
  // ADR-124, 2026-12-17: uploaded customer documents (driving licence, proof of address)
  public static final String DOCUMENTS_VIEW_CUSTOMER_FILES = "documents.view_customer_files";
  public static final String DOCUMENTS_VERIFY = "documents.verify";

  // crm and sales pipeline (ADR-064/066)
  public static final String CRM_MOVE_LEAD = "crm.move_lead";
  public static final String CRM_MANAGE_ACTIVITY = "crm.manage_activity";
  public static final String CRM_CONFIGURE = "crm.configure";
  public static final String CRM_VIEW_LEAD = "crm.view_lead";
  public static final String CRM_ASSIGN_LEAD = "crm.assign_lead";
  public static final String SALES_MOVE_DEAL = "sales.move_deal";
  public static final String SALES_REORDER_QUEUE = "sales.reorder_queue";

  // integrations
  public static final String INTEGRATIONS_MANAGE = "integrations.manage";
  public static final String INTEGRATIONS_VIEW = "integrations.view";

  // internal chat (ADR-125, 2026-12-18)
  public static final String CHAT_USE = "chat.use";
  public static final String CHAT_CREATE_GROUP = "chat.create_group";
  public static final String CHAT_MONITOR = "chat.monitor";

  // the Customers list (ADR-128, 2026-12-18)
  public static final String CUSTOMERS_DIRECTORY = "customers.directory";

  // Schedule and the shared diary (ADR-137, 2026-12-21)
  public static final String DIARY_USE = "diary.use";
  public static final String DIARY_ARRIVAL_ALERTS = "diary.arrival_alerts";

  // the booking form's "With" choice (ADR-140, 2026-12-24)
  public static final String DIARY_BOOK_FOR_OTHERS = "diary.book_for_others";

  // WhatsApp chats on customers and leads (ADR-161, 2026-12-31)
  public static final String WHATSAPP_USE = "whatsapp.use";

  private Permissions() {}
}
