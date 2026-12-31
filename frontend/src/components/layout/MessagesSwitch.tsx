import { NavLink } from "react-router-dom";
import { useCan, P } from "@/lib/permissions";
import { useNarrow } from "@/lib/useNarrow";

/**
 * On a phone the Messages tab holds the customers' inbox, WhatsApp Intake for those who decide on it, and
 * the team chat (ADR-141, ADR-170).
 */
export default function MessagesSwitch() {
  const narrow = useNarrow();
  const canInbox = useCan(P.crmViewLead);
  const canChat = useCan(P.chatUse);
  const canPlace = [useCan(P.whatsappUse), useCan(P.crmAssignLead), canInbox].every(Boolean);
  if (!narrow || [canInbox, canChat, canPlace].filter(Boolean).length < 2) return null;
  return (
    <nav className="view-switch messages-switch" aria-label="Messages">
      {canInbox && (
        <NavLink to="/crm/inbox" className="view-switch-item">
          Customers
        </NavLink>
      )}
      {canPlace && (
        <NavLink to="/crm/whatsapp-intake" className="view-switch-item">
          Intake
        </NavLink>
      )}
      {canChat && (
        <NavLink to="/chat" className="view-switch-item">
          Team chat
        </NavLink>
      )}
    </nav>
  );
}
