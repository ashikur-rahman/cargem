import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { markLost, salesperson, stageMenu } from "./support/lead-page";
import { totp } from "./support/totp";

/**
 * ADR-115: what a Sales Executive does on a lead page. Runs as the local-only account made by
 * `node e2e/support/seed-e2e-exec.mjs`; its test password and authenticator secret are in that file.
 */
const USERNAME = process.env.E2E_EXEC_USERNAME ?? "e2e.exec";
const PASSWORD = process.env.E2E_EXEC_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_EXEC_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

async function shot(page: Page, name: string) {
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/${name}.png`, fullPage: true });
}

async function expectNoAxeViolations(page: Page) {
  const result = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(
    result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`),
  ).toEqual([]);
}

test("a sales executive adds a customer to a lead, fills in only the blanks and marks it lost", async ({
  page,
}) => {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill(USERNAME);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
  const run = Date.now().toString().slice(-6);

  // An enquiry with a name only, like the Conor lead: no phone or email, so no customer.
  await page.goto("/crm/leads/new");
  await page.getByLabel("First name").fill(`Conor${run}`);
  await page.getByLabel("Vehicle registration").fill("YC71EVM");
  await page.getByLabel("Source", { exact: true }).selectOption("AUTOTRADER");
  await page.getByRole("button", { name: "Save enquiry" }).click();
  await expect(page.getByRole("heading", { name: `Conor${run}`, level: 1 })).toBeVisible();

  // A sales executive moves the lead and marks it lost from the stage's menu; the salesperson is a
  // name, not a menu, and hiding from the board is not offered.
  const menu = await stageMenu(page);
  await expect(menu.getByRole("button", { name: "Commu. Started" })).toBeVisible();
  await expect(menu.getByRole("button", { name: "Mark lost" })).toBeVisible();
  await expect(menu.getByRole("button", { name: "Hide from board" })).toHaveCount(0);
  await shot(page, "1-lead-page-actions");
  await page.keyboard.press("Escape");
  await expect(menu).toHaveCount(0);
  await expect(salesperson(page, "E2E Executive")).toBeVisible();
  await expect(page.getByRole("button", { name: /^Salesperson/ })).toHaveCount(0);

  // Add customer details: a mobile gives the lead its customer.
  await page.getByRole("button", { name: "Add customer details" }).click();
  const add = page.getByRole("dialog", { name: "Add customer details" });
  await expect(add.getByLabel("First name")).toHaveValue(`Conor${run}`);
  await add.getByLabel("Mobile").fill(`07700 9${run}`);
  await expectNoAxeViolations(page);
  await shot(page, "2-add-customer-dialog");
  await add.getByRole("button", { name: "Add customer" }).click();
  await expect(add).toHaveCount(0);
  await expect(page.getByRole("link", { name: "Open customer" })).toBeVisible();
  await page.getByText("Lead details").click();
  await expect(page.getByText("Added after the enquiry arrived")).toBeVisible();

  // Add missing details: the recorded first name and mobile are locked; the blanks can be filled.
  await page.getByRole("button", { name: "Add missing details" }).click();
  const fill = page.getByRole("dialog", { name: "Add missing customer details" });
  await expect(fill.getByLabel("First name")).toHaveAttribute("readonly", "");
  await expect(fill.getByLabel("Mobile")).toHaveAttribute("readonly", "");
  await fill.getByLabel("Last name").fill("Example");
  await fill.getByLabel("Email").fill(`conor.${run}@example.com`);
  await fill.getByLabel("Address line 1").fill("1 High Street");
  await expectNoAxeViolations(page);
  await shot(page, "3-fill-missing-details");
  await fill.getByRole("button", { name: "Save details" }).click();
  await expect(fill).toHaveCount(0);
  await expect(page.getByText(`conor.${run}@example.com`)).toBeVisible();

  await markLost(page);
  await shot(page, "4-marked-lost");
});
