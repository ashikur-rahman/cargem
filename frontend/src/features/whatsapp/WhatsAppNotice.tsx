import { useLocation } from "react-router-dom";
import RiseNotice from "@/components/layout/RiseNotice";
import { useWhatsAppUnread } from "./useWhatsApp";

/** A short notice when a customer writes on WhatsApp while the person is elsewhere (ADR-161). */
export default function WhatsAppNotice() {
  const unread = useWhatsAppUnread().data;
  const { pathname } = useLocation();
  const total = unread?.latest.reduce((sum, c) => sum + c.unread, 0);
  const newest = unread?.latest[0];
  return (
    <RiseNotice
      total={total}
      quiet={pathname.startsWith("/crm/inbox")}
      text={() => `${newest?.person ?? "A customer"} wrote on WhatsApp.`}
      to={
        newest
          ? `/crm/leads/${newest.leadPublicId}?tab=whatsapp`
          : "/crm/inbox?channel=WHATSAPP"
      }
      action="Open"
    />
  );
}
