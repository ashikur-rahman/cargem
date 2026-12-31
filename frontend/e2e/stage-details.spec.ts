import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { enquiries, moveTo, openHistory } from "./support/lead-page";
import {
  chooseWhen,
  contacted,
  dayFromNow,
  paid,
  saveStage,
  stagePopUp,
} from "./support/stage-pop-ups";
import { totp } from "./support/totp";

/**
 * ADR-145 (user 28 Dec 13:49): each stage asks for its details when a lead is moved into it, by the
 * arrow, by a drag or from the lead's page, and reception finds the viewing and the handover in the
 * diary. Runs as the local-only accounts of `node e2e/support/seed-e2e-reception.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

async function signIn(page: Page, username: string) {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill(username);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
}

async function shot(page: Page, name: string) {
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/${name}.png` });
}

async function expectAccessible(page: Page, selector: string) {
  const result = await new AxeBuilder({ page })
    .include(selector)
    .withTags(["wcag2a", "wcag2aa"])
    .analyze();
  expect(
    result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`),
  ).toEqual([]);
}

test("a lead is contacted, pays, is booked in twice, and reception sees both times", async ({
  page,
  browser,
}) => {
  test.setTimeout(120_000);
  await page.setViewportSize({ width: 1680, height: 950 });
  await signIn(page, "e2e.exec");
  const run = Date.now().toString().slice(-6);
  const name = `Sam Stage${run}`;
  const vrm = `SV${run}`;
  const viewingDay = dayFromNow(1);
  const handoverDay = dayFromNow(8);

  await page.goto("/crm/leads/new");
  await page.getByLabel("First name").fill("Sam");
  await page.getByLabel("Last name").fill(`Stage${run}`);
  await page.getByLabel("Phone", { exact: true }).fill(`07700 3${run}`);
  await page.getByLabel("Vehicle registration").fill(vrm);
  await page.getByLabel("Source", { exact: true }).selectOption({ index: 1 });
  await page.getByRole("button", { name: "Save enquiry" }).click();
  await expect(page.getByRole("heading", { name, level: 1 })).toBeVisible();
  const leadUrl = page.url().replace(/\?.*$/, "");

  await page.goto(`/crm/leads/board?q=${encodeURIComponent(name)}`);
  const column = (code: string) => page.locator(`section[aria-labelledby="col-${code}"]`);
  const cardIn = (code: string) => column(code).locator("li.board-card", { hasText: name });
  await cardIn("NEW_LEAD").getByRole("button", { name: `Show details for ${name}` }).click();

  // Commu. Started: at least one way, and an optional note.
  await cardIn("NEW_LEAD").getByRole("button", { name: /^Move on to / }).click();
  await stagePopUp(page).getByRole("button", { name: /^Move to / }).click();
  await expect(stagePopUp(page).getByRole("alert")).toContainText("Tick at least one way");
  await stagePopUp(page).getByRole("checkbox", { name: "Email" }).check();
  await expectAccessible(page, "dialog");
  await shot(page, "1-commu-started");
  await contacted(page, ["Call"], "Wants to see it at the weekend");
  await expect(cardIn("QUALIFIED")).toBeVisible();

  // Reserved / Deposit: an amount above £0 and how it was paid.
  await cardIn("QUALIFIED").getByRole("button", { name: /^Move on to / }).click();
  await stagePopUp(page).getByLabel("Deposit amount").fill("0");
  await stagePopUp(page).getByRole("button", { name: /^Move to / }).click();
  await expect(stagePopUp(page).getByRole("alert")).toContainText("more than £0");
  await stagePopUp(page).getByLabel("Deposit amount").fill("250.50");
  // Cash is for a Sales Manager to enter (ADR-148).
  await expect(stagePopUp(page).getByRole("radio", { name: "Cash" })).toHaveCount(0);
  await expect(stagePopUp(page)).toContainText("Ask a Sales Manager to enter it");
  await stagePopUp(page).getByRole("radio", { name: "Bank transfer" }).check();
  await expectAccessible(page, "dialog");
  await shot(page, "2-deposit");
  await paid(page, "250.50", "Bank transfer");
  await expect(
    cardIn("RESERVED_DEPOSIT").getByRole("img", {
      name: new RegExp(`^Reserved: £250.50 by bank transfer on ${vrm}`),
    }),
  ).toBeVisible();

  // Dragged into Viewing: closing the pop-up leaves the lead where it was.
  await cardIn("RESERVED_DEPOSIT").dragTo(column("BOOKING_VIEWING"));
  await expect(stagePopUp(page)).toBeVisible();
  await stagePopUp(page).getByRole("button", { name: "Cancel" }).click();
  await expect(stagePopUp(page)).toHaveCount(0);
  await expect(cardIn("RESERVED_DEPOSIT")).toBeVisible();
  await cardIn("RESERVED_DEPOSIT").dragTo(column("BOOKING_VIEWING"));
  await stagePopUp(page).getByRole("button", { name: /^Move to / }).click();
  await expect(stagePopUp(page).getByRole("alert")).toContainText("Choose the day");
  await chooseWhen(page, viewingDay, "10:30");
  await expect(stagePopUp(page).getByRole("status").first()).toContainText("10:30 to 11:00");
  await expectAccessible(page, "dialog");
  await shot(page, "3-viewing");
  await saveStage(page);
  await expect(cardIn("BOOKING_VIEWING")).toBeVisible();

  // Handover, with the day chosen from the keyboard.
  await cardIn("BOOKING_VIEWING").getByRole("button", { name: /^Move on to / }).click();
  await stagePopUp(page).locator(`[data-day="${dayFromNow(0)}"]`).focus();
  await page.keyboard.press("ArrowDown");
  await page.keyboard.press("ArrowRight");
  await page.keyboard.press("Enter");
  await expect(stagePopUp(page).locator(`[data-day="${handoverDay}"]`)).toHaveClass(/is-selected/);
  await stagePopUp(page).getByLabel("Time", { exact: true }).selectOption("15:00");
  await expect(stagePopUp(page).getByRole("status").first()).toContainText("15:00 to 16:00");
  // With what the customer pays then (ADR-159): both parts or neither, and the new total.
  await expect(stagePopUp(page)).toContainText("£250.50 received so far.");
  await stagePopUp(page).getByLabel("Deposit amount").fill("401");
  await expect(stagePopUp(page)).toContainText("£250.50 received so far, £651.50 with this.");
  await stagePopUp(page).getByRole("button", { name: /^Move to / }).click();
  await expect(stagePopUp(page).getByRole("alert")).toContainText("Choose how the deposit was paid");
  await expect(stagePopUp(page).getByRole("option", { name: "Cash" })).toHaveCount(0);
  await stagePopUp(page).getByLabel("Deposit received by").selectOption("Card machine");
  await expectAccessible(page, "dialog");
  await shot(page, "4-handover");
  await saveStage(page);
  await expect(cardIn("HANDOVER")).toBeVisible();
  const total = cardIn("HANDOVER").getByRole("img", { name: /^Deposit: £651.50 in 2 payments/ });
  await expect(total).toHaveText("£651.50");
  await shot(page, "4b-total-on-the-card");

  // The lead's page says the total beside the car (ADR-158), and both payments under Quotes & deals.
  await page.goto(leadUrl);
  const deposit = enquiries(page).getByRole("button", { name: /^Deposit / });
  await expect(deposit).toHaveText("Deposit£651.50");
  await deposit.click();
  const deposits = page.getByRole("region", { name: "Deposits" });
  await expect(deposits).toContainText("£250.50");
  await expect(deposits).toContainText("£401");

  // Back to Reserved / Deposit from there: the payment is shown, not asked for again.
  await moveTo(page, "Reserved / Deposit");
  await expect(stagePopUp(page)).toContainText("£651.50 is already recorded in 2 payments, the latest £401: card machine");
  await expect(stagePopUp(page).getByLabel("Deposit amount")).toHaveCount(0);
  await expectAccessible(page, "dialog");
  await shot(page, "5-already-recorded");
  await saveStage(page);

  // Dragged back from a deposit it asks first, then what Commu. Started asks for; closed, it stays.
  await page.goto(`/crm/leads/board?q=${encodeURIComponent(name)}`);
  let asked = "";
  page.once("dialog", (d) => ((asked = d.message()), void d.accept()));
  await cardIn("RESERVED_DEPOSIT").dragTo(column("QUALIFIED"));
  await expect(stagePopUp(page).getByRole("checkbox", { name: "Email" })).toBeVisible();
  expect(asked).toContain("£651.50 reservation. Move it back anyway?");
  await stagePopUp(page).getByRole("button", { name: "Cancel" }).click();
  await expect(cardIn("RESERVED_DEPOSIT")).toBeVisible();

  // A lead that can't be read: the pop-up says so and nothing can be saved, or what is on the lead
  // already would be asked for a second time (user 31 Dec 10:26).
  const read = `**/api/v1/crm/leads/${leadUrl.split("/").pop()}`;
  await page.route(read, (route) => route.fulfill({ status: 500, json: { code: "INTERNAL_ERROR" } }));
  await cardIn("RESERVED_DEPOSIT").getByRole("button", { name: /^Move on to / }).click();
  await expect(stagePopUp(page)).toContainText("Could not load this lead", { timeout: 15_000 });
  await expect(stagePopUp(page).getByRole("button", { name: /^Move to / })).toBeDisabled();
  await expectAccessible(page, "dialog");
  await shot(page, "9-lead-not-read");
  await page.unroute(read);
  await stagePopUp(page).getByRole("button", { name: "Try again" }).click();

  // Another viewing at the time this car is already booked: said, not refused.
  await expect(stagePopUp(page)).toContainText("10:30");
  await stagePopUp(page).getByRole("checkbox", { name: "Book another time" }).check();
  await chooseWhen(page, viewingDay, "10:45");
  await expect(stagePopUp(page)).toContainText(/already booked/i);
  await expectAccessible(page, "dialog");
  await shot(page, "8-car-already-booked");
  await stagePopUp(page).getByRole("button", { name: "Cancel" }).click();
  await page.goto(leadUrl);

  // Everything is in the lead's history.
  const history = await openHistory(page);
  await expect(
    history.getByText("Contacted by email and call: Wants to see it at the weekend"),
  ).toBeVisible();
  await expect(history.getByText("£250.50 by bank transfer")).toBeVisible();
  await expect(history.getByText(/^Booked for .*10:30$/)).toBeVisible();
  await expect(history.getByText(/^Booked for .*15:00; £401 by card machine$/)).toBeVisible();
  await expect(history.getByText("£651.50 already recorded")).toBeVisible();
  await shot(page, "6-history");

  // Reception sees both, with their times and the car.
  const desk = await (await browser.newContext({ viewport: { width: 1440, height: 900 } })).newPage();
  await signIn(desk, "e2e.reception");
  for (const [day, title, time] of [
    [viewingDay, "Test Drive / Viewing", "10:30–11:00"],
    [handoverDay, "Vehicle handover", "15:00–16:00"],
  ] as const) {
    await desk.goto(`/crm/diary?date=${day}`);
    const entry = desk.locator("li.diary-entry", { hasText: name }).filter({ hasText: time });
    await expect(entry).toContainText(title);
    await expect(entry).toContainText(vrm);
    await expect(entry).toContainText("E2E Executive");
    await expect(entry.getByRole("button", { name: "Customer arrived" })).toBeVisible();
    await shot(desk, `7-diary-${title.split(" ")[0]?.toLowerCase()}`);
  }
  await desk.context().close();
});
