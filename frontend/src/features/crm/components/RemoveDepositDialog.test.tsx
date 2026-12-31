import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import type { DepositItem } from "@/features/crm/types";
import RemoveDepositDialog from "./RemoveDepositDialog";

const typed: DepositItem = {
  id: 7,
  amount: "99.00",
  method: "CARD_MACHINE",
  reservedAt: "2026-12-28T14:41:00Z",
  recordedByName: "Jo Lee",
  version: 0,
  corrections: [],
};

function draw(deposits: DepositItem[]): string {
  return renderToStaticMarkup(
    <QueryClientProvider client={new QueryClient()}>
      <RemoveDepositDialog
        leadPublicId="l-1"
        deposits={deposits}
        onClose={() => {}}
      />
    </QueryClientProvider>,
  );
}

describe("the Remove deposit pop-up (ADR-162)", () => {
  it("says which deposit goes and what that does, and asks for a reason", () => {
    const html = draw([typed]);
    expect(html).toContain(
      "<strong>£99 by card machine</strong>, typed by Jo Lee on 28 Dec 2026, 14:41, will no longer count as paid.",
    );
    expect(html).toContain("The lead stays in its stage");
    expect(html).toContain("Reason for removing it");
    // Nothing is said to be missing before the first try.
    expect(html).not.toContain('role="alert"');
    expect(html).not.toContain("Which deposit");
  });

  it("asks which one when the lead has several, a reservation email's among them", () => {
    const { method: _none, recordedByName: _nobody, ...emailed } = typed;
    const html = draw([{ ...emailed, id: 9 }, typed]);
    expect(html.match(/<option/g)).toHaveLength(2);
    expect(html).toContain(
      "<strong>£99 by reservation email</strong> on 28 Dec 2026, 14:41, will",
    );
  });
});
