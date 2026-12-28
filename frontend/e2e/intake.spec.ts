import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

const USERNAME = process.env.E2E_SALES_USERNAME ?? "e2e.sales";
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";

async function signIn(page: Page) {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill(USERNAME);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
}

async function expectNoAxeViolations(page: Page) {
  const result = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(
    result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`),
  ).toEqual([]);
}

/**
 * Email review (ADR-109) as a Sales Manager: the page is reachable from Lead emails, 30 rows to a
 * page, and an email opens inside its row with the review actions. Read-only on real data: it
 * neither adds a lead nor deletes anything.
 */
test("a sales manager reviews lead emails: paged, compact, opening inside the row", async ({ page }) => {
  await signIn(page);
  await page.getByRole("link", { name: "Lead emails" }).click();
  await expect(page.getByRole("heading", { name: "Email intake", level: 1 })).toBeVisible();
  // The mailbox card is for integrations.view only.
  await expect(page.getByRole("heading", { name: "Microsoft 365 mailbox" })).toHaveCount(0);

  const rows = page.locator(".intake-table > tbody > tr");
  await expect(rows.first().or(page.getByText("No emails received"))).toBeVisible();
  const count = await rows.count();
  test.skip(count === 0, "no received emails on this database");
  expect(count).toBeLessThanOrEqual(30);

  // Lead emails holds no email in review; those have their own tab (INT-R-51).
  await expect(rows.locator(".badge", { hasText: /^(Review|Duplicate)$/ })).toHaveCount(0);
  await page.getByRole("button", { name: "Review emails" }).click();
  await expect(page).toHaveURL(/tab=review/);
  await expect(rows.first().or(page.getByText("Nothing to review"))).toBeVisible();
  const first = page.locator(".intake-table > tbody > tr").first();
  if ((await first.count()) > 0) {
    await first.getByRole("button", { name: "Details" }).click();
    const opened = page.locator(".intake-open-row");
    await expect(opened).toBeVisible();
    await expect(opened.getByRole("button", { name: "Add as lead" })).toBeVisible();
    await expect(opened.getByRole("button", { name: "Delete" })).toBeVisible();
    await opened.getByRole("button", { name: "Add as lead" }).click();
    const dialog = page.getByRole("dialog", { name: "Add as lead" });
    await expect(dialog.getByLabel("Lead source")).toBeVisible();
    await expectNoAxeViolations(page);
    await dialog.getByRole("button", { name: "Cancel" }).click();
    await first.getByRole("button", { name: "Close" }).click();
    await expect(opened).toHaveCount(0);
  }
  await expectNoAxeViolations(page);
});
