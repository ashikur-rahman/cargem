import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router-dom";
import { describe, expect, it } from "vitest";
import type { IngestionItem, MailboxStatus } from "@/features/integrations/types";
import { P, SessionContext, type Session } from "@/lib/permissions";
import EmailIntakePage from "./EmailIntakePage";

const mailbox: MailboxStatus = {
  connected: true,
  enabled: true,
  missingSettings: [],
  mailbox: "sales@example.test",
  folder: "inbox",
  checkEveryMinutes: 10,
  lastCheck: { listed: 4, added: 2, alreadyHeld: 1, tooLarge: 0, putAside: 1 },
  manualUploadEnabled: false,
};

/** The page as the server's answers would draw it, for somebody who may see the mailbox. */
function draw(status: MailboxStatus, items: IngestionItem[] = []): string {
  const client = new QueryClient();
  client.setQueryData(["integrations", "email", "mailbox"], status);
  client.setQueryData(["integrations", "email", "", 0, "lead"], {
    mockEnabled: false,
    items,
    total: items.length,
    page: 0,
    pageSize: 30,
  });
  const session = {
    roles: [],
    permissions: new Set<string>([P.integrationsView, P.crmAssignLead]),
  } as unknown as Session;
  return renderToStaticMarkup(
    <SessionContext.Provider value={session}>
      <QueryClientProvider client={client}>
        <MemoryRouter>
          <EmailIntakePage />
        </MemoryRouter>
      </QueryClientProvider>
    </SessionContext.Provider>,
  );
}

describe("Email intake, when an email could not be stored (INT-R-53)", () => {
  it("counts the emails put aside in the last check, and only when there are any", () => {
    expect(draw(mailbox)).toContain("2 new, 1 already here, 1 put aside");
    const none = { ...mailbox, lastCheck: { ...mailbox.lastCheck, putAside: 0 } };
    expect(draw(none)).toContain("2 new, 1 already here<");
  });

  it("says that one waits for the next check", () => {
    const waits = "1 email could not be stored yet; Cargem tries again at each check";
    expect(draw({ ...mailbox, lastError: waits })).toContain(waits);
  });

  it("tells staff in plain words why a put-aside email failed and where it still is", () => {
    const html = draw(mailbox, [
      {
        id: 7,
        state: "FAILED",
        reason: "COULD_NOT_PROCESS",
        receivedAt: "2026-12-31T09:00:00Z",
        replayed: false,
      },
    ]);
    expect(html).toContain("after three tries; it is still in the mailbox");
    expect(html).not.toContain("COULD_NOT_PROCESS");
  });
});
