import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { moveTo, stagePill } from "./support/lead-page";
import { chooseWhen, dayFromNow, paid, saveStage, stagePopUp } from "./support/stage-pop-ups";
import { totp } from "./support/totp";

/**
 * ADR-148 to ADR-150 (user 29 Dec 09:49): the hot, warm and cold mark on a board card and what it
 * opens, the deposit Won needs, and the warning about two viewings of one car within 48 hours. Runs as
 * the local-only accounts of `node e2e/support/seed-e2e-reception.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

async function shot(page: Page, name: string) {
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/${name}.png` });
}

async function expectAccessible(page: Page, selector: string) {
  const result = await new AxeBuilder({ page }).include(selector).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(
    result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`),
  ).toEqual([]);
}

test("a card shows hot, warm or cold, says why on hover, and is changed from there", async ({ page }) => {
  test.setTimeout(120_000);
  await page.setViewportSize({ width: 1680, height: 950 });
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.exec");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);

  const run = Date.now().toString().slice(-6);
  const vrm = `TM${run}`;
  const name = `Sam Warmth${run}`;
  await page.goto("/crm/leads/new");
  await page.getByLabel("First name").fill("Sam");
  await page.getByLabel("Last name").fill(`Warmth${run}`);
  await page.getByLabel("Phone", { exact: true }).fill(`07700 5${run}`);
  await page.getByLabel("Vehicle registration").fill(vrm);
  await page.getByLabel("Source", { exact: true }).selectOption({ index: 1 });
  await page.getByRole("button", { name: "Save enquiry" }).click();
  await expect(page.getByRole("heading", { name, level: 1 })).toBeVisible();
  const leadUrl = page.url().replace(/\?.*$/, "");

  // The board finds the lead by the number as people type it, and by name (user 31 Dec 10:26).
  await page.goto("/crm/leads/board");
  const card = page.locator("li.board-card", { hasText: name });
  for (const typed of [`07700 5${run}`, `077005${run}`, `+44 7700 5${run}`, name]) {
    await page.getByRole("searchbox", { name: "Search" }).fill(typed);
    await expect(page.locator("li.board-card")).toHaveCount(1);
    await expect(card).toBeVisible();
  }
  const mark = (level: string) => card.getByRole("button", { name: new RegExp(`^${level}.*: ${name}$`) });
  const panel = page.getByRole("group", { name: "Hot, warm or cold" });

  // The state can be put on top, for the whole board and in one stage (user 29 Dec 12:34).
  const sort = page.getByLabel("Sort", { exact: true });
  for (const order of ["Hot first", "Cold first", "Warm first"]) await sort.selectOption({ label: order });
  await expect(card).toBeVisible();

  // Hovering says the state and why; moving away closes it.
  await mark("Warm").hover();
  await expect(panel).toContainText("Warm lead");
  await expectAccessible(page, ".temp-panel");
  await shot(page, "temperature-1-hover");
  await page.mouse.move(5, 5);
  await expect(panel).toHaveCount(0);

  // Hot by hand, from the panel; the click does not open the lead.
  await mark("Warm").hover();
  await panel.getByRole("button", { name: "Hot" }).click();
  await expect(mark("Hot, marked by hand")).toBeVisible();
  await expect(page).toHaveURL(/\/crm\/leads\/board/);

  // From hot to cold it asks why, here from the keyboard.
  await mark("Hot").focus();
  await page.keyboard.press("Enter");
  await expect(panel).toContainText("Marked by E2E Executive");
  await shot(page, "temperature-2-marked");
  await panel.getByRole("button", { name: "Cold" }).click();
  await expect(panel.getByRole("button", { name: "Mark cold" })).toBeDisabled();
  // A long reason scrolls inside its own box, and the panel stays open for all of it (user 31 Dec 10:26).
  const why = "Bought another car from a dealer closer to home and will not be looking again before next year";
  await panel.getByLabel("Why is this hot lead cold?").pressSequentially(why);
  await expect(panel.getByLabel("Why is this hot lead cold?")).toHaveValue(why);
  await expectAccessible(page, ".temp-panel");
  await panel.getByRole("button", { name: "Mark cold" }).click();
  await expect(mark("Cold")).toBeVisible();
  await mark("Cold").click();
  await expect(panel).toContainText(`“${why}”`);
  await page.keyboard.press("Escape");
  await expect(panel).toHaveCount(0);
  // When the page itself scrolls away under it, it closes.
  await mark("Cold").click();
  await expect(panel).toBeVisible();
  await page.locator(".board-column").first().dispatchEvent("scroll");
  await expect(panel).toHaveCount(0);

  // On the lead's page it has its word, and goes back to what the system works out.
  await page.goto(leadUrl);
  await page.getByRole("button", { name: /^Cold/ }).click();
  await shot(page, "temperature-3-lead");
  await panel.getByRole("button", { name: "Back to automatic" }).click();
  await expect(page.getByRole("button", { name: /^Warm/ })).toBeVisible();

  // A viewing in the next 7 days makes it hot, and a second one within 48 hours is a warning.
  const settled = async (stage: string) => {
    await expect(stagePill(page)).toContainText(`Stage: ${stage}`);
    await expect(page.getByText("Moving…")).toHaveCount(0);
  };
  await moveTo(page, "Booking / Viewing");
  await chooseWhen(page, dayFromNow(3), "10:30");
  await saveStage(page);
  await expect(page.getByRole("button", { name: /^Hot/ })).toBeVisible();
  await settled("Booking / Viewing");
  await moveTo(page, "New Lead");
  await settled("New Lead");
  await moveTo(page, "Booking / Viewing");
  await stagePopUp(page).getByRole("checkbox", { name: "Book another time" }).check();
  await chooseWhen(page, dayFromNow(4), "15:00");
  await expect(stagePopUp(page)).toContainText(`${vrm} has another viewing within 48 hours`);
  await expectAccessible(page, "dialog[open]");
  await shot(page, "viewing-within-48-hours");
  await stagePopUp(page).getByRole("button", { name: "Cancel" }).click();

  // Won: the £99 is not enough, and the rest can be recorded with the move.
  await moveTo(page, "Reserved / Deposit");
  await paid(page, "99");
  await settled("Reserved / Deposit");
  await moveTo(page, "Won / Sold");
  await expect(stagePopUp(page)).toContainText("£401 is still to be recorded");
  await expect(stagePopUp(page)).toContainText("Ask a Sales Manager to enter it");
  await stagePopUp(page).getByLabel("Deposit amount").fill("400.99");
  await stagePopUp(page).getByRole("radio", { name: "Card machine" }).check();
  await stagePopUp(page).getByRole("button", { name: /^Move to / }).click();
  await expect(stagePopUp(page).getByRole("alert")).toContainText("Enter £401 or more");
  await expectAccessible(page, "dialog[open]");
  await shot(page, "won-needs-deposit");
  await paid(page, "401");
  await expect(stagePill(page)).toHaveText("Won");
  await expect(page.getByRole("button", { name: /^(Hot|Warm|Cold)/ })).toHaveCount(0);
});
