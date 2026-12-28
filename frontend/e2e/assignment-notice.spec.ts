import AxeBuilder from "@axe-core/playwright";
import { type Browser, expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * Client 18 Dec: when a Sales Manager hands a lead to a salesperson, the salesperson sees a notice
 * within seconds on whatever page is open (EP-LBC-024), and the new lead stands out on their board.
 * Runs as the local-only users made by `node e2e/support/seed-e2e-user.mjs` and `seed-e2e-exec.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

async function signIn(browser: Browser, username: string): Promise<Page> {
  const page = await (await browser.newContext()).newPage();
  await page.goto("/login");
  await page.getByLabel("Username or email").fill(username);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
  return page;
}

async function expectNoAxeViolations(page: Page) {
  const result = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => `${n.target} ${n.failureSummary}`).join(" | ")}`)).toEqual([]);
}

test("a hand-off reaches the salesperson within seconds and stands out on their board", async ({ browser }) => {
  test.setTimeout(90_000);
  const exec = await signIn(browser, "e2e.exec");
  // Clear anything handed over in earlier runs, so the notice below is this run's.
  const earlier = exec.getByRole("alert").filter({ hasText: "assigned to you" });
  await exec.waitForLoadState("networkidle");
  if (await earlier.isVisible()) await earlier.getByRole("button", { name: "Got it" }).click();
  const manager = await signIn(browser, "e2e.sales");
  const name = `Handoff${Date.now().toString().slice(-6)}`;

  // The manager takes an enquiry, then hands it to the salesperson.
  await manager.goto("/crm/leads/new");
  await manager.getByLabel("First name").fill(name);
  await manager.getByLabel("Phone").fill(`07700 7${Date.now().toString().slice(-5)}`);
  await manager.getByLabel("Source", { exact: true }).selectOption("WEBSITE");
  await manager.getByRole("button", { name: "Save enquiry" }).click();
  await expect(manager.getByRole("heading", { name, level: 1 })).toBeVisible();
  await manager.getByLabel("Salesperson").selectOption({ label: "E2E Executive" });
  await manager.getByRole("button", { name: "Assign" }).click();
  await expect(manager.getByText(/assigned to E2E Executive/).first()).toBeVisible();

  // The salesperson, on their dashboard, is told without reloading.
  const notice = exec.getByRole("alert").filter({ hasText: "assigned to you" });
  await expect(notice).toBeVisible({ timeout: 25_000 });
  await expect(notice.getByRole("link", { name })).toBeVisible();
  await expect(notice).toContainText("by E2E Sales");
  if (SHOTS) await exec.screenshot({ path: `${SHOTS}/notice.png` });
  await expectNoAxeViolations(exec);

  // On their board the new lead is marked out; it only moves forward from New Lead.
  // Found by name: among many leads a new one is not in the first cards drawn.
  await exec.goto("/crm/leads/board");
  await exec.getByPlaceholder("Name, phone or registration").fill(name);
  const card = exec.locator("li.board-card").filter({ has: exec.getByRole("link", { name }) });
  await expect(card).toHaveClass(/is-flagged/);
  if (SHOTS) await exec.screenshot({ path: `${SHOTS}/board-top.png`, clip: { x: 228, y: 0, width: 1052, height: 720 } });
  await card.getByRole("button", { name: `Show details for ${name}` }).click();
  await expect(card.getByRole("button", { name: /^Move back/ })).toHaveCount(0);
  await expect(card.getByRole("button", { name: /^Move on to/ })).toBeVisible();
  await expectNoAxeViolations(exec);

  // Got it clears the notice, and it stays cleared.
  await exec.getByRole("alert").filter({ hasText: "assigned to you" }).getByRole("button", { name: "Got it" }).click();
  await expect(exec.getByRole("alert").filter({ hasText: "assigned to you" })).toHaveCount(0);
  await exec.reload();
  await expect(exec.getByRole("heading", { name: "New Lead" })).toBeVisible();
  await expect(exec.getByRole("alert").filter({ hasText: "assigned to you" })).toHaveCount(0);
});
