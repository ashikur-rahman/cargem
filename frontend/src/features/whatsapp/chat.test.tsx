import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";
import type { MessageStatus, WhatsAppMessage, WhatsAppTemplate } from "./api";
import type { LeadDetail } from "@/features/crm/types";
import { byDay, knownParts, merge, notices, preview, since, timeLeft, words } from "./chat";
import { Bubble, OnOtherLead } from "./WhatsAppPanel";

const message = (id: number, at: string, change: Partial<WhatsAppMessage> = {}) =>
  ({
    id,
    at,
    text: `Message ${id}`,
    type: "text",
    direction: "INBOUND",
    status: "RECEIVED",
    ...change,
  }) as WhatsAppMessage;

describe("WhatsApp chat", () => {
  it("keeps each message once, in the order they were written, a late one in its place", () => {
    const older = [message(1, "2026-12-30T10:00:00Z"), message(3, "2026-12-30T12:00:00Z")];
    const newest = [message(3, "2026-12-30T12:00:00Z"), message(4, "2026-12-30T11:00:00Z")];
    expect(merge(older, newest).map((m) => m.id)).toEqual([1, 4, 3]);
  });

  it("starts a new day at midnight in London, in summer too", () => {
    const days = byDay([
      message(1, "2026-06-30T22:30:00Z"),
      message(2, "2026-06-30T23:30:00Z"),
    ]);
    expect(days.map((d) => d.day)).toEqual(["2026-06-30", "2026-07-01"]);
  });

  it("says how long free text may be sent, and nothing once the time is over", () => {
    const now = Date.parse("2026-12-31T10:00:00Z");
    expect(timeLeft("2026-12-31T13:59:00Z", now)).toBe("3 hours");
    expect(timeLeft("2026-12-31T10:01:30Z", now)).toBe("1 minute");
    expect(timeLeft("2026-12-31T10:00:30Z", now)).toBeNull();
    expect(timeLeft("2026-12-31T09:00:00Z", now)).toBeNull();
  });

  it("says how long somebody waits, in days only from the second one on", () => {
    const now = Date.parse("2026-12-31T10:00:00Z");
    expect(since("2026-12-31T09:59:50Z", now)).toBe("1 minute");
    expect(since("2026-12-31T08:59:00Z", now)).toBe("1 hour");
    expect(since("2026-12-30T09:00:00Z", now)).toBe("25 hours");
    expect(since("2026-12-29T09:00:00Z", now)).toBe("2 days");
  });

  it("rings the bell once per new message in intake, and not when nobody waits", () => {
    const unread = { connected: true, chats: 0, latest: [], notDelivered: [] };
    const [one] = notices({ ...unread, waiting: 1, waitingAt: "2026-12-31T10:00:00Z" });
    expect(one).toMatchObject({
      id: "wa-intake:2026-12-31T10:00:00Z",
      text: "1 chat from an unknown number waits for a decision",
      to: "/crm/whatsapp-intake",
    });
    expect(notices({ ...unread, waiting: 0 })).toEqual([]);
  });

  it("shows a template as the customer reads it, with a gap where a part is missing", () => {
    const template = {
      name: "enquiry_reply",
      language: "en_GB",
      body: "Hello {{1}}, it's {{2}}.",
      footer: "Cargem",
      placeholders: ["1", "2"],
    } as WhatsAppTemplate;
    expect(preview(template, ["$& Robin", " "])).toBe("Hello $& Robin, it's ….\n\nCargem");
  });

  it("fills in the name, the car and a viewing still ahead, and never greets a phone number", () => {
    const now = Date.parse("2026-12-31T10:00:00Z");
    const lead = (customerName: string, dueAt?: string) =>
      ({
        customerName,
        vehicleRegistration: "AB12 CDE",
        onRecord: dueAt ? { viewing: { dueAt } } : undefined,
      }) as LeadDetail;
    expect(knownParts(lead("Zoë Test-Smith", "2027-01-02T10:30:00Z"), "Sam", now)).toEqual({
      first_name: "Zoë",
      salesperson: "Sam",
      vehicle: "AB12 CDE",
      day: "Saturday 2 January",
      time: "10:30",
    });
    for (const none of ["+447700900123", "robin@example.com", "AB12 CDE", "Customer"])
      expect(knownParts(lead(none, "2026-12-30T10:30:00Z"), "Sam", now)).toEqual({
        salesperson: "Sam",
        vehicle: "AB12 CDE",
      });
  });

  it("shows a customer's file, or says why there is none, and hides the word that stood for it", () => {
    const sent = (change: Partial<WhatsAppMessage>) =>
      renderToStaticMarkup(<Bubble message={message(7, "2026-12-31T10:00:00Z", change)} />);
    const saved = (mimeType: string, name: string) =>
      ({ state: "SAVED", mimeType, name, sizeBytes: 2048 }) as const;

    const photo = sent({ text: "[Photo] My car [red]", file: saved("image/jpeg", "a.jpg") });
    expect(photo).toContain('src="/api/v1/crm/whatsapp/messages/7/file"');
    expect(photo).toContain(">My car [red]<");
    expect(photo).not.toContain("[Photo]");
    const voice = sent({ text: "[Voice note]", file: saved("audio/ogg", "a.ogg") });
    // Nothing is fetched, or noted as opened, before someone presses play.
    expect(voice).toMatch(/<audio[^>]*preload="none"/);
    expect(voice).not.toContain("chat-message-body");
    expect(sent({ text: "[Document: v5.pdf]", file: saved("application/pdf", "v5.pdf") })).toContain(
      "2 KB",
    );

    const refused = sent({ text: "[Document: list.docx]", file: { state: "REFUSED" } });
    expect(refused).toContain("was not kept");
    expect(refused).toContain("[Document: list.docx]");
    const ours = sent({
      text: "[Document: list.docx]",
      file: { state: "REFUSED" },
      direction: "OUTBOUND",
      actorName: "From the phone",
    });
    expect(ours).toContain("It is in WhatsApp on the phone");
    expect(ours).not.toContain("Ask the customer");
    expect(words(message(1, "2026-12-31T10:00:00Z", { text: "[sic] hello" }))).toBe("[sic] hello");
  });

  it("says on which of the customer's leads new messages arrive, with the way there", () => {
    const notice = (canWrite: boolean, vehicle?: string) =>
      renderToStaticMarkup(
        <MemoryRouter>
          <OnOtherLead lead={{ leadPublicId: "abc", vehicle }} canWrite={canWrite} />
        </MemoryRouter>,
      );
    expect(notice(true, "AB12 CDE")).toContain('href="/crm/leads/abc?tab=whatsapp"');
    expect(notice(true, "AB12 CDE")).toContain("other lead, AB12 CDE</a>. Write here");
    expect(notice(false)).toContain("other lead</a>.</p>");
  });

  it("puts a number cut off, a refused token and undelivered messages above new ones in the bell", () => {
    const list = notices({
      connected: true,
      chats: 1,
      waiting: 0,
      accessRefusedAt: "2026-12-31T09:00:00Z",
      disconnectedAt: "2026-12-31T09:30:00Z",
      latest: [
        { leadPublicId: "a", person: "Robin", snippet: "Hi", at: "2026-12-31T10:00:00Z", unread: 1 },
      ],
      notDelivered: [
        { messageId: 5, leadPublicId: "b", person: "Alex", reason: "Gone", at: "2026-12-31T08:00:00Z" },
      ],
    });
    expect(list.map((n) => n.link)).toEqual([
      "See the number",
      "See the connection",
      "Alex",
      "Robin",
    ]);
    expect(list[3]!.to).toBe("/crm/leads/a?tab=whatsapp");
    expect(notices(undefined)).toEqual([]);
  });

  it("tells sent, delivered, read, failed and not confirmed apart in words", () => {
    const shown = (status: MessageStatus, failureReason?: string) =>
      renderToStaticMarkup(
        <Bubble
          message={message(1, "2026-12-31T10:00:00Z", {
            direction: "OUTBOUND",
            status,
            failureReason,
          })}
        />,
      );
    expect(shown("ACCEPTED")).toContain("Sending");
    expect(shown("SENT")).toContain("Sent");
    expect(shown("DELIVERED")).toContain("Delivered");
    expect(shown("READ")).toContain("Read");
    expect(shown("UNCONFIRMED")).toContain("may or may not have it");
    expect(shown("FAILED", "The number may not be on WhatsApp")).toContain(
      "Not sent: The number may not be on WhatsApp",
    );
  });
});
