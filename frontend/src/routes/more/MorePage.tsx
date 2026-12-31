import { Link, useNavigate } from "react-router-dom";
import { useNavigation, type NavItem } from "@/components/layout/navigation";
import ThemeControl from "@/components/layout/ThemeControl";
import Icon, { type IconName } from "@/components/ui/Icon";
import { useLogoutMutation } from "@/features/auth/hooks";
import { useSession } from "@/lib/permissions";

/**
 * More, the phone's last tab (ADR-141): every page this person may open that has no tab of its own,
 * then the theme, their profile and Log out, which a computer shows in the top bar.
 */
export default function MorePage() {
  const { main, admin, tabs } = useNavigation();
  const session = useSession();
  const logout = useLogoutMutation();
  const navigate = useNavigate();
  const hasMessages = tabs.some((t) => t.label === "Messages");
  const inTabs = (i: NavItem) =>
    tabs.some((t) => t.to === i.to) ||
    (hasMessages && ["/chat", "/crm/inbox", "/crm/whatsapp-intake"].includes(i.to));
  const work = main.filter((i) => !inTabs(i));
  return (
    <main className="page more-page">
      <header className="page-header">
        <h1>More</h1>
      </header>
      <Group title="Work" items={work} />
      <Group title="Administration" items={admin} />
      <section aria-labelledby="more-theme">
        <h2 id="more-theme" className="more-heading">
          Theme
        </h2>
        <ThemeControl />
      </section>
      <section aria-labelledby="more-account">
        <h2 id="more-account" className="more-heading">
          {session.user.firstName} {session.user.lastName}
        </h2>
        <ul className="more-list">
          <Row to="/account" icon="user" label="My profile" />
          <li>
            <button
              type="button"
              className="more-row"
              disabled={logout.isPending}
              onClick={() =>
                logout.mutate(undefined, {
                  onSuccess: () => navigate("/login", { replace: true }),
                })
              }
            >
              <Icon name="log-out" size={20} />
              <span>Log out</span>
            </button>
          </li>
        </ul>
      </section>
    </main>
  );
}

function Group({ title, items }: { title: string; items: NavItem[] }) {
  if (items.length === 0) return null;
  const id = `more-${title.toLowerCase()}`;
  return (
    <section aria-labelledby={id}>
      <h2 id={id} className="more-heading">
        {title}
      </h2>
      <ul className="more-list">
        {items.map((i) => (
          <Row key={i.to} to={i.to} icon={i.icon} label={i.label} />
        ))}
      </ul>
    </section>
  );
}

function Row({ to, icon, label }: { to: string; icon: IconName; label: string }) {
  return (
    <li>
      <Link to={to} className="more-row">
        <Icon name={icon} size={20} />
        <span>{label}</span>
        <Icon name="chevron-right" size={18} className="more-chevron" />
      </Link>
    </li>
  );
}
