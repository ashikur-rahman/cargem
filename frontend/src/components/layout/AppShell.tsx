import { NavLink, Outlet, useNavigate } from "react-router-dom";
import { useCan, useSession, P } from "@/lib/permissions";
import { useLogoutMutation } from "@/features/auth/hooks";
import ReminderBanner from "@/components/layout/ReminderBanner";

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
  const canViewReports = useCan(P.reportsView);
  const canViewIntegrations = useCan(P.integrationsView);

  function onLogout() {
    logout.mutate(undefined, {
      onSuccess: () => navigate("/login", { replace: true }),
    });
  }

  const initials = `${session.user.firstName[0] ?? ""}${session.user.lastName[0] ?? ""}`;

  return (
    <div className="shell">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true" />
          <span className="brand-name">Cargem</span>
        </div>
        <nav aria-label="Main">
          <NavLink to="/dashboard" className="nav-item">
            Dashboard
          </NavLink>
          {canViewLeads && (
            <NavLink to="/crm/my-day" className="nav-item">
              My day
            </NavLink>
          )}
          {canViewLeads && (
            <NavLink to="/crm/leads" className="nav-item">
              Leads
            </NavLink>
          )}
          {canAssignLeads && canViewReports && (
            <NavLink to="/crm/reports" className="nav-item">
              Sales performance
            </NavLink>
          )}
          {canAssignLeads && (
            <NavLink to="/crm/assignment" className="nav-item">
              Lead assignment
            </NavLink>
          )}
          {canAssignLeads && (
            <NavLink to="/crm/teams" className="nav-item">
              Teams
            </NavLink>
          )}
          {canAssignLeads && (
            <NavLink to="/crm/leave" className="nav-item">
              Staff leave
            </NavLink>
          )}
          {/* Reviewing lead emails (ADR-109); System Admin also finds it under Administration. */}
          {canAssignLeads && !canViewIntegrations && (
            <NavLink to="/settings/integrations/email" className="nav-item">
              Lead emails
            </NavLink>
          )}

          {(canViewUsers || canViewRoles || canViewSettings || canViewIntegrations) && (
            <p className="nav-section">Administration</p>
          )}

          {/* Items are hidden without the permission; the route guard and the API both enforce it. */}
          {canViewUsers && (
            <NavLink to="/admin/users" className="nav-item">
              Users
            </NavLink>
          )}
          {canViewRoles && (
            <NavLink to="/admin/roles" className="nav-item">
              Roles
            </NavLink>
          )}
          {canViewIntegrations && (
            <NavLink to="/settings/integrations/email" className="nav-item">
              Email intake
            </NavLink>
          )}
        </nav>
        <div className="sidebar-footer">
          <span className="text-subtle">Inventory platform</span>
        </div>
      </aside>

      <div className="shell-main">
        <header className="topbar">
          <div className="topbar-spacer" />
          <div className="topbar-user">
            <span className="avatar" aria-hidden="true">
              {initials}
            </span>
            <span className="topbar-name">
              {session.user.firstName} {session.user.lastName}
            </span>
            <NavLink to="/account" className="button-ghost">
              My profile
            </NavLink>
            <button type="button" className="button-ghost" onClick={onLogout}>
              Log out
            </button>
          </div>
        </header>

        <div className="content">
          <ReminderBanner />
          <Outlet />
        </div>
      </div>
    </div>
  );
}
