import { onlineManager, QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { ApiError } from "@/lib/api-client";
import { P, type Session, SessionContext } from "@/lib/permissions";
import StageDetailsDialog from "./StageDetailsDialog";

const lead = {
  publicId: "l-1",
  customerName: "Sam Fixture",
  vehicleRegistration: "AB12 CDE",
  assignedUserName: "Jo Lee",
};

/** The pop-up as first drawn, with what the server holds for the lead already loaded. */
function draw(
  code: string,
  label: string,
  onRecord: object = {},
  permissions: string[] = [],
): string {
  const client = new QueryClient();
  client.setQueryData(["crm", "lead", "l-1"], { ...lead, onRecord });
  return drawWith(client, code, label, permissions);
}

function drawWith(
  client: QueryClient,
  code: string,
  label: string,
  permissions: string[] = [],
): string {
  const session: Session = {
    user: {} as Session["user"],
    roles: [],
    permissions: new Set(permissions),
  };
  return renderToStaticMarkup(
    <QueryClientProvider client={client}>
      <SessionContext.Provider value={session}>
        <StageDetailsDialog
          lead={lead}
          stage={{ code, label }}
          onClose={() => {}}
          onMoved={() => {}}
        />
      </SessionContext.Provider>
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

  it("asks for the deposit and one way it was paid; cash only from a Sales Manager", () => {
    const html = draw("RESERVED_DEPOSIT", "Reserved / Deposit", {}, [
      P.crmConfigure,
    ]);
    expect(html).toContain("Deposit amount");
    expect(count(html, /type="radio"/g)).toBe(4);
    for (const way of ["Card machine", "Bank transfer", "Stripe link", "Cash"])
      expect(html).toContain(`<span>${way}</span>`);
    expect(html).not.toContain("Ask a Sales Manager");

    const theirs = draw("RESERVED_DEPOSIT", "Reserved / Deposit");
    expect(count(theirs, /type="radio"/g)).toBe(3);
    expect(theirs).toContain("Paid in cash? Ask a Sales Manager to enter it.");
  });

  it("asks for nothing when the lead could not be loaded, and offers to try again (ADR-162)", async () => {
    const client = new QueryClient({
      defaultOptions: { queries: { retry: false, retryOnMount: false } },
    });
    await client.prefetchQuery({
      queryKey: ["crm", "lead", "l-1"],
      queryFn: () =>
        Promise.reject(
          new ApiError({
            title: "Service unavailable",
            status: 503,
            code: "UNAVAILABLE",
            requestId: "req-1",
          } as ConstructorParameters<typeof ApiError>[0]),
        ),
    });
    for (const [code, label] of [
      ["RESERVED_DEPOSIT", "Reserved / Deposit"],
      ["HANDOVER", "Handover"],
      ["WON", "Won"],
    ] as const) {
      const html = drawWith(client, code, label);
      expect(html).toContain("Could not load this lead");
      expect(html).toContain("Reference: req-1");
      expect(html).toContain("Try again");
      expect(html).not.toContain("Deposit amount");
      expect(html).not.toContain("The deposit is recorded.");
      expect(html).toMatch(/type="submit"[^>]*disabled=""/);
    }
    // How the customer was contacted does not depend on what the lead has.
    expect(drawWith(client, "QUALIFIED", "Commu. Started")).toContain(
      "How did you contact the customer?",
    );
  });

  it("asks for nothing while the computer is offline either", () => {
    onlineManager.setOnline(false);
    try {
      const html = drawWith(new QueryClient(), "RESERVED_DEPOSIT", "Reserved / Deposit");
      expect(html).toContain("Could not load this lead");
      expect(html).not.toContain("Deposit amount");
      expect(html).toMatch(/type="submit"[^>]*disabled=""/);
    } finally {
      onlineManager.setOnline(true);
    }
  });

  it("says that Won closes the lead, and asks for the deposit it still needs", () => {
    const short = draw("WON", "Won", { neededForWon: "401.00" });
    expect(short).toContain("<strong>£401</strong> is still to be recorded");
    expect(short).toContain("Deposit amount");
    expect(short).toContain("Only a Sales Manager or System Admin can reopen it");
    const paid = draw("WON", "Won");
    expect(paid).toContain("The deposit is recorded.");
    expect(paid).not.toContain("Deposit amount");
    expect(paid).toContain("Only a Sales Manager or System Admin can reopen it");
  });

  it("does not ask again for a payment the lead has", () => {
    const html = draw("RESERVED_DEPOSIT", "Reserved / Deposit", {
      deposit: {
        amount: "99.00",
        reservedAt: "2026-12-21T10:00:00Z",
        total: "99.00",
        payments: 1,
      },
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

  it("takes a payment with the handover, and only there; cash only from a Sales Manager", () => {
    const deposit = {
      amount: "99.00",
      reservedAt: "2026-12-21T10:00:00Z",
      total: "99.00",
      payments: 1,
    };
    const html = draw("HANDOVER", "Handover", { deposit });
    expect(html).toContain("Deposit amount (optional)");
    expect(html).toContain("Deposit received by");
    expect(html).toContain("£99 received so far");
    for (const way of ["Card machine", "Bank transfer", "Stripe link"])
      expect(html).toContain(`${way}</option>`);
    expect(html).not.toContain("Cash</option>");
    expect(html).toContain("Paid in cash? Ask a Sales Manager to enter it.");
    expect(draw("HANDOVER", "Handover", {}, [P.crmConfigure])).toContain(
      "Cash</option>",
    );
    // Also when the handover is in the diary already.
    const handover = { dueAt: "2027-01-09T10:30:00Z" };
    expect(draw("HANDOVER", "Handover", { handover })).toContain(
      "Deposit amount (optional)",
    );
    expect(draw("BOOKING_VIEWING", "Viewing", { deposit })).not.toContain(
      "Deposit amount",
    );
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
