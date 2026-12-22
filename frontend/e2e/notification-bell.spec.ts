import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * Client 22 Dec: reminders are a bell beside the user's name, with the unread count, instead of
 * banners above every page. Opening it lists them; Escape or a click outside closes it. My day
 * has its own bell for its warnings.
 * Runs as the local-only user made by `node e2e/support/seed-e2e-user.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";

async function expectNoAxeViolations(page: Page) {
  const result = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => `${n.target} ${n.failureSummary}`).join(" | ")}`)).toEqual([]);
}

test("the bell lists reminders and closes with Escape or a click outside", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.sales");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);

  // The dashboard: the lead warnings in a bell beside the greeting, not a box (client 22 Dec).
  await expect(page.getByText(/lead sources? (has|have) gone quiet/)).toHaveCount(0);
  await page.getByRole("button", { name: /^Dashboard alerts(, \d+ unread)?$/ }).click();
  const dashPanel = page.getByRole("region", { name: "Dashboard alerts" });
  await expect(dashPanel).toBeVisible();
  await expectNoAxeViolations(page);
  await page.keyboard.press("Escape");
  await expect(dashPanel).toHaveCount(0);

  // No reminder banners above the page any more.
  await expect(page.locator(".reminder-banner:not(.arrival-banner)")).toHaveCount(0);
  const bell = page.getByRole("button", { name: /^Notifications(, \d+ unread)?$/ });
  await expect(bell).toBeVisible();
  await expect(bell).toHaveAttribute("aria-expanded", "false");

  await bell.click();
  const panel = page.getByRole("region", { name: "Notifications" });
  await expect(panel).toBeVisible();
  await expect(bell).toHaveAttribute("aria-expanded", "true");
  await expect(panel.getByRole("link", { name: "Open My day" })).toBeVisible();
  await expectNoAxeViolations(page);

  // Mark all as read, when there is something unread, clears the count.
  const all = panel.getByRole("button", { name: "Mark all as read" });
  if (await all.isVisible()) {
    await all.click();
    await expect(page.getByRole("button", { name: "Notifications" })).toBeVisible();
  }

  await page.keyboard.press("Escape");
  await expect(panel).toHaveCount(0);
  await expect(bell).toBeFocused();

  await bell.click();
  await expect(panel).toBeVisible();
  await page.getByRole("heading", { level: 1 }).click();
  await expect(panel).toHaveCount(0);

  // My day: the quiet-source and 48-hour warnings sit in a bell beside the title (client 22 Dec).
  await page.getByRole("navigation", { name: "Main" }).getByRole("link", { name: "My day" }).click();
  await expect(page.getByRole("heading", { name: "My day", level: 1 })).toBeVisible();
  await expect(page.getByText(/passed 48 hours without a reservation/)).toHaveCount(0);
  const dayBell = page.getByRole("button", { name: /^My day alerts(, \d+ unread)?$/ });
  await dayBell.click();
  const dayPanel = page.getByRole("region", { name: "My day alerts" });
  await expect(dayPanel).toBeVisible();
  await expectNoAxeViolations(page);
  await page.keyboard.press("Escape");
  await expect(dayPanel).toHaveCount(0);
});
