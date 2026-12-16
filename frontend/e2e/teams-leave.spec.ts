import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * Teams and leave (ADR-110) as the local Sales Manager. Leaves nothing behind: it books its own
 * leave a year ahead and cancels it, and only opens the Teams and Staff leave pages.
 */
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

test("a sales manager reaches Teams and Staff leave, and books and cancels their own leave", async ({ page }) => {
  await signIn(page);

  await page.getByRole("link", { name: "Teams" }).click();
  await expect(page.getByRole("heading", { name: "Teams", level: 1 })).toBeVisible();
  await expect(page.getByLabel("Team name")).toBeVisible();
  await expectNoAxeViolations(page);

  await page.getByRole("link", { name: "Staff leave" }).click();
  await expect(page.getByRole("heading", { name: "Staff leave", level: 1 })).toBeVisible();
  await expect(page.getByLabel("Sales executive")).toBeVisible();
  await expectNoAxeViolations(page);

  await page.getByRole("link", { name: "My profile" }).click();
  const card = page.locator("section", { has: page.getByRole("heading", { name: "On leave" }) });
  await card.getByRole("button", { name: "On leave" }).click();
  await card.getByLabel("Date range").check();
  const year = new Date().getFullYear() + 1;
  await card.getByLabel("First day").fill(`${year}-03-02`);
  await card.getByLabel("Last day").fill(`${year}-03-04`);
  await card.getByRole("button", { name: "Add leave" }).click();
  const row = card.getByRole("row", { name: new RegExp(`2 Mar ${year}`) });
  await expect(row).toBeVisible();
  await expect(row.getByRole("cell", { name: "3", exact: true })).toBeVisible();
  await expectNoAxeViolations(page);

  page.once("dialog", (d) => void d.accept());
  await row.getByRole("button", { name: "Cancel leave" }).click();
  await expect(row).toHaveCount(0);
});
