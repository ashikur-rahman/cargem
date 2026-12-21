import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * ADR-134 (client 21 Dec): a sales executive adds a second registration to an open lead, makes it
 * primary, and chooses the primary source. Local-only account from `seed-e2e-exec.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

test("a sales executive adds a registration and chooses the primary registration and source", async ({
  page,
}) => {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.exec");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
  const run = Date.now().toString().slice(-6);

  const enquire = async (source: string) => {
    await page.goto("/crm/leads/new");
    await page.getByLabel("First name").fill("Tash");
    await page.getByLabel("Last name").fill(`Reg${run}`);
    await page.getByLabel("Email").fill(`tash.${run}@example.com`);
    await page.getByLabel("Vehicle registration").fill("BW69JGX");
    await page.getByLabel("Source", { exact: true }).selectOption(source);
    await page.getByRole("button", { name: "Save enquiry" }).click();
    await expect(page.getByRole("heading", { name: `Tash Reg${run}`, level: 1 })).toBeVisible();
  };
  await enquire("CARWOW");
  // The same customer and car from another source joins the same lead as a second source.
  await enquire("AUTOTRADER");

  await page.getByRole("button", { name: "Registrations and sources" }).click();
  const dialog = page.getByRole("dialog", { name: "Registrations and sources" });
  await dialog.getByLabel("Add a registration").fill("LY19GZN");
  await dialog.getByRole("button", { name: "Add", exact: true }).click();
  await expect(dialog.getByRole("radio", { name: /LY19GZN/ })).toBeChecked();
  await dialog.getByRole("radio", { name: /AUTOTRADER/ }).check();
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/lead-registrations-dialog.png` });
  const axe = await new AxeBuilder({ page }).include("dialog").withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(axe.violations.map((v) => v.id)).toEqual([]);
  await dialog.getByRole("button", { name: "Save primary" }).click();
  await expect(dialog).toHaveCount(0);

  const tags = page.getByLabel("Registrations and sources", { exact: true });
  await expect(tags.locator(".reg-plate-primary")).toHaveText("LY19GZN");
  await expect(tags.locator(".source-tag-primary")).toHaveText("AUTOTRADER");
  await expect(page.getByText("Registration as received").locator("..")).toContainText("BW69JGX");
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/lead-registrations-page.png` });
});
