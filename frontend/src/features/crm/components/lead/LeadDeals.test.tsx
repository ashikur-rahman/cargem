import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import type { DepositItem, LeadDetail } from "@/features/crm/types";
import { P, type Session, SessionContext } from "@/lib/permissions";
import LeadDeals from "./LeadDeals";

const paid = (id: number, over: Partial<DepositItem> = {}): DepositItem => ({
  id,
  amount: "99.00",
  method: "CARD_MACHINE",
  registration: "AB12CDE",
  reservedAt: "2026-12-28T14:41:00Z",
  recordedByName: "Jo Lee",
  version: 0,
  corrections: [],
  ...over,
});

function draw(deposits: DepositItem[], permissions: string[] = []): string {
  const session: Session = {
    user: {} as Session["user"],
    roles: [],
    permissions: new Set(permissions),
  };
  return renderToStaticMarkup(
    <QueryClientProvider client={new QueryClient()}>
      <SessionContext.Provider value={session}>
        <LeadDeals
          lead={{ publicId: "l-1", deposits } as LeadDetail}
          outcome="Reserved / Deposit"
          onDocuments={() => {}}
        />
      </SessionContext.Provider>
    </QueryClientProvider>,
  );
}

const removed = paid(2, {
  amount: "250.00",
  removed: {
    at: "2026-12-31T10:30:00Z",
    byName: "Pat Ray",
    reason: "Paid on another lead",
  },
});

describe("the deposits of a lead (ADR-162)", () => {
  it("lists what counts, says when an email reported it too, and tells of a removed one below", () => {
    const html = draw([
      paid(1, { emailReports: ["2026-12-28T15:00:00Z"] }),
      removed,
    ]);
    expect(html.match(/<tbody>.*<\/tbody>/)![0].match(/<tr>/g)).toHaveLength(1);
    expect(html).toContain(
      "Same payment in a reservation email, 28 Dec 2026, 15:00",
    );
    expect(html).toContain("Deposit removed: £250 by card machine");
    expect(html).toContain("Paid on another lead · by Pat Ray · 31 Dec 2026");
  });

  it("lets a Sales Manager or System Admin remove one, also an email's, while there is one", () => {
    const { method: _none, ...emailed } = paid(3);
    expect(draw([emailed], [P.crmConfigure])).toContain("Remove deposit");
    expect(draw([emailed], [P.crmConfigure])).not.toContain("Correct deposit");
    expect(draw([paid(1)])).not.toContain("Remove deposit");
    const none = draw([removed], [P.crmConfigure]);
    expect(none).not.toContain("Remove deposit");
    expect(none).toContain("No deposit recorded.");
  });
});
