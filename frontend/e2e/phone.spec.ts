import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { openTab, stageMenu } from "./support/lead-page";
import { chooseWhen, dayFromNow, saveStage } from "./support/stage-pop-ups";
import { freshTotp } from "./support/totp";

/**
 * The phone layout (client 24 Dec, ADR-141): bottom tabs, one board stage at a time, Move stage
 * instead of dragging, the lead's actions within reach, and no page that scrolls sideways.
 * Runs as the local-only user made by `node e2e/support/seed-e2e-user.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";

test.use({ viewport: { width: 390, height: 844 }, hasTouch: true, isMobile: true });

async function signIn(page: Page) {
  const code = await freshTotp("e2e.sales", TOTP_SECRET);
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.sales");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(code);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
}

async function expectFitsAndAccessible(page: Page) {
  // A sheet fades in: its colours count once it stands still. A skeleton pulses without an end.
  await page.evaluate(() =>
    Promise.allSettled(
      document
        .getAnimations()
        .filter((a) => a.effect?.getComputedTiming().endTime !== Infinity)
        .map((a) => a.finished),
    ).then(() => undefined),
  );
  const [content, screen] = await page.evaluate(() => [
    document.documentElement.scrollWidth,
    document.documentElement.clientWidth,
  ]);
  expect(content, `${page.url()} scrolls sideways`).toBeLessThanOrEqual(screen ?? 0);
  const result = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(
    result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target).join(" | ")}`),
    page.url(),
  ).toEqual([]);
}

test("a salesperson works a lead on a phone: add it, find it, move it and mark it lost", async ({
  page,
}) => {
  test.setTimeout(90_000);
  await signIn(page);
  const stamp = String(Date.now() % 1_000_000).padStart(6, "0");
  const name = `Pocket Phone${stamp}`;

  const tabs = page.getByRole("navigation", { name: "Main" });
  await tabs.getByRole("link", { name: "Leads" }).click();
  await page.getByRole("button", { name: "New enquiry" }).click();
  const dialog = page.getByRole("dialog");
  await dialog.getByLabel("First name").fill("Pocket");
  await dialog.getByLabel("Last name").fill(`Phone${stamp}`);
  await dialog.getByLabel("Phone", { exact: true }).fill(`07700 ${stamp}`);
  await dialog.getByLabel(/^Source/).selectOption("WEBSITE");
  await dialog.getByRole("button", { name: /^(Add|Create|Save)/ }).click();

  // The new lead: its actions are links and buttons within reach, in place of the tabs.
  await expect(page.getByRole("heading", { name, level: 1 })).toBeVisible();
  const contact = page.getByRole("group", { name: "Contact the customer" });
  await expect(contact.getByRole("link", { name: "Call" })).toHaveAttribute("href", /^tel:/);
  await expect(contact.getByRole("link", { name: "WhatsApp" })).toHaveAttribute(
    "href",
    `https://wa.me/447700${stamp}`,
  );
  await expect(tabs).toBeHidden();
  await expectFitsAndAccessible(page);

  // The customer, the timeline and the rest are tabs in one row (ADR-158); the stage opens as a sheet.
  for (const tab of ["Timeline", "WhatsApp", "Documents", "Appointments", "Quotes & deals"] as const) {
    await openTab(page, tab);
    await expectFitsAndAccessible(page);
  }
  await openTab(page, "Details");
  await expect(page.getByRole("region", { name: "Customer profile" })).toBeVisible();
  const sheet = await stageMenu(page);
  await expect(sheet.getByRole("button", { name: "Handover" })).toBeVisible();
  await expectFitsAndAccessible(page);
  await page.keyboard.press("Escape");
  await expect(sheet).toHaveCount(0);

  await page.getByRole("button", { name: "Move stage" }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Booking / Viewing" }).click();
  // The stage's pop-up takes the list's place, as on the board (ADR-145).
  await chooseWhen(page, dayFromNow(1), "11:00");
  await expectFitsAndAccessible(page);
  await saveStage(page);
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await expect(page.locator(".page-header")).toContainText("Booking / Viewing");

  // On the board it is under its stage, closed until opened, and moves from its card.
  await page.goto("/crm/leads/board");
  await page.getByRole("button", { name: /^Booking \/ Viewing/ }).click();
  await page.getByLabel("Search").fill(name);
  const card = page.locator(".board-card", { hasText: name });
  await expect(card).toBeVisible();
  await card.locator(".board-card-toggle").click();
  await card.getByRole("button", { name: "Move stage" }).click();
  await page.getByRole("dialog").getByRole("button", { name: "New Lead" }).click();
  await expect(card).toHaveCount(0);
  await page.getByRole("button", { name: /^New Lead/ }).click();
  await expect(card).toBeVisible();

  await card.getByRole("link", { name }).click();
  await page.getByRole("button", { name: "Mark lost" }).click();
  const lost = page.getByRole("dialog");
  await lost.getByLabel("Reason").selectOption({ index: 1 });
  await lost.getByRole("button", { name: "Mark lost" }).click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Move stage" })).toHaveCount(0);
  await expect(tabs).toBeVisible();
});

test("every menu page is reachable from the tabs or More, fits the screen and is accessible", async ({
  page,
}) => {
  test.setTimeout(120_000);
  await signIn(page);
  await page.getByRole("navigation", { name: "Main" }).getByRole("link", { name: "More" }).click();
  await expect(page.getByRole("heading", { name: "More", level: 1 })).toBeVisible();
  const more = await page
    .locator(".more-list a")
    .evaluateAll((links) => links.map((a) => a.getAttribute("href") ?? ""));
  expect(more).toContain("/account");

  const tabs = ["/crm/my-day", "/crm/leads", "/crm/leads/board", "/crm/diary", "/crm/inbox", "/chat"];
  for (const path of [...tabs, "/more", ...more]) {
    await page.goto(path);
    await expect(page.getByRole("heading", { level: 1 }).first()).toBeVisible();
    await page.waitForLoadState("networkidle");
    await expectFitsAndAccessible(page);
  }
});
