import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router-dom";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import type { WhatsAppIntakeChat, WhatsAppIntakeItem } from "@/features/whatsapp/api";
import { IntakeChat, IntakeRow } from "./WhatsAppIntakePage";

const item = (change: Partial<WhatsAppIntakeItem> = {}): WhatsAppIntakeItem => ({
  conversationId: "abc",
  state: "NEW",
  person: "Robin Test",
  phone: "+447700900123",
  since: "2026-12-31T07:00:00Z",
  lastAt: "2026-12-31T09:00:00Z",
  snippet: "Is the Golf still there?",
  ...change,
});

function draw(change: Partial<WhatsAppIntakeItem>, stranger = true, written = 1) {
  const chat: WhatsAppIntakeChat = {
    chat: item(change),
    stranger,
    earlier: false,
    candidates: [],
    messages: Array.from({ length: written }, (_, id) => ({
      id,
      type: "text",
      text: "Hello",
      at: "2026-12-31T09:00:00Z",
      direction: "INBOUND" as const,
      status: "RECEIVED" as const,
    })),
  };
  return renderToStaticMarkup(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter>
        <IntakeChat chat={chat} onDecided={() => undefined} onStale={() => undefined} />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

const buttons = (html: string) =>
  [...html.matchAll(/<button[^>]*>([^<]+)<\/button>/g)].map((m) => m[1]);

describe("WhatsApp Intake", () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date("2026-12-31T10:00:00Z"));
  });
  afterEach(() => {
    vi.useRealTimers();
  });

  it("offers in each tab only what is possible there", () => {
    expect(buttons(draw({}))).toEqual(["Lead", "Block User", "Send to Junk"]);
    expect(buttons(draw({ state: "JUNK" }))).toEqual(["Lead", "Block User", "Not junk", "Delete"]);
    expect(buttons(draw({ state: "BLOCKED", atMeta: true }))).toEqual(["Unblock", "Delete"]);
    expect(buttons(draw({ state: "BLOCKED", atMeta: true }, true, 0))).toEqual(["Unblock"]);
  });

  it("asks whose chat it is where a customer has the number, and never deletes or blocks that", () => {
    expect(buttons(draw({ reason: "AMBIGUOUS" }, false))).toEqual(["Choose customer"]);
    expect(buttons(draw({ reason: "NUMBER_REUSED" }))).toEqual([
      "Lead",
      "Choose customer",
      "Block User",
      "Send to Junk",
    ]);
    expect(buttons(draw({ state: "JUNK" }, false))).toEqual(["Choose customer", "Not junk"]);
  });

  it("says when somebody is blocked in Cargem only", () => {
    expect(draw({ state: "BLOCKED", atMeta: false })).toContain("Blocked in Cargem only");
    expect(draw({ state: "BLOCKED", atMeta: true })).not.toContain("Blocked in Cargem only");
  });

  it("shows how long a new chat waits, and who put another one away", () => {
    const row = (change: Partial<WhatsAppIntakeItem>) =>
      renderToStaticMarkup(<IntakeRow row={item(change)} active={false} onOpen={() => undefined} />);
    expect(row({})).toContain("+447700900123 · waiting 3 hours");
    const junk = row({
      state: "JUNK",
      reviewedBy: "Sam Manager",
      reviewedAt: "2026-12-31T09:30:00Z",
    });
    expect(junk).toContain("Put in junk by Sam Manager");
    expect(junk).not.toContain("waiting");
  });
});
