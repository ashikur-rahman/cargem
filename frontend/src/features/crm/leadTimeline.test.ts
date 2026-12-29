import { describe, expect, it } from "vitest";
import type { ActivityItem } from "@/features/crm/activities";
import { historyOf } from "@/features/crm/history";
import { timelineOf } from "@/features/crm/leadTimeline";
import type { LeadDetail, MessageItem } from "@/features/crm/types";

const lead = {
  createdAt: "2026-12-01T09:00:00Z",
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
});
