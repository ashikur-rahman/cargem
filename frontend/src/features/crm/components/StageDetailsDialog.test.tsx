import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import StageDetailsDialog from "./StageDetailsDialog";

const lead = {
  publicId: "l-1",
  customerName: "Sam Fixture",
  vehicleRegistration: "AB12 CDE",
  assignedUserName: "Jo Lee",
};

/** The pop-up as first drawn, with what the server holds for the lead already loaded. */
function draw(code: string, label: string, onRecord: object = {}): string {
  const client = new QueryClient();
  client.setQueryData(["crm", "lead", "l-1"], { ...lead, onRecord });
  return renderToStaticMarkup(
    <QueryClientProvider client={client}>
      <StageDetailsDialog
        lead={lead}
        stage={{ code, label }}
        onClose={() => {}}
        onMoved={() => {}}
      />
    </QueryClientProvider>,
  );
}

const count = (html: string, part: RegExp) => html.match(part)?.length ?? 0;

describe("the pop-up of a stage", () => {
  it("asks how the customer was contacted, with an optional note", () => {
    const html = draw("QUALIFIED", "Commu. Started");
    expect(html).toContain("Move Sam Fixture to Commu. Started");
    expect(count(html, /type="checkbox"/g)).toBe(4);
    for (const way of ["Email", "SMS", "WhatsApp", "Call"])
      expect(html).toContain(`<span>${way}</span>`);
    expect(html).toContain("Note (optional)");
  });

  it("asks for the deposit and one way it was paid", () => {
    const html = draw("RESERVED_DEPOSIT", "Reserved / Deposit");
    expect(html).toContain("Deposit amount");
    expect(count(html, /type="radio"/g)).toBe(4);
    for (const way of ["Card machine", "Bank transfer", "Stripe link", "Cash"])
      expect(html).toContain(`<span>${way}</span>`);
  });

  it("does not ask again for a payment the lead has", () => {
    const html = draw("RESERVED_DEPOSIT", "Reserved / Deposit", {
      deposit: { amount: "99.00", reservedAt: "2026-12-21T10:00:00Z" },
    });
    expect(html).toContain("<strong>£99</strong> is already recorded");
    expect(html).toContain("reservation email, 21 Dec 2026, 10:00");
    expect(html).toContain("Add another payment");
    expect(html).not.toContain("Deposit amount");
  });

  it("asks for the day and time of a viewing and of a handover", () => {
    for (const [code, label, kind] of [
      ["BOOKING_VIEWING", "Viewing", "viewing"],
      ["HANDOVER", "Handover", "handover"],
    ] as const) {
      const html = draw(code, label);
      expect(html).toContain(`Day of the ${kind}`);
      expect(html).toContain('role="grid"');
      // One day takes the keyboard; the arrow keys move from there.
      expect(count(html, /class="cal-day[^"]*" tabindex="0"/g)).toBe(1);
      expect(html).toContain("Select time");
    }
  });

  it("shows a viewing already in the diary, and only for its own stage", () => {
    const viewing = {
      dueAt: "2027-01-09T10:30:00Z",
      responsibleName: "Jo Lee",
    };
    const html = draw("BOOKING_VIEWING", "Viewing", { viewing });
    expect(html).toContain("The viewing is already in the diary");
    expect(html).toContain("Saturday 9 January, 10:30");
    expect(html).not.toContain('role="grid"');
    expect(draw("HANDOVER", "Handover", { viewing })).toContain('role="grid"');
  });
});
