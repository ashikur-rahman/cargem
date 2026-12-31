import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import type { WhatsAppNumber, WhatsAppStatus } from "@/features/integrations/types";
import { NumberFacts } from "./WhatsAppNumberCard";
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
  sending: false,
  missingForSending: ["WHATSAPP_ACCESS_TOKEN"],
  testPhonesOnly: false,
  unhandled: 0,
  failed: 0,
  filesWaiting: 0,
};

const show = (change: Partial<WhatsAppStatus> = {}, origin = "https://crm.example.test") =>
  renderToStaticMarkup(<WhatsAppCard status={{ ...ready, ...change }} origin={origin} />);

describe("WhatsApp connection", () => {
  it("names what the server is missing", () => {
    expect(show({ configured: false, missingSettings: ["WHATSAPP_APP_SECRET"] })).toContain(
      "The server is missing WHATSAPP_APP_SECRET.",
    );
  });

  it("goes from waiting for Meta to receiving to connected, and says what sending needs", () => {
    expect(show({ verifiedAt: undefined })).toContain("Waiting for Meta");
    expect(show({ receiving: false })).toContain("Receiving is off");
    expect(show()).toContain(">Receiving<");
    expect(show()).toContain("the server is missing WHATSAPP_ACCESS_TOKEN.");
    expect(show({ missingForSending: [] })).toContain("WHATSAPP_SEND_ENABLED is not true");
    const connected = show({ sending: true, missingForSending: [], testPhonesOnly: true });
    expect(connected).toContain(">Connected<");
    expect(connected).toContain("only to the test phones");
  });

  it("gives the callback address only where Meta can reach it", () => {
    expect(show()).toContain("https://crm.example.test/api/v1/webhooks/whatsapp");
    expect(show({}, "http://localhost:8089")).not.toContain("localhost");
  });

  it("points at the setting behind a wrong secret or number", () => {
    expect(show({ received: 0, refused: 2 })).toContain("Check WHATSAPP_APP_SECRET");
    expect(show({ unknownNumber: 1 })).toContain("check WHATSAPP_PHONE_NUMBER_ID");
  });

  it("says when Meta refuses the token, and when customers' files still wait for it", () => {
    expect(show({ accessRefusedAt: "2026-12-31T09:00:00Z" })).toContain("refused the access token");
    expect(show({ filesWaiting: 2 })).toContain("This needs WHATSAPP_ACCESS_TOKEN");
    const able = show({ filesWaiting: 1, missingForSending: [] });
    expect(able).toContain("1 customer&#x27;s file is");
    expect(able).not.toContain("This needs");
  });

  it("tells another dealership nothing", () => {
    const html = show({ available: false, phoneNumberId: undefined, callbackPath: undefined });
    expect(html).toContain("not set up for this dealership");
    expect(html).not.toContain("Phone number ID");
  });
});

describe("the number at Meta", () => {
  const number: WhatsAppNumber = {
    phone: "+44 7700 900000",
    name: "Cargem",
    connected: true,
    delivering: true,
    onPhone: false,
    quality: "GREEN",
    remarks: [],
  };
  const facts = (change: Partial<WhatsAppNumber> = {}) =>
    renderToStaticMarkup(<NumberFacts number={{ ...number, ...change }} />);

  it("says how the number stands, in words", () => {
    expect(facts()).toContain("+44 7700 900000");
    expect(facts()).toContain(">Good<");
    expect(facts({ quality: "UNKNOWN" })).toContain("Not rated yet");
    expect(facts({ connected: false })).toContain("Not yet");
    expect(facts({ remarks: ["The name is not approved."] })).toContain("The name is not approved.");
  });

  it("says how a new name stands, until customers see it", () => {
    expect(facts()).not.toContain("New name");
    const change = { newName: "Cargem Cars", newNameStatus: "PENDING_REVIEW" };
    expect(facts(change)).toContain("Cargem Cars: Meta is checking it");
    expect(facts({ ...change, newNameStatus: "APPROVED" })).toContain("connect the number again");
    expect(facts({ ...change, newNameStatus: "SOMETHING_NEW" })).toContain(">Cargem Cars<");
    expect(facts({ ...change, newName: "Cargem" })).not.toContain("New name");
  });

  it("says what a number that is on a phone too needs, and nothing of that for another", () => {
    expect(facts()).not.toContain("on the phone");
    const shared = facts({ onPhone: true });
    expect(shared).toContain("Yes, in WhatsApp Business");
    expect(shared).toContain("at least every 13 days");
    expect(shared).toContain("From the phone");
    const missing = facts({ onPhone: true, phoneMessages: false });
    expect(missing).toContain("press Subscribe beside smb_message_echoes");
    expect(missing).not.toContain("From the phone");
    expect(shared).not.toContain("cut off from Cargem. Link it again");
    expect(facts({ onPhone: true, connected: false })).toContain("Link it again on Meta");
  });

  it("shows only what went wrong when Meta could not be asked", () => {
    const wrong = facts({ problem: "Meta refuses the access token.", phone: undefined });
    expect(wrong).toContain("Meta refuses the access token.");
    expect(wrong).not.toContain("Connected to Cargem");
  });
});
