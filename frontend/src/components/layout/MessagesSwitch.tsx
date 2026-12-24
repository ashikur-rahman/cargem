import { NavLink } from "react-router-dom";
import { useCan, P } from "@/lib/permissions";
import { useNarrow } from "@/lib/useNarrow";

/** On a phone the Messages tab holds two pages: the customers' inbox and the team chat (ADR-141). */
export default function MessagesSwitch() {
  const narrow = useNarrow();
  const canInbox = useCan(P.crmViewLead);
  const canChat = useCan(P.chatUse);
  if (!narrow || !canInbox || !canChat) return null;
  return (
    <nav className="view-switch messages-switch" aria-label="Messages">
      <NavLink to="/crm/inbox" className="view-switch-item">
        Customers
      </NavLink>
      <NavLink to="/chat" className="view-switch-item">
        Team chat
      </NavLink>
    </nav>
  );
}
