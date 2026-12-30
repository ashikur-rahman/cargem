import { describe, expect, it } from "vitest";
import type { ActivityItem } from "@/features/crm/activities";
import { financeStepsOf, historyOf } from "@/features/crm/history";
import { timelineOf } from "@/features/crm/leadTimeline";
import type { LeadDetail, MessageItem } from "@/features/crm/types";
import type {
  Delivery,
  Finance,
  FinanceHistory,
  IssuedDocument,
  LeadDocuments,
} from "@/features/documents/customerDocuments";

const lead = {
  createdAt: "2026-12-01T09:00:00Z",
  customerEnquiries: [],
  sourceTouches: [
    { sourceCode: "CARGUR", channel: "EMAIL", touchedAt: "2026-12-03T09:00:00Z" },
    { sourceCode: "AUTOTRADER", channel: "EMAIL", touchedAt: "2026-12-01T09:00:00Z" },
  ],
  registrations: [
    { vrm: "AB12CDE", primary: true, origin: "ENQUIRY", addedAt: "2026-12-01T09:00:00.250Z" },
    { vrm: "XY21ZZZ", primary: false, origin: "STAFF", addedAt: "2026-12-04T10:00:00Z", addedByName: "Jo Sample" },
  ],
} as unknown as LeadDetail;

const history = historyOf(
  {
    deposits: [],
    stageHistory: [
      { fromStageCode: "NEW_LEAD", toStageCode: "QUALIFIED", enteredAt: "2026-12-02T09:00:00Z", actorUserId: 1, actorName: "Jo Sample", reason: "Email, Call", note: "Wants a test drive" },
      { toStageCode: "NEW_LEAD", enteredAt: "2026-12-01T09:00:00Z", reason: "email" },
    ],
    assignments: [
      { assignmentType: "REASSIGN", assignedAt: "2026-12-02T11:00:00Z", actorUserId: 1, actorName: "Jo Sample" },
    ],
  } as unknown as LeadDetail,
  (code) => (code === "NEW_LEAD" ? "New Lead" : "Commu. Started"),
  [{ at: "2026-12-02T12:00:00Z", by: "Jo Sample", what: "email changed" }],
);

const message = (id: number, occurredAt: string, channel = "NOTE") =>
  ({ id, occurredAt, channel, direction: "OUTBOUND", body: `m${id}`, sendStatus: "SENT" }) as MessageItem;

const booking = (b: Partial<ActivityItem>) =>
  ({
    id: 1,
    typeCode: "CALL",
    typeLabel: "Follow-up call",
    subject: "Follow-up call",
    status: "COMPLETED",
    dueAt: "2026-12-05T09:00:00Z",
    responsibleName: "Lee Sample",
    ...b,
  }) as ActivityItem;

const build = (over: Partial<Parameters<typeof timelineOf>[0]> = {}) =>
  timelineOf({ lead, history, messages: [], bookings: [], lostLabel: () => "Bought elsewhere", ...over });

const delivery = (d: Partial<Delivery>): Delivery => ({
  channel: "LINK_COPIED",
  templateCode: "IDD",
  status: "SHARED",
  sentAt: "2026-12-02T10:00:00Z",
  sentByName: "Jo Sample",
  ...d,
});

const disclosure = (d: Partial<IssuedDocument>) =>
  ({
    publicId: "d-1",
    reference: "IDD-000001",
    templateCode: "IDD",
    title: "Initial Document Disclosure",
    deliveries: [],
    ...d,
  }) as unknown as IssuedDocument;

const documents = (d: Partial<LeadDocuments>) =>
  ({
    documents: [],
    messages: [],
    messageOptions: [{ code: "FINANCE_APPROVED", name: "Finance Approved", fields: [] }],
    ...d,
  }) as unknown as LeadDocuments;

/** The timeline of the lead with nothing but its documents. */
const paperwork = (d: Partial<LeadDocuments>, over: Partial<Parameters<typeof timelineOf>[0]> = {}) =>
  build({
    history: [],
    lead: { ...lead, sourceTouches: [], registrations: [] },
    documents: documents(d),
    ...over,
  });

const words = (entries: ReturnType<typeof timelineOf>) =>
  entries.map((e) => e.line?.what ?? `message ${e.message?.id}`);

describe("the lead's timeline (ADR-158)", () => {
  it("puts history, further enquiries and later registrations in order, oldest first", () => {
    const entries = build();
    expect(words(entries)).toEqual([
      "Lead created in New Lead",
      "Moved from New Lead to Commu. Started",
      "Unassigned",
      "Email changed",
      "Enquired again from CARGUR",
      "Registration added",
    ]);
    expect(entries[1]!.line).toMatchObject({ note: "Email, Call: Wants a test drive", by: "by Jo Sample" });
    expect(entries[2]!.line?.icon).toBe("user-minus");
    expect(entries[4]!.line?.by).toBe("by email");
    // The registration the enquiry came with is part of the lead, not an event of its own.
    expect(entries[5]!.line).toMatchObject({ registration: "XY21ZZZ", by: "by Jo Sample" });
  });

  it("starts with the lead itself, though its salesperson was stored a moment earlier", () => {
    const [start] = history.slice(-1);
    const entries = build({
      history: [
        { ...start!, at: "2026-12-01T09:00:00.412Z" },
        { at: "2026-12-01T09:00:00.398Z", kind: "assign", what: "Assigned to Lee Sample", by: "by the system" },
      ],
    });
    expect(words(entries).slice(0, 2)).toEqual(["Lead created in New Lead", "Assigned to Lee Sample"]);
  });

  it("puts messages among the events by the instant, whatever their precision", () => {
    const entries = build({
      messages: [message(2, "2026-12-02T09:00:00.500Z", "EMAIL"), message(1, "2026-12-01T09:00:00Z")],
    });
    expect(words(entries).slice(0, 4)).toEqual([
      "Lead created in New Lead",
      "message 1",
      "Moved from New Lead to Commu. Started",
      "message 2",
    ]);
  });

  it("shows what was done, with its outcome and its car, and leaves out what was not", () => {
    const entries = build({
      history: [],
      lead: { ...lead, sourceTouches: [], registrations: [] },
      bookings: [
        booking({ id: 1, completedAt: "2026-12-05T09:05:00Z", outcome: "No answer", vehicleRegistration: "AB12CDE" }),
        booking({ id: 2, status: "OPEN" }),
        booking({ id: 3, status: "CANCELLED", cancelReason: "Not coming" }),
        booking({
          id: 4,
          typeCode: "TEST_DRIVE",
          typeLabel: "Test Drive / Viewing",
          subject: "Second look",
          completedAt: "2026-12-06T11:00:00Z",
          arrivedAt: "2026-12-06T10:00:00Z",
          arrivedByName: "Pat Sample",
          vehicleRegistration: "AB12CDE",
        }),
      ],
    });
    expect(entries.map((e) => e.line)).toEqual([
      { icon: "phone", registration: undefined, what: "Call logged", note: "No answer", by: "with Lee Sample" },
      { icon: "car", registration: "AB12CDE", what: "Customer arrived: Test Drive / Viewing", by: "noted by Pat Sample" },
      {
        icon: "car",
        registration: "AB12CDE",
        what: "Test Drive / Viewing done: Second look",
        note: undefined,
        by: "with Lee Sample",
      },
    ]);
  });

  it("says when and why the lead was lost", () => {
    const entries = build({
      lead: { ...lead, lostAt: "2026-12-07T09:00:00Z", lostReasonCode: "ELSEWHERE", notes: "Found one nearer home" },
    });
    expect(entries.at(-1)!.line).toMatchObject({
      what: "Marked lost: Bought elsewhere",
      note: "Found one nearer home",
    });
  });

  it("shows each step of the finance, with who did it and what was noted (user 30 Dec 09:43)", () => {
    const step = (fromStatus: string, toStatus: string, day: string, note?: string) =>
      ({ fromStatus, toStatus, note, actorName: "Jo Sample", changedAt: `2026-12-${day}T09:00:00Z` }) as FinanceHistory;
    const steps = historyOf(
      { deposits: [], stageHistory: [], assignments: [] },
      () => "",
      [],
      [
        step("IN_PROGRESS", "DECLINED", "05"),
        step("APPROVED", "IN_PROGRESS", "04", "Second lender"),
        step("IN_PROGRESS", "APPROVED", "03", "48 months"),
        step("NOT_STARTED", "IN_PROGRESS", "02"),
      ],
    );
    const entries = build({ history: steps, lead: { ...lead, sourceTouches: [], registrations: [] } });
    expect(entries.map((e) => [e.line?.what, e.line?.note, e.line?.by])).toEqual([
      ["Finance application started", undefined, "by Jo Sample"],
      ["Finance approved by the lender", "48 months", "by Jo Sample"],
      ["Finance application in progress again", "Second lender", "by Jo Sample"],
      ["Finance declined by the lender", undefined, "by Jo Sample"],
    ]);
    // In the History dialog, as a move from one status to the next.
    expect(steps.map((e) => [e.from, e.to]).at(-1)).toEqual(["Not started", "In progress"]);
  });

  it("names the document or template an email was sent from, where its subject does not", () => {
    const email = (id: number, occurredAt: string, subject: string) => ({ ...message(id, occurredAt, "EMAIL"), subject });
    const entries = paperwork(
      {
        documents: [
          disclosure({
            deliveries: [
              delivery({ channel: "EMAIL", subject: "Your documents from Cargem", sentAt: "2026-12-02T10:00:00.040Z" }),
              delivery({ channel: "EMAIL", subject: "Your documents from Cargem", sentAt: "2026-12-04T10:00:00Z" }),
            ],
          }),
        ],
        messages: [
          delivery({ channel: "EMAIL", templateCode: "FINANCE_APPROVED", subject: "Your vehicle finance", sentAt: "2026-12-03T10:00:00Z" }),
          delivery({ channel: "EMAIL", templateCode: "OLD_TEMPLATE", subject: "Opening hours", sentAt: "2026-12-03T11:00:00Z" }),
        ],
      },
      {
        messages: [
          email(1, "2026-12-02T10:00:00Z", "Your documents from Cargem"),
          email(2, "2026-12-03T10:00:00Z", "Your vehicle finance"),
          email(3, "2026-12-03T11:00:00Z", "Opening hours"),
          email(4, "2026-12-03T12:00:00Z", "Your documents from Cargem"),
        ],
      },
    );
    // The last was typed by hand, though its subject is the same; the one before it has no name of its own.
    expect(entries.map((e) => e.message && e.sentAs)).toEqual([
      "Initial Document Disclosure (IDD-000001)",
      "Finance Approved",
      undefined,
      undefined,
    ]);
  });

  it("shows a link that was copied or opened in WhatsApp, and a document that was cancelled", () => {
    const entries = paperwork({
      documents: [
        disclosure({
          deliveries: [
            delivery({ channel: "WHATSAPP_CLICK", sentAt: "2026-12-02T11:00:00Z" }),
            delivery({ sentAt: "2026-12-02T10:00:00Z" }),
          ],
          cancelledAt: "2026-12-02T12:00:00Z",
          cancelReason: "Wrong customer",
        }),
      ],
      messages: [delivery({ templateCode: "DOCUMENT_REQUEST", sentAt: "2026-12-02T13:00:00Z" })],
    });
    expect(entries.map((e) => e.line)).toEqual([
      { icon: "link", what: "Link copied: Initial Document Disclosure (IDD-000001)", by: "by Jo Sample" },
      { icon: "message-circle", what: "Opened in WhatsApp: Initial Document Disclosure (IDD-000001)", by: "by Jo Sample" },
      { icon: "x-circle", what: "Cancelled: Initial Document Disclosure (IDD-000001)", note: "Wrong customer" },
      { icon: "link", what: "Link copied: Request for documents", by: "by Jo Sample" },
    ]);
  });

  it("leaves what belongs to the customer's other leads to those leads", () => {
    const enquiry = (publicId: string, createdAt: string) =>
      ({ publicId, createdAt }) as LeadDetail["customerEnquiries"][number];
    // This lead was the customer's newest from 1 to 10 December.
    const middle = {
      ...lead,
      sourceTouches: [],
      registrations: [],
      customerEnquiries: [
        enquiry("later", "2026-12-10T09:00:00Z"),
        enquiry("this", lead.createdAt),
        enquiry("earlier", "2026-11-01T09:00:00Z"),
      ],
    };
    const shared = [
      delivery({ sentAt: "2026-11-02T10:00:00Z" }),
      delivery({ sentAt: "2026-12-02T10:00:00Z" }),
      delivery({ sentAt: "2026-12-11T10:00:00Z" }),
    ];
    const entries = paperwork({ documents: [disclosure({ deliveries: shared })] }, { lead: middle });
    expect(entries.map((e) => e.at)).toEqual(["2026-12-02T10:00:00Z"]);

    const application = (status: Finance["status"], started: string, ended: string) =>
      ({
        status,
        history: [
          { fromStatus: "IN_PROGRESS", toStatus: status, changedAt: ended },
          { fromStatus: "NOT_STARTED", toStatus: "IN_PROGRESS", changedAt: started },
        ],
      }) as Finance;
    const current = application("APPROVED", "2026-12-06T09:00:00Z", "2026-12-07T09:00:00Z");
    // The customer's list holds the current application too; it is not to be told twice.
    const all = [
      application("WITHDRAWN", "2026-12-12T09:00:00Z", "2026-12-13T09:00:00Z"),
      current,
      application("WITHDRAWN", "2026-12-04T09:00:00Z", "2026-12-05T09:00:00Z"),
      application("WITHDRAWN", "2026-11-04T09:00:00Z", "2026-12-04T08:00:00Z"),
    ];
    expect(financeStepsOf(middle, current, all).map((s) => s.changedAt)).toEqual([
      "2026-12-07T09:00:00Z",
      "2026-12-06T09:00:00Z",
      "2026-12-05T09:00:00Z",
      "2026-12-04T09:00:00Z",
    ]);
  });
});
