import type { ReactElement } from "react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router-dom";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import AppShell from "./AppShell";
import TabBar from "./TabBar";
import { P, SessionContext, type Session } from "@/lib/permissions";

function render(permissions: string[], page: ReactElement = <AppShell />) {
  const session: Session = {
    user: {
      username: "test",
      email: null,
      firstName: "Ada",
      lastName: "Lovelace",
      status: "ACTIVE",
      mustChangePassword: false,
    } as Session["user"],
    roles: [],
    permissions: new Set(permissions),
  };
  return renderToStaticMarkup(
    <QueryClientProvider client={new QueryClient()}>
      <SessionContext.Provider value={session}>
        <MemoryRouter initialEntries={["/crm/leads"]}>
          {page}
        </MemoryRouter>
      </SessionContext.Provider>
    </QueryClientProvider>,
  );
}

/** Visible labels of the sidebar links, in document order. */
function navLabels(html: string): string[] {
  return [...html.matchAll(/<span class="nav-label">([^<]+)<\/span>/g)].map((m) => m[1]);
}

// React Router's links warn that useLayoutEffect is a no-op in a server render; that is expected here.
const consoleError = console.error.bind(console);
beforeEach(() => {
  vi.spyOn(console, "error").mockImplementation((msg: unknown, ...rest: unknown[]) => {
    if (typeof msg === "string" && msg.includes("useLayoutEffect does nothing on the server")) return;
    consoleError(msg, ...rest);
  });
});

afterEach(() => {
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe("AppShell sidebar", () => {
  it("keeps every permitted item, in order, each with a text label and a decorative icon", () => {
    const html = render([
      P.crmViewLead,
      P.crmManageActivity,
      P.crmAssignLead,
      P.reportsView,
      P.usersView,
      P.rolesView,
      P.integrationsView,
    ]);
    expect(navLabels(html)).toEqual([
      "Dashboard",
      "My day",
      "Leads",
      "Inbox",
      "Sales performance",
      "Administration",
      "Lead assignment",
      "Teams",
      "Staff leave",
      "Users",
      "Roles",
      "Email intake",
      "Lead API gateway",
      "WhatsApp",
    ]);
    expect(html).not.toContain(">Lead emails<");
    expect(html).toMatch(/<svg[^>]*aria-hidden="true"/);
  });

  it("shows only what the permissions allow", () => {
    const html = render([]);
    expect(navLabels(html)).toEqual(["Dashboard"]);
  });

  it("restores the collapsed preference with a labelled toggle and tooltips", () => {
    vi.stubGlobal("window", {
      localStorage: { getItem: () => "true", setItem: () => {} },
    });
    const html = render([P.crmViewLead]);
    expect(html).toContain('class="shell is-collapsed"');
    expect(html).toContain('aria-expanded="false"');
    expect(html).toContain('aria-label="Expand sidebar"');
    // Collapsed links keep their label in the accessibility tree and gain a tooltip.
    expect(html).toMatch(/title="Leads"[^>]*>.*<span class="nav-label">Leads<\/span>/);
  });
});

describe("TabBar on a phone", () => {
  /** The phone's tabs for these permissions, rendered on the lead list. */
  function tabs(permissions: string[]): string[] {
    return [...render(permissions, <TabBar />).matchAll(/<span>([^<]+)<\/span>/g)].map((m) => m[1] ?? "");
  }

  it("shows the four daily pages and More", () => {
    expect(tabs([P.crmViewLead, P.crmManageActivity, P.diaryUse, P.chatUse])).toEqual([
      "My day",
      "Leads",
      "Diary",
      "Messages",
      "More",
    ]);
  });

  it("leaves out a tab the person may not open", () => {
    expect(tabs([P.chatUse])).not.toContain("Leads");
    expect(tabs([P.chatUse])).toContain("More");
  });
});
