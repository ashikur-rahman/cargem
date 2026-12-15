import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * M1 phase 5: the CRM happy path in a real browser, with an accessibility check on every screen.
 *
 * Runs as the local-only account made by `node e2e/support/seed-e2e-user.mjs` (Sales Manager). The
 * account's test password and authenticator secret are in that file; set E2E_SALES_* to override.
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

test("capture an enquiry, work it on the board and the lead page, then mark it lost", async ({
  page,
}) => {
  // One sign-in per run: the server refuses a code that was already used in its 30-second window.
  await signIn(page);
  const run = Date.now().toString().slice(-6);
  const name = `Avery E2E${run}`;

  // Capture.
  await page.goto("/crm/leads/new");
  await expect(page.getByRole("heading", { name: "New enquiry", level: 1 })).toBeVisible();
  await expectNoAxeViolations(page);
  await page.getByLabel("First name").fill("Avery");
  await page.getByLabel("Last name").fill(`E2E${run}`);
  await page.getByLabel("Phone").fill(`07700 9${run}`);
  await page.getByLabel("Source code").fill("WEBSITE");
  await page.getByRole("button", { name: "Save enquiry" }).click();

  // The lead page: created, assigned to its creator, with its history.
  await expect(page.getByRole("heading", { name, level: 1 })).toBeVisible();
  await expect(page.getByText("New lead created.")).toBeVisible();
  await expect(page.getByText("assigned to E2E Sales")).toBeVisible();
  await expectNoAxeViolations(page);
  const leadUrl = page.url().replace(/\?.*$/, "");

  // The list and the board both show it.
  await page.goto("/crm/leads");
  await expect(page.getByRole("link", { name })).toBeVisible();
  await expectNoAxeViolations(page);
  await page.getByRole("navigation", { name: "Lead views" }).getByRole("link", { name: "Board" }).click();
  await expect(page).toHaveURL(/\/crm\/leads\/board/);
  const card = page.getByRole("listitem").filter({ has: page.getByRole("link", { name }) });
  await expect(card).toBeVisible();
  await expect(card.getByText("E2E Sales")).toBeVisible();
  await expectNoAxeViolations(page);

  // Move it on the board; it lands in the next column.
  await card.getByLabel("Move to").selectOption("QUALIFIED");
  const qualified = page.getByRole("region", { name: "Qualified — Communication Started" });
  await expect(qualified.getByRole("link", { name })).toBeVisible();

  // The customer made from the enquiry, with the enquiry on it.
  await page.goto(leadUrl);
  await page.getByRole("link", { name: "Open customer" }).click();
  await expect(page.getByRole("heading", { name, level: 1 })).toBeVisible();
  await expect(page.getByText("1 open enquiry")).toBeVisible();
  await expect(page.getByRole("cell", { name: "Qualified — Communication Started" })).toBeVisible();
  await expectNoAxeViolations(page);

  // Back on the lead page: the move is in the history; unassign it, then mark it lost.
  await page.goto(leadUrl);
  await expect(page.getByRole("cell", { name: /Moved from New Lead to Qualified/ })).toBeVisible();
  await page.getByLabel("Salesperson").selectOption("");
  await page.getByRole("button", { name: "Assign" }).click();
  await expect(page.getByText(/· unassigned/)).toBeVisible();
  await expect(page.getByRole("cell", { name: "Unassigned", exact: true })).toBeVisible();

  const reason = page.getByLabel("Reason");
  const firstReason = await reason.locator("option").nth(1).getAttribute("value");
  await reason.selectOption(firstReason!);
  await page.getByLabel("Note (optional)").fill("Bought elsewhere");
  await page.getByRole("button", { name: "Mark lost" }).click();
  await expect(page.getByText(/^Lost:/)).toBeVisible();
  await expect(page.getByRole("heading", { name: "Actions" })).toHaveCount(0);
  await expectNoAxeViolations(page);
});
