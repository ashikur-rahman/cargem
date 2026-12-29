import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { afterAll, beforeAll, describe, expect, it, vi } from "vitest";
import type { LeadDetail, LeadOptions, MessageItem } from "@/features/crm/types";
import { ApiError } from "@/lib/api-client";
import { P, type Session, SessionContext } from "@/lib/permissions";
import LeadPage from "./LeadPage";

const lead: LeadDetail = {
  publicId: "l-1",
  customerPublicId: "c-1",
  customerName: "Sam Fixture",
  customerPhone: "+447700900123",
  customerEmail: "sam@example.com",
  customerMatch: "CREATED",
  sourceCode: "WEBSITE",
  stageCode: "QUALIFIED",
  stageLabel: "Commu. Started",
  daysInStage: 3,
  ageing: "BREACHED",
  assignedUserId: 4,
  assignedUserName: "Jo Lee",
  vehicleRegistration: "AB12CDE",
  stockVehicleLinked: false,
  doNotContact: false,
  boardHidden: false,
  createdAt: "2026-12-01T09:00:00Z",
  temperature: "HOT",
  temperatureInfo: { marked: false },
  sourceTouches: [{ sourceCode: "WEBSITE", channel: "STAFF", touchedAt: "2026-12-01T09:00:00Z" }],
  customerEnquiries: [],
  stageHistory: [{ toStageCode: "NEW_LEAD", enteredAt: "2026-12-01T09:00:00Z" }],
  assignments: [],
};

const options: LeadOptions = {
  stages: [
    { code: "NEW_LEAD", label: "New Lead" },
    { code: "QUALIFIED", label: "Commu. Started" },
    { code: "WON", label: "Won / Sold" },
  ],
  lostReasons: [{ code: "ELSEWHERE", label: "Bought elsewhere" }],
  assignees: [{ id: 4, name: "Jo Lee" }],
};

const at = { sendStatus: "LOGGED", occurredAt: "2026-12-02T09:00:00Z" } as const;
const messages: MessageItem[] = [
  { id: 1, channel: "EMAIL", direction: "INBOUND", subject: "Is it still for sale?", body: "Hello", ...at },
  { id: 2, channel: "NOTE", direction: "OUTBOUND", body: "Wants a tow bar", actorName: "Jo Lee", ...at },
  { id: 3, channel: "NOTE", direction: "INBOUND", body: "The customer opened the disclosure", ...at },
];

const EXECUTIVE = [
  P.crmViewLead,
  P.crmMoveLead,
  P.crmManageActivity,
  P.customersView,
  P.customersManage,
];
const MANAGER = [...EXECUTIVE, P.crmAssignLead, P.crmConfigure, P.customersEditDetails];

/** The page on a desk, as first drawn, with what the server holds already loaded. */
function draw(
  permissions: string[],
  change: Partial<LeadDetail> = {},
  { tab = "", error }: { tab?: string; error?: ApiError } = {},
): string {
  const session: Session = {
    user: { email: "jo@example.com" } as Session["user"],
    roles: [],
    permissions: new Set(permissions),
  };
  const client = new QueryClient({ defaultOptions: { queries: { retryOnMount: false } } });
  if (error)
    client
      .getQueryCache()
      .build(client, { queryKey: ["crm", "lead", "l-1"] })
      .setState({ status: "error", error, fetchStatus: "idle" });
  else client.setQueryData(["crm", "lead", "l-1"], { ...lead, ...change });
  client.setQueryData(["crm", "options"], options);
  client.setQueryData(["crm", "lead", "l-1", "messages"], messages);
  client.setQueryData(["crm", "activities", "l-1"], []);
  client.setQueryData(["crm", "customer", "c-1"], {
    publicId: "c-1",
    version: 0,
    addressLine1: "1 High Street",
    postcode: "RM13 8AA",
    vrms: ["AB12 CDE", "XY21ZZZ"],
    contacts: [],
  });
  return renderToStaticMarkup(
    <QueryClientProvider client={client}>
      <SessionContext.Provider value={session}>
        <MemoryRouter initialEntries={[`/crm/leads/l-1${tab ? `?tab=${tab}` : ""}`]}>
          <Routes>
            <Route path="/crm/leads/:publicId" element={<LeadPage />} />
          </Routes>
        </MemoryRouter>
      </SessionContext.Provider>
    </QueryClientProvider>,
  );
}

/** The words of the page in order, without its tags. */
const words = (html: string) =>
  html.replace(/<[^>]+>/g, " ").replace(/&amp;/g, "&").replace(/\s+/g, " ");

// Drawn without a browser, React warns about each layout effect; none of them runs here.
beforeAll(() => {
  const error = console.error;
  vi.spyOn(console, "error").mockImplementation((...args: unknown[]) => {
    if (!String(args[0]).includes("useLayoutEffect does nothing on the server")) error(...args);
  });
});
afterAll(() => vi.restoreAllMocks());

describe("the lead page", () => {
  it("gives a Sales Manager the customer, the cars, the notes, every tab and every action", () => {
    const html = draw(MANAGER);
    const text = words(html);
    for (const part of [
      "Back to leads",
      "Stage: Commu. Started 3 days , overdue",
      "Hot",
      "Salesperson: Jo Lee",
      "Call",
      "Schedule",
      "Ask AI off",
      "Open customer",
      "Edit customer details",
      "+447700900123",
      "sam@example.com",
      "1 High Street, RM13 8AA",
      "Source: WEBSITE",
      "Name as received",
      "Registration as received",
      "Sources on this lead",
      "New enquiry",
      "No stock match",
      "XY21ZZZ",
      "Other enquiries",
      "Save note",
      "Everything",
      "Show History",
      "View email : Is it still for sale? Reply",
      "Log a call",
      "Send a WhatsApp message",
      "Send an email",
      "Send an SMS",
    ])
      expect(text).toContain(part);
    expect(html).toContain('aria-label="Registrations"');
    expect(html.match(/role="tab"/g)).toHaveLength(5);
    for (const tab of ["Timeline", "WhatsApp", "Documents", "Appointments", "Quotes & deals"])
      expect(text).toContain(tab);
    // The customer's cars once each: the lead's own is not repeated among the others.
    expect(html.match(/>AB12CDE</g)).toHaveLength(2);
  });

  it("lists the team's notes on the left, and also what the system noted on the timeline", () => {
    const text = words(draw(MANAGER));
    expect(text).toContain("Notes 1 J Jo Lee 02 Dec 2026, 09:00 Wants a tow bar");
    expect(text).toContain("Note Jo Lee 02 Dec 2026, 09:00 Wants a tow bar");
    expect(text).toContain("Automatic note 02 Dec 2026, 09:00 The customer opened the disclosure");
    expect(text.match(/The customer opened the disclosure/g)).toHaveLength(1);
  });

  it("lets a Sales Executive move the lead and fill in blanks, not assign it or change details", () => {
    const text = words(draw(EXECUTIVE));
    expect(text).toContain("Add missing details");
    expect(text).not.toContain("Edit customer details");
    // The stage, the temperature and the salesperson open a menu for a manager; here the first two.
    const menus = (html: string) => html.match(/pill-chevron/g);
    expect(menus(draw(MANAGER))).toHaveLength(3);
    expect(menus(draw(EXECUTIVE))).toHaveLength(2);
  });

  it("offers no calling, sending or replying on a do-not-contact lead, and says why", () => {
    const html = draw(MANAGER, { doNotContact: true });
    const text = words(html);
    expect(text).toContain("Do not contact");
    expect(text).toContain("calling and sending are switched off");
    for (const gone of ["Reply", "Log a call", "Send a", "Dial"]) expect(text).not.toContain(gone);
    expect(html).not.toMatch(/tel:|wa\.me/);
    expect(words(draw(MANAGER, { doNotContact: true }, { tab: "whatsapp" }))).not.toMatch(
      /Open the chat|Write a message/,
    );
    // Notes for the team and a visit are not contacting the customer.
    expect(text).toContain("Save note");
    expect(text).toContain("Schedule");
  });

  it("shows someone who may only read the lead no action at all", () => {
    const html = draw([P.crmViewLead]);
    const text = words(html);
    for (const gone of ["Save note", "Log a call", "Reply", "Schedule", "Edit", "Appointments"])
      expect(text).not.toContain(gone);
    expect(html).not.toContain('aria-label="Registrations"');
    expect(text).toContain("Stage: Commu. Started");
    expect(text).toContain("Salesperson: Jo Lee");
    // An address typed by hand opens the first tab, not one they do not have.
    expect(draw([P.crmViewLead], {}, { tab: "appointments" })).toMatch(
      /id="lead-tab-timeline"[^>]*aria-selected="true"/,
    );
  });

  it("says how a closed lead ended, without a temperature, and still books a handover", () => {
    const won = words(draw(EXECUTIVE, { wonAt: "2026-12-05T10:00:00Z", stageCode: "WON" }));
    expect(won).toContain("Won");
    expect(won).not.toContain("Hot");
    expect(won).toContain("Schedule");
    const lost = words(
      draw(EXECUTIVE, { lostAt: "2026-12-05T10:00:00Z", lostReasonCode: "ELSEWHERE", notes: "Nearer home" }),
    );
    expect(lost).toContain("Lost: Bought elsewhere · in Commu. Started");
    expect(lost).toContain("Marked lost: Bought elsewhere");
    expect(lost).toContain("Nearer home");
  });

  it("says when a lead is not there or not theirs", () => {
    const problem = (status: number) =>
      words(draw(MANAGER, {}, { error: new ApiError({ type: "about:blank", title: "No", status, code: "NO" }) }));
    expect(problem(403)).toContain("You do not have access to this page");
    expect(problem(404)).toMatch(/not found|does not exist/i);
    expect(problem(500)).toContain("Could not load this lead.");
  });
});
