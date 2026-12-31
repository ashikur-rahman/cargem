import { useEffect, useState } from "react";
import { NavLink, Outlet, useNavigate } from "react-router-dom";
import { useCan, useSession, P } from "@/lib/permissions";
import { useLogoutMutation } from "@/features/auth/hooks";
import ArrivalBanner from "@/components/layout/ArrivalBanner";
import NotificationBell from "@/components/layout/NotificationBell";
import AssignmentNotice from "@/components/layout/AssignmentNotice";
import { usePrefetchBoard } from "@/features/crm/boardQuery";
import { useLeadPreferences } from "@/features/crm/preferences";
import { useNavigation, type NavItem } from "@/components/layout/navigation";
import ThemeControl from "@/components/layout/ThemeControl";
import TabBar from "@/components/layout/TabBar";
import Icon, { type IconName } from "@/components/ui/Icon";
import WhatsAppNotice from "@/features/whatsapp/WhatsAppNotice";
import ChatNotice from "@/features/chat/components/ChatNotice";
import { useNarrow } from "@/lib/useNarrow";

/** localStorage key for the user's sidebar preference; survives navigation and reload. */
const COLLAPSED_KEY = "cargem.sidebar.collapsed";

function readCollapsed(): boolean {
  try {
    return window.localStorage.getItem(COLLAPSED_KEY) === "true";
  } catch {
    return false;
  }
}

function SideLink({
  to,
  icon,
  collapsed,
  children,
  badge = 0,
  onNear,
}: {
  to: string;
  icon: IconName;
  collapsed: boolean;
  children: string;
  /** An unread count shown beside the item. */
  badge?: number | undefined;
  /** The pointer or the keyboard has reached the item: a click is likely next. */
  onNear?: (() => void) | undefined;
}) {
  const label = badge > 0 ? `${children}, ${badge} unread` : children;
  return (
    <NavLink
      to={to}
      className="nav-item"
      title={collapsed ? label : undefined}
      onPointerEnter={onNear}
      onFocus={onNear}
    >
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
 * Application shell: sidebar, top bar and content slot (UI_UX_SPECIFICATION §3). On a phone the
 * sidebar gives way to the tab bar (ADR-141).
 *
 * Navigation items are filtered by permission. Hiding an item is a usability decision only — the
 * endpoint behind it is independently authorised, and a user who types the URL still receives 403.
 */
export default function AppShell() {
  const session = useSession();
  const logout = useLogoutMutation();
  const navigate = useNavigate();
  const canChat = useCan(P.chatUse);
  const { main, admin } = useNavigation();
  const prefetchBoard = usePrefetchBoard();
  // Known before Leads is clicked, so the click goes straight to the person's list or board.
  useLeadPreferences(useCan(P.crmMoveLead));

  const [collapsedPref, setCollapsedPref] = useState(readCollapsed);
  const narrow = useNarrow();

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

  const link = (item: NavItem) => (
    <SideLink
      key={item.to}
      to={item.to}
      icon={item.icon}
      collapsed={collapsedPref}
      badge={item.badge}
      onNear={item.to === "/crm/leads" ? prefetchBoard : undefined}
    >
      {item.label}
    </SideLink>
  );

  return (
    <div className={collapsedPref ? "shell is-collapsed" : "shell"}>
      <aside className="sidebar">
        <div className="brand">
          {/* The client's logo (user 29 Dec 10:08); the name beside it is the text. */}
          <img className="brand-mark" src="/icons/logo.png" alt="" width={36} height={36} />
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
          {main.map(link)}
          {admin.length > 0 && (
            <p className="nav-section">
              <span className="nav-label">Administration</span>
            </p>
          )}
          {admin.map(link)}
        </nav>
        <div className="sidebar-footer">
          <span className="text-subtle">Inventory platform</span>
        </div>
      </aside>

      <div className="shell-main">
        <header className="topbar">
          {narrow && <span className="topbar-brand">Cargem</span>}
          <div className="topbar-spacer" />
          <div className="topbar-user">
            {/* On a phone it is on the More tab. */}
            {!narrow && <ThemeControl />}
            {/* Reminders as a bell, not banners (client 22 Dec). */}
            <NotificationBell />
            {narrow ? (
              // My profile and Log out are on the More tab.
              <NavLink to="/account" className="avatar" aria-label="My profile">
                {initials}
              </NavLink>
            ) : (
              <>
                <span className="avatar" aria-hidden="true">
                  {initials}
                </span>
                <span className="topbar-name">
                  {session.user.firstName} {session.user.lastName}
                </span>
                <NavLink to="/account" className="button-ghost topbar-action" title="My profile">
                  <Icon name="user" size={16} />
                  <span>My profile</span>
                </NavLink>
                <button type="button" className="button-ghost topbar-action" title="Log out" onClick={onLogout}>
                  <Icon name="log-out" size={16} />
                  <span>Log out</span>
                </button>
              </>
            )}
          </div>
        </header>

        <div className="content">
          <AssignmentNotice />
          <ChatNotice enabled={canChat} />
          <WhatsAppNotice />
          <ArrivalBanner />
          <Outlet />
        </div>
        {narrow && <TabBar />}
      </div>
    </div>
  );
}
