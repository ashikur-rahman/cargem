import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";
import { customer, enquiries, markLost, saveNote } from "./support/lead-page";
import { totp } from "./support/totp";

/**
 * ADR-135 rule 3 (client 21 Dec): after a lead is lost, the customer's next enquiry is a new lead on
 * the same profile, its own source and registration primary, and the sales executive working it
 * reads the earlier enquiry: its messages, status changes and sources. Local-only account from
 * `seed-e2e-exec.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

test("after a lost lead the next enquiry is a new lead that shows the earlier one", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.exec");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
  const run = Date.now().toString().slice(-6);

  const enquire = async (source: string, vrm: string) => {
    await page.goto("/crm/leads/new");
    await page.getByLabel("First name").fill("Robin");
    await page.getByLabel("Last name").fill(`Again${run}`);
    await page.getByLabel("Email").fill(`robin.${run}@example.com`);
    await page.getByLabel("Vehicle registration").fill(vrm);
    await page.getByLabel("Source", { exact: true }).selectOption(source);
    await page.getByRole("button", { name: "Save enquiry" }).click();
    await expect(page.getByRole("heading", { name: `Robin Again${run}`, level: 1 })).toBeVisible();
  };

  await enquire("CARGURUS", "FX22CGW");
  const first = page.url().split("?")[0];
  await expect(page.getByRole("region", { name: "Other enquiries" }).getByText("None")).toBeVisible();
  await saveNote(page, `Wants a finance quote ${run}`);
  await markLost(page);

  // Rule 3: the same customer, the same car, another source: a new lead this time.
  await enquire("AUTOTRADER", "FX22CGW");
  expect(page.url().split("?")[0]).not.toBe(first);
  await expect(page.getByText("New lead created.")).toBeVisible();
  await expect(enquiries(page).locator(".reg-plate-primary")).toHaveText("FX22CGW");
  await expect(customer(page)).toContainText("Source: AUTOTRADER");
  await expect(customer(page)).not.toContainText("CARGURUS");

  const rows = page
    .getByRole("region", { name: "Other enquiries" })
    .getByRole("list", { name: "Earlier enquiries, newest first" })
    .getByRole("button");
  await expect(rows).toHaveCount(1);
  await expect(rows).toContainText(/Lost/);
  await rows.click();
  const earlier = page.getByRole("dialog", { name: /^Enquiry of / });
  await expect(earlier).toContainText("CARGURUS");
  await expect(earlier).toContainText(`Wants a finance quote ${run}`);
  await expect(earlier).toContainText("Status changes");
  await expect(earlier.locator("li", { hasText: "New Lead to Lost: " })).toHaveCount(1);
  await expect(earlier.getByRole("link", { name: "Open this lead" })).toBeVisible();
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/lead-flow-previous.png`, fullPage: true });
  const axe = await new AxeBuilder({ page })
    .include("dialog[open]")
    .withTags(["wcag2a", "wcag2aa"])
    .analyze();
  expect(axe.violations.map((v) => v.id)).toEqual([]);
});
