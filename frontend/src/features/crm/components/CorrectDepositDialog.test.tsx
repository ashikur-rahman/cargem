import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import type { DepositItem } from "@/features/crm/types";
import { P, type Session, SessionContext } from "@/lib/permissions";
import CorrectDepositDialog from "./CorrectDepositDialog";

/** Only those who may enter cash can open this pop-up. */
const manager: Session = {
  user: {} as Session["user"],
  roles: [],
  permissions: new Set<string>([P.crmConfigure]),
};

const typed: DepositItem = {
  id: 7,
  amount: "990.00",
  method: "CASH",
  reservedAt: "2026-12-28T14:41:00Z",
  recordedByName: "Jo Lee",
  version: 0,
  corrections: [],
};

function draw(deposits: DepositItem[]): string {
  return renderToStaticMarkup(
    <QueryClientProvider client={new QueryClient()}>
      <SessionContext.Provider value={manager}>
        <CorrectDepositDialog
          leadPublicId="l-1"
          deposits={deposits}
          onClose={() => {}}
        />
      </SessionContext.Provider>
    </QueryClientProvider>,
  );
}

describe("the Correct deposit pop-up", () => {
  it("starts from what the deposit says now and asks for a reason", () => {
    const html = draw([typed]);
    expect(html).toContain(
      "Now <strong>£990 by cash</strong>, typed by Jo Lee on 28 Dec 2026, 14:41. The old figure",
    );
    expect(html).toMatch(/id="deposit-amount"[^>]*value="990"/);
    expect(html).toMatch(/type="radio"[^>]*value="CASH"[^>]*checked|checked[^>]*value="CASH"/);
    expect(html.match(/checked/g)).toHaveLength(1);
    expect(html).toContain("Reason for the correction");
    expect(html).toContain("Save correction");
    // Nothing is said to be missing before the first try.
    expect(html).not.toContain('role="alert"');
    expect(html).not.toContain("Which deposit");
  });

  it("says who typed it first once it has been corrected", () => {
    const html = draw([
      {
        ...typed,
        amount: "99.00",
        version: 1,
        corrections: [
          {
            at: "2026-12-28T15:00:00Z",
            reason: "One nought too many",
            oldAmount: "990.00",
            oldMethod: "CASH",
            newAmount: "99.00",
            newMethod: "CASH",
          },
        ],
      },
    ]);
    expect(html).toContain(
      "Now <strong>£99 by cash</strong>, first typed by Jo Lee on 28 Dec 2026, 14:41.",
    );
  });

  it("asks which one when the lead has several, the latest first", () => {
    const html = draw([
      { ...typed, id: 9, amount: "401.50", method: "STRIPE_LINK" },
      typed,
    ]);
    expect(html).toContain("Which deposit");
    expect(html.match(/<option/g)).toHaveLength(2);
    expect(html).toContain("£401.50 by Stripe link, 28 Dec 2026, 14:41");
    expect(html).toMatch(/id="deposit-amount"[^>]*value="401.50"/);
  });
});
