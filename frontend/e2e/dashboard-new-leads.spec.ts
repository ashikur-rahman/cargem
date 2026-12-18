import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * Client 2026-12-18: "New leads today" counts customers, not enquiries. Runs as the local-only
 * Sales Manager made by `node e2e/support/seed-e2e-user.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";

async function newLeadsToday(page: Page): Promise<number> {
  await page.goto("/dashboard");
  const value = page
    .locator(".kpi-card", { hasText: "New leads today" })
    .locator(".kpi-value");
  await expect(value).toHaveText(/^\d+$/);
  // Let the animated counter settle.
  await page.waitForTimeout(1500);
  return Number(await value.textContent());
}

async function enquire(page: Page, run: string, vrm: string) {
  await page.goto("/crm/leads/new");
  await page.getByLabel("First name").fill("Robin");
  await page.getByLabel("Last name").fill(`Twice${run}`);
  await page.getByLabel("Email").fill(`robin.${run}@example.com`);
  await page.getByLabel("Vehicle registration").fill(vrm);
  await page.getByLabel("Source", { exact: true }).selectOption("WEBSITE");
  await page.getByRole("button", { name: "Save enquiry" }).click();
  await expect(page.getByRole("heading", { name: `Robin Twice${run}`, level: 1 })).toBeVisible();
}

test("one customer asking about two cars counts once in New leads today", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.sales");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);

  const run = Date.now().toString().slice(-6);
  const before = await newLeadsToday(page);
  await enquire(page, run, "AB12CDE");
  await enquire(page, run, "XY34ZZZ");
  expect(await newLeadsToday(page)).toBe(before + 1);
});
