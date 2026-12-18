import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * Customer documents, Phase 1 (ADR-121): the template catalogue and the live preview with the
 * fields a salesperson completes. Runs as the local-only Sales Manager made by
 * `node e2e/support/seed-e2e-user.mjs`, who reads templates but cannot edit them.
 */
const USERNAME = process.env.E2E_SALES_USERNAME ?? "e2e.sales";
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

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

test("read the template catalogue and complete the Finance Approved fields in the preview", async ({ page }) => {
  await signIn(page);
  await page.getByRole("link", { name: "Document templates" }).click();
  await expect(page.getByRole("heading", { name: "Document templates" })).toBeVisible();
  await expect(page.getByRole("link", { name: "Initial Document Disclosure" })).toBeVisible();
  await expect(page.getByText("Not available yet")).toBeVisible();
  await expectNoAxeViolations(page);
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/templates-list.png`, fullPage: true });

  await page.getByRole("link", { name: "Finance Approved" }).click();
  await expect(page.getByText("Dynamic fields: the salesperson must complete")).toBeVisible();
  await expect(page.getByText(/3 fields still to complete/)).toBeVisible();
  // A Sales Manager reads; saving is for template managers only.
  await expect(page.getByRole("button", { name: /Save as version/ })).toHaveCount(0);

  await page.getByLabel("Monthly payment (£)").fill("122");
  await page.getByLabel("Finance term (months)").fill("48");
  await page.getByLabel("APR (%)").fill("0.9");
  await expect(page.getByText("Required fields completed")).toBeVisible();
  const paper = page.locator(".doc-paper");
  await expect(paper).toContainText("Monthly payment: £122.00");
  await expect(paper).toContainText("Finance term: 48 months");
  await expect(paper).toContainText("APR: 0.9%");
  await expectNoAxeViolations(page);
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/finance-approved-preview.png`, fullPage: true });

  await page.getByLabel("Finance term (months)").fill("500");
  await expect(page.getByText("The largest allowed is 120.")).toBeVisible();

  await page.getByRole("link", { name: "← Document templates" }).click();
  await page.getByRole("link", { name: "Initial Document Disclosure" }).click();
  // The wording is the dealership's own and changes; the preview only has to show it.
  await expect(page.locator(".doc-paper")).toContainText(/Disclosure/);
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/idd-template.png`, fullPage: true });
});
