import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { enquiries, openHistory, openTab, stagePill } from "./support/lead-page";
import { totp } from "./support/totp";

/**
 * ADR-136 (client 21 Dec): a ClickDealer "A customer made a reservation!" email moves the
 * customer's open lead to Reserved / Deposit with a "£99 reserved" marker beside IDD, and another
 * open lead on the same registration shows "Reserved by" its holder and a notice; several leads may
 * reserve the same car, and a reserved lead lists the other open leads on it. The email is uploaded
 * by hand, so the server needs MAIL_MOCK_ENABLED=true; local-only account from
 * `seed-e2e-admin.mjs`.
 */
const PASSWORD = process.env.E2E_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

/** The live ClickDealer layout (fixture clickdealer-reservation.eml), with this run's customer. */
function reservationEmail(run: string, vrm: string, email: string): string {
  return [
    "From: Click Dealer <noreply@clickdealer.co.uk>",
    "To: Sales <sales@dealer.example>",
    "Subject: A customer made a reservation!",
    "Date: Mon, 21 Dec 2026 10:30:00 +0000",
    `Message-ID: <e2e-reservation-${run}@fixtures.example>`,
    "MIME-Version: 1.0",
    'Content-Type: text/plain; charset="utf-8"',
    "Content-Transfer-Encoding: 8bit",
    "",
    "                      A customer made a reservation! ",
    "         Vehicle     Title:   2019 FIAT 500X 1.0 FireFly Turbo MultiAir",
    `Cross Plus Euro 6 (s/s) 5dr     Registration:   ${vrm}     Customer    `,
    "Name:   Robin",
    `Reserve${run}     Email:   ${email}    `,
    "Reservation Amount:   £99     Reservation",
    "Date:   21/12/2026 10:22 am        ",
    "               www.dealer.example",
    "",
  ].join("\r\n");
}

async function enquire(page: Page, first: string, last: string, email: string, vrm: string, source: string) {
  await page.goto("/crm/leads/new");
  await page.getByLabel("First name").fill(first);
  await page.getByLabel("Last name").fill(last);
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Vehicle registration").fill(vrm);
  await page.getByLabel("Source", { exact: true }).selectOption(source);
  await page.getByRole("button", { name: "Save enquiry" }).click();
  await expect(page.getByRole("heading", { name: `${first} ${last}`, level: 1 })).toBeVisible();
  return page.url().split("?")[0]!;
}

async function expectNoAxeViolations(page: Page, selector: string) {
  const result = await new AxeBuilder({ page })
    .include(selector)
    .withTags(["wcag2a", "wcag2aa"])
    .analyze();
  expect(result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`)).toEqual([]);
}

test("a reservation email moves the lead to Reserved and tells the other lead on that car", async ({ page }) => {
  test.setTimeout(90_000);
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.admin");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
  const run = Date.now().toString().slice(-6);
  const vrm = `RZ${run}`;

  // Another customer is already talking about the same car; then Robin enquires.
  const sam = await enquire(page, "Sam", `Other${run}`, `sam.${run}@example.com`, vrm, "AUTOTRADER");
  const kim = await enquire(page, "Kim", `Third${run}`, `kim.${run}@example.com`, vrm, "AUTOTRADER");
  const robin = await enquire(page, "Robin", `Reserve${run}`, `robin.${run}@example.com`, vrm, "CARGURUS");
  await expect(stagePill(page)).toContainText("Stage: New Lead");

  // Robin reserves online: ClickDealer's email arrives (uploaded here by hand).
  await page.goto("/settings/integrations/email");
  await expect(page.getByRole("heading", { name: "Email intake", level: 1 })).toBeVisible();
  // The upload card appears once the list has loaded, and only when the server allows uploads.
  await expect(page.locator(".intake-table > tbody > tr").first().or(page.getByText("No emails received"))).toBeVisible();
  const upload = page.getByLabel("Email files");
  test.skip((await upload.count()) === 0, "manual email upload is off on this server (MAIL_MOCK_ENABLED)");
  await upload.setInputFiles({
    name: `reservation-${run}.eml`,
    mimeType: "message/rfc822",
    buffer: Buffer.from(reservationEmail(run, vrm, `robin.${run}@example.com`), "utf8"),
  });
  await expect(page.getByLabel("Upload results")).toContainText("Added to an open lead");

  // Robin's lead: moved to Reserved / Deposit by the email, with the marker and a history line.
  await page.goto(robin);
  await expect(stagePill(page)).toContainText("Stage: Reserved / Deposit");
  // Under the car a line of its own, the amount only, green (user 14:02, 30 Dec 12:15).
  const deposit = enquiries(page).getByRole("button", {
    name: `Deposit Reserved: £99 on ${vrm}, 21 Dec 2026, 10:22`,
  });
  await expect(deposit).toHaveText("Deposit£99");
  // Under it, the other open leads on the car (user 15:29): Sam's and Kim's, never their names.
  // Their number always shows; a click drops the list down, one lead per line (client 22 Dec).
  const others = page.getByRole("button", { name: "Other leads on this car 2 open" });
  await others.click();
  const alsoOpen = page.getByRole("list", { name: `Also open on ${vrm}` });
  await expect(alsoOpen.getByRole("listitem")).toHaveCount(2);
  await expect(alsoOpen.getByRole("link")).toHaveCount(2);
  await expect(alsoOpen).not.toContainText("Sam");
  await expectNoAxeViolations(page, ".lw-car");
  if (SHOTS) await enquiries(page).screenshot({ path: `${SHOTS}/reservation-lead.png` });
  await others.click();
  await expect(alsoOpen).toHaveCount(0);
  // The deposit leads to where it can be read in full.
  await deposit.click();
  await expect(page.getByRole("tab", { name: "Quotes & deals" })).toHaveAttribute("aria-selected", "true");
  await expect(page.getByRole("region", { name: "Deposits" })).toContainText("£99");
  await openTab(page, "Timeline");
  const history = await openHistory(page);
  await expect(history.getByRole("listitem").filter({ hasText: /New Lead\s*to\s*Reserved \/ Deposit/ })).toContainText(
    "by System, from a reservation email",
  );
  if (SHOTS) await history.screenshot({ path: `${SHOTS}/reservation-history.png` });
  await history.getByRole("button", { name: "Close" }).click();

  // Sam's lead: told that the car is reserved on another lead, without Robin's name: a button under
  // the car that opens the details (client 22 Dec).
  await page.goto(sam);
  await enquiries(page).getByRole("button", { name: "Reserved elsewhere 1 lead" }).click();
  const notice = page.getByRole("dialog", { name: "Reserved on another lead" });
  await expect(notice).toContainText(`${vrm} has a £99 reservation from 21 Dec 2026, 10:22`);
  await expect(notice).not.toContainText("Robin");
  await expect(notice.getByRole("link", { name: "Open that lead" })).toHaveAttribute("href", new URL(robin).pathname);
  if (SHOTS) {
    await notice.scrollIntoViewIfNeeded();
    await notice.screenshot({ path: `${SHOTS}/reservation-notice.png` });
  }
  await expectNoAxeViolations(page, ".reserved-list");
  await notice.getByRole("button", { name: "Close" }).click();

  // The board: "£99 reserved" beside the documents markers, "Reserved elsewhere" on Sam's card.
  // Found by the car: among many leads new ones are not in the first cards drawn.
  await page.goto("/crm/leads/board");
  await page.getByPlaceholder("Name, phone or registration").fill(vrm);
  const robinCard = page.locator("li.board-card").filter({ has: page.getByRole("link", { name: `Robin Reserve${run}` }) });
  await expect(robinCard.getByRole("img", { name: /^Reserved: £99/ })).toBeVisible();
  const samCard = page.locator("li.board-card").filter({ has: page.getByRole("link", { name: `Sam Other${run}` }) });
  // Sam's card is in New Lead, which starts collapsed: the warning shows all the same.
  await expect(samCard.getByRole("button", { name: `Show details for Sam Other${run}` })).toBeVisible();
  const reservedBy = samCard.getByRole("img", { name: new RegExp(`^${vrm} is reserved on another lead held by `) });
  await expect(reservedBy).toBeVisible();
  await expect(reservedBy).toHaveText(/^Reserved by \S{1,4}$/);
  await robinCard.scrollIntoViewIfNeeded();
  if (SHOTS) await robinCard.screenshot({ path: `${SHOTS}/reservation-card.png` });
  if (SHOTS) await samCard.screenshot({ path: `${SHOTS}/reservation-elsewhere-card.png` });
  await expectNoAxeViolations(page, "li.board-card");

  // Sam reserves the same car as well (user 15:29: several reservations are allowed).
  await page.goto("/settings/integrations/email");
  await expect(page.locator(".intake-table > tbody > tr").first()).toBeVisible();
  await page.getByLabel("Email files").setInputFiles({
    name: `reservation-sam-${run}.eml`,
    mimeType: "message/rfc822",
    buffer: Buffer.from(reservationEmail(`s${run}`, vrm, `sam.${run}@example.com`), "utf8"),
  });
  await expect(page.getByLabel("Upload results")).toContainText("Added to an open lead");
  await page.goto(sam);
  await expect(stagePill(page)).toContainText("Stage: Reserved / Deposit");
  await page.getByRole("button", { name: /^Other leads on this car/ }).click();
  await expect(page.getByRole("list", { name: `Also open on ${vrm}` })).toContainText("Reserved");

  // Kim's card shows both reservations.
  await page.goto("/crm/leads/board");
  await page.getByPlaceholder("Name, phone or registration").fill(vrm);
  const kimCard = page.locator("li.board-card").filter({ has: page.getByRole("link", { name: `Kim Third${run}` }) });
  await expect(kimCard.getByRole("img", { name: new RegExp(`^${vrm} is reserved on another lead`) })).toHaveCount(2);
  await kimCard.scrollIntoViewIfNeeded();
  if (SHOTS) await kimCard.screenshot({ path: `${SHOTS}/reservation-two-card.png` });
  void kim;
});
