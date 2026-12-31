import { Link, useLocation } from "react-router-dom";
import Icon from "@/components/ui/Icon";
import { useNavigation, type NavItem } from "./navigation";

const MESSAGES = ["/crm/inbox", "/crm/whatsapp-intake", "/chat"];

function isUnder(path: string, to: string): boolean {
  return path === to || path.startsWith(`${to}/`);
}

/**
 * The phone's bottom tabs (ADR-141): the four pages used all day, then More for every other page
 * this person may open. A page that has no tab of its own lights More.
 */
export default function TabBar() {
  const { tabs } = useNavigation();
  const { pathname } = useLocation();
  const isOn = (tab: NavItem) =>
    tab.label === "Messages"
      ? MESSAGES.some((to) => isUnder(pathname, to))
      : isUnder(pathname, tab.to);
  const more: NavItem = { to: "/more", icon: "ellipsis", label: "More" };
  const anyTab = tabs.some(isOn);
  return (
    <nav className="tabbar" aria-label="Main">
      {[...tabs, more].map((tab) => {
        const on = tab === more ? !anyTab : isOn(tab);
        const badge = tab.badge ?? 0;
        return (
          <Link
            key={tab.label}
            to={tab.to}
            className={on ? "tab active" : "tab"}
            aria-current={on ? "page" : undefined}
          >
            <Icon name={tab.icon} size={24} />
            <span>{tab.label}</span>
            {badge > 0 && (
              <span className="tab-badge" aria-label={`${badge} unread`}>
                {badge > 99 ? "99+" : badge}
              </span>
            )}
          </Link>
        );
      })}
    </nav>
  );
}
