import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * ADR-128: the Customers list. Runs as the local-only accounts made by
 * `node e2e/support/seed-e2e-user.mjs` (Sales Manager) and `seed-e2e-exec.mjs` (Sales Executive).
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

async function signIn(page: Page, username: string) {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill(username);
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

test("a sales manager lists customers, filters by source and opens one", async ({ page }) => {
  await signIn(page, "e2e.sales");
  const run = Date.now().toString().slice(-6);

  // A customer of our own, so the list has a known row.
  await page.goto("/crm/leads/new");
  await page.getByLabel("First name").fill("Dana");
  await page.getByLabel("Last name").fill(`List${run}`);
  await page.getByLabel("Email").fill(`dana.${run}@example.com`);
  await page.getByLabel("Vehicle registration").fill("TY14MAZ");
  await page.getByLabel("Source", { exact: true }).selectOption("CARGURUS");
  await page.getByRole("button", { name: "Save enquiry" }).click();
  await expect(page.getByRole("heading", { name: `Dana List${run}`, level: 1 })).toBeVisible();

  await page.getByRole("link", { name: "Customers", exact: true }).click();
  await expect(page).toHaveURL(/\/crm\/customers$/);
  await expect(page.getByRole("heading", { name: "Customers", level: 1 })).toBeVisible();
  await expectNoAxeViolations(page);
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/customers-list.png`, fullPage: false });

  await page.getByLabel("Lead source").selectOption("CARGURUS");
  await expect(page).toHaveURL(/source=CARGURUS/);
  await page.getByLabel("Search").fill(`List${run}`);
  await page.getByRole("button", { name: "Search", exact: true }).click();
  const row = page.getByRole("row", { name: new RegExp(`Dana List${run}`) });
  await expect(row).toBeVisible();
  await expect(row.getByText("TY14 MAZ")).toBeVisible();
  await expect(row.getByText(`dana.${run}@example.com`)).toBeVisible();
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/customers-filtered.png`, fullPage: false });

  // The customer page: the lead, its stage and who has it, and the documents section.
  await row.getByRole("link", { name: `Dana List${run}` }).click();
  await expect(page.getByRole("heading", { name: `Dana List${run}`, level: 1 })).toBeVisible();
  await expect(page.getByRole("columnheader", { name: "Assigned to" })).toBeVisible();
  await expect(page.getByRole("cell", { name: "E2E Sales" })).toBeVisible();
  await expectNoAxeViolations(page);
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/customer-overview.png`, fullPage: true });
});

test("a sales executive has no Customers menu and the page is refused", async ({ page }) => {
  await signIn(page, "e2e.exec");
  await expect(page.getByRole("link", { name: "Leads", exact: true })).toBeVisible();
  await expect(page.getByRole("link", { name: "Customers", exact: true })).toHaveCount(0);
  await page.goto("/crm/customers");
  await expect(page.getByRole("heading", { name: "Customers", level: 1 })).toHaveCount(0);
});
