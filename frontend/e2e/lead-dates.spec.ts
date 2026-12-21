import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * Client 21 Dec: quick links beside "unassigned" (won, lost, received today) open the list filtered
 * to them, and both the list and the board find leads by the day they arrived or a range of days.
 * Runs as the local-only user made by `node e2e/support/seed-e2e-user.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

async function expectNoAxeViolations(page: Page) {
  const result = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => `${n.target} ${n.failureSummary}`).join(" | ")}`)).toEqual([]);
}

/** Today in London as yyyy-mm-dd, as the date inputs take it. */
function londonToday(): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Europe/London" }).format(new Date());
}

test("quick links open the filtered list, and leads are found by the day they arrived", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.sales");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);

  // A lead that arrives today, so "received today" and the date searches have one to find.
  await page.goto("/crm/leads/new");
  const name = `Dated${Date.now().toString().slice(-6)}`;
  await page.getByLabel("First name").fill(name);
  await page.getByLabel("Phone").fill(`07700 8${name.slice(-5)}`);
  await page.getByLabel("Source", { exact: true }).selectOption("WEBSITE");
  await page.getByRole("button", { name: "Save enquiry" }).click();
  await expect(page.getByRole("heading", { name, level: 1 })).toBeVisible();

  // The board: the links beside the counts, and the date filter.
  await page.goto("/crm/leads/board");
  const counts = page.locator(".page-subtitle");
  await expect(counts.getByRole("link", { name: /^\d+ won$/ })).toBeVisible();
  await expect(counts.getByRole("link", { name: /^\d+ lost$/ })).toBeVisible();
  await expect(counts.getByRole("link", { name: /^\d+ received today$/ })).toBeVisible();
  await page.getByLabel("Received").selectOption("day");
  await page.getByLabel("Date", { exact: true }).fill(londonToday());
  await expect(page.locator("li.board-card").filter({ hasText: name })).toBeVisible();
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/board-dates.png`, clip: { x: 228, y: 120, width: 1052, height: 420 } });
  await expectNoAxeViolations(page);
  await page.getByLabel("Date", { exact: true }).fill("2020-01-01");
  await expect(page.locator("li.board-card").filter({ hasText: name })).toHaveCount(0);

  // Lost opens the list filtered to lost leads.
  await counts.getByRole("link", { name: /^\d+ lost$/ }).click();
  await expect(page).toHaveURL(/\/crm\/leads\?status=lost/);
  await expect(page.getByLabel("Status")).toHaveValue("lost");
  await expect(page.getByRole("row").filter({ hasText: name })).toHaveCount(0);

  // Received today lists the new lead; a range that ends yesterday does not.
  await page.goto("/crm/leads");
  await page.locator(".page-subtitle").getByRole("link", { name: /^\d+ received today$/ }).click();
  await expect(page).toHaveURL(/received=today/);
  await expect(page.getByRole("row").filter({ hasText: name })).toBeVisible();
  await page.getByLabel("Received").selectOption("range");
  await page.getByLabel("From", { exact: true }).fill("2020-01-01");
  await page.getByLabel("To", { exact: true }).fill("2020-12-31");
  await expect(page.getByRole("row").filter({ hasText: name })).toHaveCount(0);
  await page.getByLabel("To", { exact: true }).fill(londonToday());
  await expect(page.getByRole("row").filter({ hasText: name })).toBeVisible();
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/list-dates.png`, clip: { x: 228, y: 0, width: 1052, height: 420 } });
  await expectNoAxeViolations(page);
});
