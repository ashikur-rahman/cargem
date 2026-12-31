import type { LeadDetail } from "@/features/crm/types";
import { formatDay, formatTime, londonDay } from "@/lib/format";
import type {
  MessageStatus,
  WhatsAppFile,
  WhatsAppMessage,
  WhatsAppTemplate,
  WhatsAppUnread,
} from "./api";

/** The mark under a message staff sent: what it looks like and what it says. */
export const TICKS: Record<MessageStatus, { mark: string; label: string }> = {
  RECEIVED: { mark: "", label: "Received" },
  LOGGED: { mark: "", label: "Recorded, not sent" },
  QUEUED: { mark: "◷", label: "Sending" },
  ACCEPTED: { mark: "◷", label: "Sending" },
  SENT: { mark: "✓", label: "Sent" },
  DELIVERED: { mark: "✓✓", label: "Delivered" },
  READ: { mark: "✓✓", label: "Read" },
  UNCONFIRMED: { mark: "?", label: "Not confirmed" },
  FAILED: { mark: "!", label: "Not sent" },
};

/** In place of a file that cannot be opened here: a customer's, or one staff sent from the phone. */
export function notHere(state: Exclude<WhatsAppFile["state"], "SAVED">, ours: boolean): string {
  if (state === "WAITING") return "The file is on its way from WhatsApp.";
  if (ours) return "This file is not in Cargem. It is in WhatsApp on the phone.";
  return state === "REFUSED"
    ? "This file was not kept. Cargem keeps photos, PDFs, sound and video of up to 20 MB. Ask the customer to send it another way."
    : "WhatsApp no longer has this file. Ask the customer to send it again.";
}

const DAY = new Intl.DateTimeFormat("en-CA", {
  timeZone: "Europe/London",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
});

export function byDay(messages: WhatsAppMessage[]): { day: string; messages: WhatsAppMessage[] }[] {
  const out: { day: string; messages: WhatsAppMessage[] }[] = [];
  for (const m of messages) {
    const day = DAY.format(new Date(m.at));
    const last = out[out.length - 1];
    if (last?.day === day) last.messages.push(m);
    else out.push({ day, messages: [m] });
  }
  return out;
}

/** Older pages and the newest one as one chat: each message once, in the order they were written. */
export function merge(older: WhatsAppMessage[], newest: WhatsAppMessage[]): WhatsAppMessage[] {
  const all = new Map<number, WhatsAppMessage>();
  for (const m of [...older, ...newest]) all.set(m.id, m);
  return [...all.values()].sort((a, b) => Date.parse(a.at) - Date.parse(b.at) || a.id - b.id);
}

/** What the customer wrote with a file, without the "[Photo]" that stands for one shown here. */
export function words(m: WhatsAppMessage): string {
  return m.file?.state === "SAVED" ? m.text.replace(/^\[[^\]]*\]\s*/, "") : m.text;
}

export type Notice = {
  id: string;
  title: string;
  text: string;
  to: string;
  link: string;
  at: string;
};

/**
 * What the bell says about WhatsApp, most pressing first: Cargem's number is cut off or Meta refuses
 * its token (administrators only), a message of the person's own was not delivered, somebody unknown waits in intake, a customer wrote.
 * An id is new each time it happens again.
 */
export function notices(u: WhatsAppUnread | undefined): Notice[] {
  if (!u) return [];
  const chat = (lead: string) => `/crm/leads/${lead}?tab=whatsapp`;
  return [
    ...(u.disconnectedAt
      ? [
          {
            id: `wa-number:${u.disconnectedAt}`,
            title: "WhatsApp stopped",
            text: "Meta has cut the number off from Cargem, so nothing customers write arrives",
            to: "/settings/integrations/whatsapp",
            link: "See the number",
            at: u.disconnectedAt,
          },
        ]
      : []),
    ...(u.accessRefusedAt
      ? [
          {
            id: `wa-access:${u.accessRefusedAt}`,
            title: "WhatsApp stopped",
            text: "Meta refuses Cargem's access token, so nothing can be sent",
            to: "/settings/integrations/whatsapp",
            link: "See the connection",
            at: u.accessRefusedAt,
          },
        ]
      : []),
    ...u.notDelivered.map((m) => ({
      id: `wa-failed:${m.messageId}`,
      title: "WhatsApp not delivered",
      text: m.reason,
      to: chat(m.leadPublicId),
      link: m.person,
      at: m.at,
    })),
    ...(u.waiting > 0 && u.waitingAt
      ? [
          {
            id: `wa-intake:${u.waitingAt}`,
            title: "WhatsApp Intake",
            text:
              u.waiting === 1
                ? "1 chat from an unknown number waits for a decision"
                : `${u.waiting} chats from unknown numbers wait for a decision`,
            to: "/crm/whatsapp-intake",
            link: "Decide",
            at: u.waitingAt,
          },
        ]
      : []),
    ...u.latest.map((c) => ({
      id: `wa:${c.leadPublicId}:${c.at}`,
      title: "WhatsApp",
      text: c.snippet,
      to: chat(c.leadPublicId),
      link: c.person,
      at: c.at,
    })),
  ];
}

/** "3 hours", "25 minutes": how long free text may still be sent. */
export function timeLeft(until: string, now: number): string | null {
  const minutes = Math.floor((Date.parse(until) - now) / 60_000);
  if (minutes < 1) return null;
  if (minutes < 60) return minutes === 1 ? "1 minute" : `${minutes} minutes`;
  const hours = Math.floor(minutes / 60);
  return hours === 1 ? "1 hour" : `${hours} hours`;
}

/** A template as the customer will read it; a part not filled in yet shows as its gap. */
export function preview(t: WhatsAppTemplate, values: string[]): string {
  const body = t.body.replace(/\{\{([^{}]+)\}\}/g, (_gap, name: string) => {
    const at = t.placeholders.indexOf(name.trim());
    return values[at]?.trim() || "…";
  });
  return [t.header, body, t.footer].filter(Boolean).join("\n\n");
}

/**
 * What Cargem fills in by itself where a template has a part of that name (WHATSAPP_SETUP §7). A
 * customer without a name shows by phone, email or registration, which is no name to greet them by.
 */
export function knownParts(lead: LeadDetail, staff: string, now: number): Record<string, string> {
  const name = lead.customerName;
  const vehicle = lead.vehicleRegistration;
  const viewing = lead.onRecord?.viewing?.dueAt;
  const ahead = viewing && Date.parse(viewing) > now;
  return {
    salesperson: staff,
    ...(/^\p{L}[^@\d]*$/u.test(name) &&
      !["Customer", "Unknown"].includes(name) && { first_name: name.split(" ")[0] }),
    ...(vehicle && { vehicle }),
    ...(ahead && { day: formatDay(londonDay(viewing)), time: formatTime(viewing) }),
  };
}

/** Meta's names for people: "enquiry_reply" as "Enquiry reply". */
export function readable(name: string): string {
  const words = name.replace(/_/g, " ");
  return `${words.charAt(0).toUpperCase()}${words.slice(1)}`;
}

/** "3 minutes", "5 hours", "2 days": how long somebody has waited. */
export function since(from: string, now: number): string {
  const minutes = Math.max(1, Math.floor((now - Date.parse(from)) / 60_000));
  const [n, unit] =
    minutes < 60
      ? [minutes, "minute"]
      : minutes < 2_880
        ? [Math.floor(minutes / 60), "hour"]
        : [Math.floor(minutes / 1_440), "day"];
  return `${n} ${unit}${n === 1 ? "" : "s"}`;
}

export function whyWaiting(reason: string): string {
  switch (reason) {
    case "AMBIGUOUS":
      return "More than one customer has this number.";
    case "NUMBER_REUSED":
      return "WhatsApp gave this number to someone else, so it may not be the customer you know.";
    default:
      return "WhatsApp hides this person's number, and Cargem does not know them yet.";
  }
}
