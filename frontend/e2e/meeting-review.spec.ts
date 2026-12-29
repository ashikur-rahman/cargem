import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { execFileSync } from "node:child_process";
import { totp } from "./support/totp";

/**
 * Management meeting 2026-12-17: the dashboard, the collapsible sidebar, the 48-hour review
 * (ADR-118) and the customer's profile origin and assignment history (ADR-116, ADR-117). Runs as the
 * local-only Sales Manager made by `node e2e/support/seed-e2e-user.mjs`. It ages one test lead in the
 * database, so it runs only when E2E_PG_CONTAINER and E2E_PG_DB name the one its server uses.
 */
const USERNAME = process.env.E2E_SALES_USERNAME ?? "e2e.sales";
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;
const CONTAINER = process.env.E2E_PG_CONTAINER;
const DB = process.env.E2E_PG_DB;

async function shot(page: Page, name: string) {
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/${name}.png`, fullPage: true });
}

async function expectNoAxeViolations(page: Page) {
  const result = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(
    result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`),
  ).toEqual([]);
}

/** Moves the lead's assignment 49 hours into the past, in the named local container only. */
function ageLead(publicId: string) {
  if (!CONTAINER || !DB) throw new Error("no database named");
  if (!/^[0-9a-f-]{36}$/.test(publicId)) throw new Error("unexpected lead id");
  execFileSync("docker", [
    "exec",
    CONTAINER,
    "psql",
    "-U",
    "cargem",
    "-d",
    DB,
    "-c",
    `UPDATE lead_assignments SET assigned_at = now() - interval '49 hours'
       WHERE lead_id = (SELECT id FROM leads WHERE public_id = '${publicId}')`,
  ]);
}

test("dashboard, sidebar, 48-hour review and the customer's assignment history", async ({ page }) => {
  test.skip(!CONTAINER || !DB, "set E2E_PG_CONTAINER and E2E_PG_DB to the database this server uses");
  await page.goto("/login");
  await page.getByLabel("Username or email").fill(USERNAME);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
  const run = Date.now().toString().slice(-6);

  // Dashboard: real figures, team view for someone who assigns leads.
  await expect(page.getByText("Team view")).toBeVisible();
  await expect(page.getByRole("heading", { name: "Pipeline by stage" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Open leads by salesperson" })).toBeVisible();
  await expectNoAxeViolations(page);
  await shot(page, "1-dashboard");

  // Sidebar collapses to icons and keeps each link's name.
  await page.getByRole("button", { name: "Collapse sidebar" }).click();
  await expect(page.getByRole("link", { name: "Leads", exact: true })).toBeVisible();
  await shot(page, "2-sidebar-collapsed");
  await page.getByRole("button", { name: "Expand sidebar" }).click();

  // A new enquiry: its first assignment is recorded with role and site.
  await page.goto("/crm/leads/new");
  await page.getByLabel("First name").fill(`Review${run}`);
  await page.getByLabel("Phone").fill(`07700 8${run}`);
  await page.getByLabel("Source", { exact: true }).selectOption("AUTOTRADER");
  await page.getByRole("button", { name: "Save enquiry" }).click();
  await expect(page.getByRole("heading", { name: `Review${run}`, level: 1 })).toBeVisible();
  // The lead history opens in a dialog from the Customer profile card (client 18 Dec).
  await page.getByRole("button", { name: "Show history" }).click();
  const leadHistory = page.getByRole("dialog", { name: "History" });
  await expect(leadHistory.getByText(/who took the enquiry/).first()).toBeVisible();
  await expect(leadHistory.getByText(/\(Sales Manager\) · at Rainham/).first()).toBeVisible();
  // ADR-151: every step names who did it.
  for (const step of await leadHistory.locator("li.htl-item").all()) await expect(step).toContainText(/by \S/);
  await leadHistory.getByRole("button", { name: "Close" }).click();
  const leadId = /\/crm\/leads\/([0-9a-f-]{36})/.exec(page.url())?.[1] ?? "";

  // Held 49 hours with no reservation: it appears for review on My day.
  ageLead(leadId);
  await page.goto("/crm/my-day");
  const review = page.getByRole("region", { name: "48-hour review" });
  const row = review.getByRole("row").filter({ hasText: `Review${run}` });
  await expect(row).toBeVisible();
  await expectNoAxeViolations(page);
  await shot(page, "3-my-day-review");
  // The warning itself is in the bell beside the title (client 22 Dec).
  await page.getByRole("main").getByRole("button", { name: /^My day alerts/ }).click();
  await expect(page.getByText(/passed 48 hours without a reservation or deposit/)).toBeVisible();
  await page.keyboard.press("Escape");
  await row.getByRole("button", { name: "Reviewed" }).click();
  await expect(row).toHaveCount(0);

  // The customer page: where the profile began, and every hand-off.
  await page.goto(`/crm/leads/${leadId}`);
  await page.getByRole("link", { name: "Open customer" }).click();
  await expect(page.getByRole("heading", { name: "Profile" })).toBeVisible();
  await expect(page.getByRole("region", { name: "Profile" }).getByText("Rainham").first()).toBeVisible();
  const history = page.getByRole("region", { name: "Assignment history" });
  await expect(history.getByText(/who took the enquiry/)).toBeVisible();
  await expectNoAxeViolations(page);
  await shot(page, "4-customer-history");
});
