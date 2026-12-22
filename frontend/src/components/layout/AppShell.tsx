import { useEffect, useState, useSyncExternalStore, type ReactNode } from "react";
import { NavLink, Outlet, useNavigate } from "react-router-dom";
import { useCan, useSession, P } from "@/lib/permissions";
import { useLogoutMutation } from "@/features/auth/hooks";
import ArrivalBanner from "@/components/layout/ArrivalBanner";
import NotificationBell from "@/components/layout/NotificationBell";
import AssignmentNotice from "@/components/layout/AssignmentNotice";
import Icon, { type IconName } from "@/components/ui/Icon";
import ChatNotice from "@/features/chat/components/ChatNotice";
import { useChatUnread } from "@/features/chat/unread";

/** localStorage key for the user's sidebar preference; survives navigation and reload. */
const COLLAPSED_KEY = "cargem.sidebar.collapsed";
/** Below this width the sidebar is always icons-only (mirrors the media query in app.css). */
const NARROW_QUERY = "(max-width: 767px)";

function readCollapsed(): boolean {
  try {
    return window.localStorage.getItem(COLLAPSED_KEY) === "true";
  } catch {
    return false;
  }
}

function subscribeNarrow(onChange: () => void) {
  if (typeof window.matchMedia !== "function") return () => {};
  const mql = window.matchMedia(NARROW_QUERY);
  mql.addEventListener("change", onChange);
  return () => mql.removeEventListener("change", onChange);
}

function isNarrow(): boolean {
  return typeof window.matchMedia === "function" && window.matchMedia(NARROW_QUERY).matches;
}

function SideLink({
  to,
  icon,
  collapsed,
  children,
  badge = 0,
}: {
  to: string;
  icon: IconName;
  collapsed: boolean;
  children: string;
  /** An unread count shown beside the item. */
  badge?: number | undefined;
}) {
  const label = badge > 0 ? `${children}, ${badge} unread` : children;
  return (
    <NavLink to={to} className="nav-item" title={collapsed ? label : undefined}>
      <Icon name={icon} />
      {/* The label is always in the accessibility tree; collapsed, it is only visually hidden. */}
      <span className="nav-label">{children}</span>
      {badge > 0 && (
        <span className="nav-badge" aria-label={`${badge} unread`}>
          {badge > 99 ? "99+" : badge}
        </span>
      )}
    </NavLink>
  );
}

/**
 * Application shell: sidebar, top bar and content slot (UI_UX_SPECIFICATION §3).
 *
 * Navigation items are filtered by permission. Hiding an item is a usability decision only — the
 * endpoint behind it is independently authorised, and a user who types the URL still receives 403.
 */
export default function AppShell() {
  const session = useSession();
  const logout = useLogoutMutation();
  const navigate = useNavigate();
  const canViewUsers = useCan(P.usersView);
  const canViewRoles = useCan(P.rolesView);
  const canViewSettings = useCan(P.settingsView);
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
  const unread = useChatUnread(canChat);

  const [collapsedPref, setCollapsedPref] = useState(readCollapsed);
  const narrow = useSyncExternalStore(subscribeNarrow, isNarrow, () => false);
  const collapsed = collapsedPref || narrow;

  useEffect(() => {
    try {
      window.localStorage.setItem(COLLAPSED_KEY, String(collapsedPref));
    } catch {
      // Storage unavailable (private mode, quota): the preference simply does not persist.
    }
  }, [collapsedPref]);

  function onLogout() {
    logout.mutate(undefined, {
      onSuccess: () => navigate("/login", { replace: true }),
    });
  }

  const initials = `${session.user.firstName[0] ?? ""}${session.user.lastName[0] ?? ""}`;

  const link = (to: string, icon: IconName, label: string): ReactNode => (
    <SideLink to={to} icon={icon} collapsed={collapsed}>
      {label}
    </SideLink>
  );

  return (
    <div className={collapsedPref ? "shell is-collapsed" : "shell"}>
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true" />
          <span className="brand-name">Cargem</span>
          <button
            type="button"
            className="sidebar-toggle"
            aria-expanded={!collapsedPref}
            aria-controls="main-nav"
            aria-label={collapsedPref ? "Expand sidebar" : "Collapse sidebar"}
            title={collapsedPref ? "Expand sidebar" : "Collapse sidebar"}
            onClick={() => setCollapsedPref((c) => !c)}
          >
            <Icon name={collapsedPref ? "panel-left-open" : "panel-left-close"} />
          </button>
        </div>
        <nav id="main-nav" aria-label="Main">
          {link("/dashboard", "layout-dashboard", "Dashboard")}
          {canChat && (
            <SideLink to="/chat" icon="message-circle" collapsed={collapsed} badge={unread.data?.total}>
              Chat
            </SideLink>
          )}
          {canViewLeads && link("/crm/my-day", "sun", "My day")}
          {canUseDiary && link("/crm/diary", "calendar-check", "Diary")}
          {canViewLeads && link("/crm/leads", "workflow", "Leads")}
          {canViewLeads && link("/crm/inbox", "inbox", "Inbox")}
          {canAssignLeads &&
            canViewReports &&
            link("/crm/reports", "chart-no-axes-combined", "Sales performance")}
          {/* Reviewing lead emails (ADR-109); System Admin also finds it under Administration. */}
          {canAssignLeads &&
            !canViewIntegrations &&
            link("/settings/integrations/email", "mail", "Lead emails")}

          {(canListCustomers || canAssignLeads || canViewUsers || canViewRoles || canViewSettings || canViewIntegrations || canSeeTemplates || canMonitorChat) && (
            <p className="nav-section">
              <span className="nav-label">Administration</span>
            </p>
          )}

          {/* Items are hidden without the permission; the route guard and the API both enforce it. */}
          {/* Client 18 Dec: Customers and the team-management pages sit under Administration. */}
          {canListCustomers && link("/crm/customers", "user", "Customers")}
          {canAssignLeads && link("/crm/assignment", "shuffle", "Lead assignment")}
          {canAssignLeads && link("/crm/teams", "users-round", "Teams")}
          {canAssignLeads && link("/crm/leave", "calendar-x", "Staff leave")}
          {canViewUsers && link("/admin/users", "users", "Users")}
          {canViewRoles && link("/admin/roles", "shield", "Roles")}
          {canViewIntegrations && link("/settings/integrations/email", "mail", "Email intake")}
          {canViewIntegrations && link("/settings/integrations/gateway", "plug", "Lead API gateway")}
          {canSeeTemplates && link("/settings/documents", "file-text", "Document templates")}
          {canMonitorChat && link("/admin/chat-monitor", "shield", "Chat monitoring")}
        </nav>
        <div className="sidebar-footer">
          <span className="text-subtle">Inventory platform</span>
        </div>
      </aside>

      <div className="shell-main">
        <header className="topbar">
          <div className="topbar-spacer" />
          <div className="topbar-user">
            {/* Reminders as a bell, not banners (client 22 Dec). */}
            <NotificationBell />
            <span className="avatar" aria-hidden="true">
              {initials}
            </span>
            <span className="topbar-name">
              {session.user.firstName} {session.user.lastName}
            </span>
            <NavLink to="/account" className="button-ghost topbar-action">
              <Icon name="user" size={16} />
              <span>My profile</span>
            </NavLink>
            <button type="button" className="button-ghost topbar-action" onClick={onLogout}>
              <Icon name="log-out" size={16} />
              <span>Log out</span>
            </button>
          </div>
        </header>

        <div className="content">
          <AssignmentNotice />
          <ChatNotice enabled={canChat} />
          <ArrivalBanner />
          <Outlet />
        </div>
      </div>
    </div>
  );
}
