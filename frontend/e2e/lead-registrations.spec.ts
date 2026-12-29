import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";
import { customer, enquiries } from "./support/lead-page";
import { totp } from "./support/totp";

/**
 * ADR-134, ADR-135 (client 21 Dec): a known customer's enquiry about another car, from another
 * source, goes onto their open lead; the first registration and source stay primary. A sales
 * executive makes the other registration primary; the source cannot be chosen. Local-only account
 * from `seed-e2e-exec.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

test("another car from another source joins the open lead; the registration can be made primary, the source cannot", async ({
  page,
}) => {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.exec");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
  const run = Date.now().toString().slice(-6);

  const enquire = async (source: string, vrm: string) => {
    await page.goto("/crm/leads/new");
    await page.getByLabel("First name").fill("Tash");
    await page.getByLabel("Last name").fill(`Reg${run}`);
    await page.getByLabel("Email").fill(`tash.${run}@example.com`);
    await page.getByLabel("Vehicle registration").fill(vrm);
    await page.getByLabel("Source", { exact: true }).selectOption(source);
    await page.getByRole("button", { name: "Save enquiry" }).click();
    await expect(page.getByRole("heading", { name: `Tash Reg${run}`, level: 1 })).toBeVisible();
  };
  await enquire("CARWOW", "BW69JGX");
  const first = page.url().split("?")[0];
  // Rule 2: the same customer, another car, another source: the same lead, no second one.
  await enquire("AUTOTRADER", "LY19GZN");
  expect(page.url().split("?")[0]).toBe(first);
  await expect(page.getByText("This customer already has this open lead")).toBeVisible();

  const cars = enquiries(page);
  const primarySource = customer(page).locator(".source-tag-primary");
  await expect(cars.locator(".reg-plate-primary")).toHaveText("BW69JGX");
  await expect(cars.getByRole("list", { name: "Other cars" })).toContainText("LY19GZN");
  await expect(primarySource).toHaveText("Source: CARWOW");
  await expect(customer(page)).toContainText("AUTOTRADER");
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/lead-flow-attached.png` });

  // 2a: the other registration can be made primary; there is no source to choose.
  await page.getByRole("button", { name: "Registrations", exact: true }).click();
  const dialog = page.getByRole("dialog", { name: "Registrations" });
  await expect(dialog.getByRole("radio", { name: /BW69JGX/ })).toBeChecked();
  await expect(dialog.getByRole("radio", { name: /AUTOTRADER|CARWOW/ })).toHaveCount(0);
  await dialog.getByRole("radio", { name: /LY19GZN/ }).check();
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/lead-flow-registrations.png` });
  const axe = await new AxeBuilder({ page }).include("dialog").withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(axe.violations.map((v) => v.id)).toEqual([]);
  await dialog.getByRole("button", { name: "Save primary" }).click();
  await expect(dialog).toHaveCount(0);

  await expect(cars.locator(".reg-plate-primary")).toHaveText("LY19GZN");
  await expect(primarySource).toHaveText("Source: CARWOW");
  await page.getByText("Lead details").click();
  const received = page.getByText("Registration as received");
  await expect(received).toBeVisible();
  await expect(received.locator("..")).toContainText("BW69JGX");
});
