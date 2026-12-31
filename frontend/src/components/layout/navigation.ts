import { useWhatsAppUnread } from "@/features/whatsapp/useWhatsApp";
import type { IconName } from "@/components/ui/Icon";
import { useChatUnread } from "@/features/chat/unread";
import { useCan, P } from "@/lib/permissions";

export interface NavItem {
  to: string;
  icon: IconName;
  label: string;
  /** An unread count shown beside the item. */
  badge?: number | undefined;
}

/**
 * The pages this person may open, in menu order. The sidebar, the phone tab bar and the phone's
 * More page all read this one list, so no page can be reachable in one and missing in another.
 *
 * Hiding an item is a usability decision only: the route guard and the API both enforce access.
 */
export function useNavigation(): {
  main: NavItem[];
  admin: NavItem[];
  tabs: NavItem[];
} {
  const canViewUsers = useCan(P.usersView);
  const canViewRoles = useCan(P.rolesView);
  const canViewLeads = useCan(P.crmViewLead);
  const canAssignLeads = useCan(P.crmAssignLead);
  const canListCustomers = useCan(P.customersDirectory);
  const canUseDiary = useCan(P.diaryUse);
  const canViewReports = useCan(P.reportsView);
  const canViewIntegrations = useCan(P.integrationsView);
  // Document templates (ADR-121): for those who edit them, and managers who read them.
  const canManageTemplates = useCan(P.documentsManageTemplates);
  const canReadTemplates = useCan(P.documentsReadTemplates);
  const canSeeTemplates = canManageTemplates || (canReadTemplates && canAssignLeads);
  // Internal chat (ADR-125): everyone with chat.use; monitoring for chat.monitor only.
  const canChat = useCan(P.chatUse);
  const canMonitorChat = useCan(P.chatMonitor);
  const unread = useChatUnread(canChat).data?.total;
  // Unread WhatsApp chats (ADR-161), and chats of unknown numbers nobody has decided on (ADR-170).
  const whatsApp = useWhatsAppUnread().data;
  const canUseWhatsApp = useCan(P.whatsappUse);
  const customers = whatsApp?.chats ?? 0;
  const strangers = whatsApp?.waiting ?? 0;

  const dashboard: NavItem = { to: "/dashboard", icon: "layout-dashboard", label: "Dashboard" };
  const chat: NavItem = { to: "/chat", icon: "message-circle", label: "Chat", badge: unread };
  const myDay: NavItem = { to: "/crm/my-day", icon: "sun", label: "My day" };
  const diary: NavItem = { to: "/crm/diary", icon: "calendar-check", label: "Diary" };
  const leads: NavItem = { to: "/crm/leads", icon: "workflow", label: "Leads" };
  const inbox: NavItem = { to: "/crm/inbox", icon: "inbox", label: "Inbox", badge: customers };

  const pick = (...items: (NavItem | false)[]) => items.filter((i): i is NavItem => i !== false);

  const main = pick(
    dashboard,
    canChat && chat,
    canViewLeads && myDay,
    canUseDiary && diary,
    canViewLeads && leads,
    canViewLeads && inbox,
    canViewLeads &&
      canUseWhatsApp &&
      canAssignLeads && {
        to: "/crm/whatsapp-intake",
        icon: "message-square-text",
        label: "WhatsApp Intake",
        badge: strangers,
      },
    canAssignLeads &&
      canViewReports && {
        to: "/crm/reports",
        icon: "chart-no-axes-combined",
        label: "Sales performance",
      },
    // Reviewing lead emails (ADR-109); System Admin also finds it under Administration.
    canAssignLeads &&
      !canViewIntegrations && {
        to: "/settings/integrations/email",
        icon: "mail",
        label: "Lead emails",
      },
  );
  // Client 18 Dec: Customers and the team-management pages sit under Administration.
  const admin = pick(
    canListCustomers && { to: "/crm/customers", icon: "user", label: "Customers" },
    canAssignLeads && { to: "/crm/assignment", icon: "shuffle", label: "Lead assignment" },
    canAssignLeads && { to: "/crm/teams", icon: "users-round", label: "Teams" },
    canAssignLeads && { to: "/crm/leave", icon: "calendar-x", label: "Staff leave" },
    canViewUsers && { to: "/admin/users", icon: "users", label: "Users" },
    canViewRoles && { to: "/admin/roles", icon: "shield", label: "Roles" },
    canViewIntegrations && {
      to: "/settings/integrations/email",
      icon: "mail",
      label: "Email intake",
    },
    canViewIntegrations && {
      to: "/settings/integrations/gateway",
      icon: "plug",
      label: "Lead API gateway",
    },
    canViewIntegrations && {
      to: "/settings/integrations/whatsapp",
      icon: "message-square-text",
      label: "WhatsApp",
    },
    canSeeTemplates && { to: "/settings/documents", icon: "file-text", label: "Document templates" },
    canMonitorChat && { to: "/admin/chat-monitor", icon: "shield", label: "Chat monitoring" },
  );
  // Up to four on a phone, then More (ADR-141). Messages holds the inbox, WhatsApp Intake and the chat.
  const tabs = pick(
    canViewLeads ? myDay : dashboard,
    canViewLeads && leads,
    canUseDiary && diary,
    (canViewLeads || canChat) && {
      to: canViewLeads ? "/crm/inbox" : "/chat",
      icon: "message-circle",
      label: "Messages",
      badge: (unread ?? 0) + customers + strangers,
    },
  );
  return { main, admin, tabs };
}
