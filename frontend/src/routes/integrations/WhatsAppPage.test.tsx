import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import type { WhatsAppStatus } from "@/features/integrations/types";
import { WhatsAppCard } from "./WhatsAppPage";

const ready: WhatsAppStatus = {
  available: true,
  configured: true,
  receiving: true,
  missingSettings: [],
  phoneNumberId: "100200300400500",
  callbackPath: "/api/v1/webhooks/whatsapp",
  verifiedAt: "2026-12-30T16:00:00Z",
  lastReceivedAt: "2026-12-30T16:05:00Z",
  received: 3,
  unknownNumber: 0,
  refused: 0,
};

const show = (change: Partial<WhatsAppStatus> = {}, origin = "https://crm.example.test") =>
  renderToStaticMarkup(<WhatsAppCard status={{ ...ready, ...change }} origin={origin} />);

describe("WhatsApp connection", () => {
  it("names what the server is missing", () => {
    expect(show({ configured: false, missingSettings: ["WHATSAPP_APP_SECRET"] })).toContain(
      "The server is missing WHATSAPP_APP_SECRET.",
    );
  });

  it("goes from waiting for Meta to receiving, and says chats are not connected yet", () => {
    expect(show({ verifiedAt: undefined })).toContain("Waiting for Meta");
    expect(show({ receiving: false })).toContain("Receiving is off");
    expect(show()).toContain(">Receiving<");
    expect(show()).toContain("not connected yet");
  });

  it("gives the callback address only where Meta can reach it", () => {
    expect(show()).toContain("https://crm.example.test/api/v1/webhooks/whatsapp");
    expect(show({}, "http://localhost:8089")).not.toContain("localhost");
  });

  it("points at the setting behind a wrong secret or number", () => {
    expect(show({ received: 0, refused: 2 })).toContain("Check WHATSAPP_APP_SECRET");
    expect(show({ unknownNumber: 1 })).toContain("check WHATSAPP_PHONE_NUMBER_ID");
  });

  it("tells another dealership nothing", () => {
    const html = show({ available: false, phoneNumberId: undefined, callbackPath: undefined });
    expect(html).toContain("not set up for this dealership");
    expect(html).not.toContain("Phone number ID");
  });
});
