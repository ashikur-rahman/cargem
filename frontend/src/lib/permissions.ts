import { createContext, useContext } from "react";
import type { MeResponse } from "@/features/auth/types";

/**
 * The signed-in user and their permissions.
 *
 * This drives navigation and action visibility only. It is never an authorization boundary: every
 * protected call is checked again on the server, and a component that renders because of a stale
 * permission set will simply receive a 403.
 */
export interface Session {
  user: MeResponse["user"];
  roles: string[];
  permissions: Set<string>;
}

export const SessionContext = createContext<Session | null>(null);

export function useSession(): Session {
  const session = useContext(SessionContext);
  if (!session) {
    throw new Error("useSession must be used inside a SessionProvider");
  }
  return session;
}

/** True when the current user holds the permission. */
export function useCan(permission: string): boolean {
  const { permissions } = useSession();
  return permissions.has(permission);
}

/** Permission constants, mirroring the server catalog. A typo yields a compile error. */
export const P = {
  inventoryView: "inventory.view",
  inventoryCreate: "inventory.create",
  inventoryUpdate: "inventory.update",
  inventoryApprove: "inventory.approve",
  inventoryPublish: "inventory.publish",
  inventoryArchive: "inventory.archive",
  inventoryViewCost: "inventory.view_cost",
  inventoryViewProfit: "inventory.view_profit",
  inventoryUpdatePricing: "inventory.update_pricing",
  inventoryManageDocuments: "inventory.manage_documents",
  inventoryManageInspection: "inventory.manage_inspection",
  inventoryManagePreparation: "inventory.manage_preparation",
  inventoryReserve: "inventory.reserve",
  inventorySell: "inventory.sell",
  purchasesView: "purchases.view",
  purchasesManage: "purchases.manage",
  purchasesApprove: "purchases.approve",
  suppliersView: "suppliers.view",
  suppliersManage: "suppliers.manage",
  customersView: "customers.view",
  customersManage: "customers.manage",
  customersEditDetails: "customers.edit_details",
  crmViewLead: "crm.view_lead",
  crmMoveLead: "crm.move_lead",
  crmAssignLead: "crm.assign_lead",
  crmConfigure: "crm.configure",
  crmManageActivity: "crm.manage_activity",
  reportsView: "reports.view",
  reportsExport: "reports.export",
  usersView: "users.view",
  usersManage: "users.manage",
  rolesView: "roles.view",
  rolesManage: "roles.manage",
  // Platform permission (MD-12): editing or deleting a shared role definition.
  platformRolesManage: "platform.roles.manage",
  auditView: "audit.view",
  dashboardView: "dashboard.view",
  settingsView: "settings.view",
  settingsManage: "settings.manage",
  integrationsView: "integrations.view",
  // Internal chat (ADR-125)
  chatUse: "chat.use",
  chatCreateGroup: "chat.create_group",
  chatMonitor: "chat.monitor",
  // The Customers list (ADR-128)
  customersDirectory: "customers.directory",
  // Schedule and the shared diary (ADR-137)
  diaryUse: "diary.use",
  diaryArrivalAlerts: "diary.arrival_alerts",
  diaryBookForOthers: "diary.book_for_others",
  // WhatsApp chats on leads (ADR-161)
  whatsappUse: "whatsapp.use",
  documentsReadTemplates: "documents.read_templates",
  documentsManageTemplates: "documents.manage_templates",
  documentsGenerate: "documents.generate",
  documentsViewCustomerFiles: "documents.view_customer_files",
  documentsVerify: "documents.verify",
  integrationsManage: "integrations.manage",
} as const;
