import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * Sales performance (US-CRM-051, ADR-108, TST-CRM-051) in a real browser, as the local Sales Manager
 * made by `node e2e/support/seed-e2e-user.mjs`. Figures on the page are checked against the leads
 * their drill-down lists, and printing is checked with the browser's print media.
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

/** Opens a figure's leads and returns how many the list says there are. */
async function drillCount(page: Page, open: () => Promise<void>): Promise<number> {
  await open();
  const dialog = page.getByRole("dialog");
  const text = await dialog.getByText(/^\d+ leads?$/).innerText();
  await dialog.getByRole("button", { name: "Close" }).click();
  await expect(dialog).toBeHidden();
  return Number(text.split(" ")[0]);
}

test("the sales performance page agrees with its leads, filters, sorts and prints", async ({ page }) => {
  await page.addInitScript(() => {
    (window as unknown as { printed: number }).printed = 0;
    window.print = () => {
      (window as unknown as { printed: number }).printed += 1;
    };
  });
  await signIn(page);

  await page.getByRole("link", { name: "Sales performance" }).click();
  await expect(page.getByRole("heading", { name: "Sales performance", level: 1 })).toBeVisible();
  await expect(page.getByRole("heading", { name: /Monthly performance/ })).toBeVisible();
  await expectNoAxeViolations(page);

  // Section 1: a bar's value equals the leads behind it.
  const workload = page.locator("#rpt-workload");
  const firstBar = workload.locator(".bar-row").first();
  const barValue = Number(await firstBar.locator(".bar-value").innerText());
  expect(await drillCount(page, () => firstBar.getByRole("button").click())).toBe(barValue);

  // Section 2: the donut's total equals the headline and the open-lead list; a stage opens its leads.
  const stages = page.locator("#rpt-stages");
  const total = Number(await stages.locator(".donut-total").textContent());
  await expect(page.locator(".stat-card").first().locator(".stat-value")).toHaveText(String(total));
  const firstStage = stages.locator(".legend-item").first();
  const stageCount = Number(await firstStage.locator(".legend-count").innerText());
  expect(await drillCount(page, () => firstStage.click())).toBe(stageCount);

  // Section 3: the picker is searchable and the pipeline follows it.
  const pipeline = page.locator("#rpt-pipeline");
  const someone = (await firstBar.locator(".bar-label").innerText()).trim();
  await pipeline.getByLabel("Sales executive").fill(someone);
  await expect(pipeline.getByRole("heading", { name: `Pipeline: ${someone}` })).toBeVisible();
  await expect(page).toHaveURL(/exec=/);
  await expect(pipeline.getByText(`${someone} holds ${barValue} open lead`)).toBeVisible();

  // Section 6: the monthly total of assigned leads equals its list; headers sort.
  const monthly = page.locator("#rpt-monthly");
  const assignedTotal = monthly.locator("tfoot td").nth(1);
  const assigned = Number(await assignedTotal.innerText());
  if (assigned > 0) {
    expect(await drillCount(page, () => assignedTotal.getByRole("button").click())).toBe(assigned);
  }
  await monthly.getByRole("button", { name: "Leads assigned", exact: true }).click();
  await expect(monthly.locator("th[aria-sort='descending']")).toContainText("Leads assigned");

  // Printing one section: only it, with its header, on paper.
  await stages.getByRole("button", { name: "Print Leads by pipeline stage" }).click();
  expect(await page.evaluate(() => (window as unknown as { printed: number }).printed)).toBe(1);
  await expect(page.locator("body")).toHaveClass(/printing-one/);
  await page.emulateMedia({ media: "print" });
  await expect(stages).toBeVisible();
  await expect(stages.locator(".print-header")).toContainText("Generated");
  await expect(workload).toBeHidden();
  await expect(monthly).toBeHidden();
  await expect(page.locator(".sidebar")).toBeHidden();
  await page.evaluate(() => window.dispatchEvent(new Event("afterprint")));
  await expect(page.locator("body")).not.toHaveClass(/printing-one/);

  // Print all: every section, no navigation or buttons.
  await page.emulateMedia({ media: "screen" });
  await page.getByRole("button", { name: "Print all" }).click();
  await page.emulateMedia({ media: "print" });
  await expect(workload).toBeVisible();
  await expect(monthly).toBeVisible();
  await expect(page.getByRole("button", { name: "Print all" })).toBeHidden();
  await page.evaluate(() => window.dispatchEvent(new Event("afterprint")));
  await page.emulateMedia({ media: "screen" });

  // A shared filter lands in the URL and in the words above the report.
  const source = page.getByLabel("Lead source");
  await source.selectOption({ label: "eBay" });
  await expect(page).toHaveURL(/source=EBAY/);
  await expect(page.locator(".page-subtitle")).toContainText("Source: eBay");
  await expectNoAxeViolations(page);
});
