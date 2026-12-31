import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { markLost, moveTo, openHistory, openTab } from "./support/lead-page";
import { paid, stagePopUp } from "./support/stage-pop-ups";
import { totp } from "./support/totp";

/**
 * ADR-146 (user 28 Dec 16:06): a Sales Manager puts right a deposit that a salesperson typed wrongly,
 * with a reason, and the lead's history keeps both. ADR-162 (user 31 Dec 10:26): and takes one off the
 * lead altogether. Runs as the local-only accounts of `node e2e/support/seed-e2e-reception.mjs`.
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

/** A phone's sheet fades in; colours are only right once it is still. */
const settled = (page: Page) =>
  popUp(page).evaluate((d) => Promise.all(d.getAnimations().map((a) => a.finished)).then(() => {}));

const correctButton = (page: Page) => page.getByRole("button", { name: "Correct deposit" });
const popUp = (page: Page) => page.getByRole("dialog", { name: "Correct deposit" });
const save = (page: Page) => popUp(page).getByRole("button", { name: "Save correction" }).click();
const marker = (page: Page, words: string) =>
  page.getByRole("img", { name: new RegExp(`^Reserved: ${words}`) });

test("a manager corrects a mistyped deposit with a reason, and the history keeps both", async ({
  page,
  browser,
}) => {
  test.setTimeout(120_000);
  await page.setViewportSize({ width: 1680, height: 950 });
  await signIn(page, "e2e.exec");
  const run = Date.now().toString().slice(-6);
  const vrm = `DC${run}`;

  await page.goto("/crm/leads/new");
  await page.getByLabel("First name").fill("Sam");
  await page.getByLabel("Last name").fill(`Deposit${run}`);
  await page.getByLabel("Phone", { exact: true }).fill(`07700 4${run}`);
  await page.getByLabel("Vehicle registration").fill(vrm);
  await page.getByLabel("Source", { exact: true }).selectOption({ index: 1 });
  await page.getByRole("button", { name: "Save enquiry" }).click();
  await expect(page.getByRole("heading", { name: `Sam Deposit${run}`, level: 1 })).toBeVisible();
  const leadUrl = page.url().replace(/\?.*$/, "");

  await moveTo(page, "Reserved / Deposit");
  await expect(stagePopUp(page)).toBeVisible();
  await paid(page, "990", "Bank transfer");
  await expect(marker(page, "£990 by bank transfer")).toBeVisible();
  // Whoever typed it sees it with the deal and cannot change it.
  await expect(await openTab(page, "Quotes & deals")).toContainText("£990");
  await expect(correctButton(page)).toHaveCount(0);

  const manager = await (
    await browser.newContext({ viewport: { width: 1680, height: 950 } })
  ).newPage();
  await signIn(manager, "e2e.sales");
  await manager.goto(`${leadUrl}?tab=deals`);
  await expect(marker(manager, "£990 by bank transfer")).toBeVisible();
  await shot(manager, "1-lead");
  await correctButton(manager).click();
  await expect(popUp(manager)).toContainText("Now £990 by bank transfer, typed by E2E Executive on ");
  await expect(popUp(manager).getByLabel("Deposit amount")).toHaveValue("990");
  await expect(popUp(manager).getByRole("radio", { name: "Bank transfer" })).toBeChecked();

  // Something has to change, and it needs a reason.
  await save(manager);
  await expect(popUp(manager).getByRole("alert")).toContainText("Change the amount");
  await popUp(manager).getByLabel("Deposit amount").fill("99");
  await popUp(manager).getByRole("radio", { name: "Card machine" }).check();
  await expect(popUp(manager).getByRole("alert")).toContainText("Give a reason");
  await popUp(manager).getByLabel("Reason for the correction").fill("One nought too many");
  await expect(popUp(manager).getByRole("alert")).toHaveCount(0);
  await expectAccessible(manager, "dialog[open]");
  await shot(manager, "2-pop-up");

  // A colleague was quicker: nothing is overwritten, and the pop-up says what the deposit is now.
  const colleague = await manager.context().newPage();
  await colleague.goto(`${leadUrl}?tab=deals`);
  await correctButton(colleague).click();
  await popUp(colleague).getByLabel("Deposit amount").fill("199");
  await popUp(colleague).getByLabel("Reason for the correction").fill("Misread the receipt");
  await save(colleague);
  await expect(popUp(colleague)).toHaveCount(0);
  await colleague.close();
  await save(manager);
  await expect(popUp(manager).getByRole("alert")).toContainText("Someone else corrected this");
  await expect(popUp(manager)).toContainText("Now £199 by bank transfer, first typed by E2E Executive on ");
  await expect(popUp(manager).getByLabel("Reason for the correction")).toHaveValue(
    "One nought too many",
  );
  await save(manager);
  await expect(popUp(manager)).toHaveCount(0);
  await expect(marker(manager, `£99 by card machine on ${vrm}`)).toBeVisible();

  // The first entry and both corrections, for the salesperson as well.
  await page.reload();
  await expect(marker(page, "£99 by card machine")).toBeVisible();
  for (const who of [manager, page]) {
    await openTab(who, "Timeline");
    const history = await openHistory(who);
    const steps = history.locator("li.htl-item");
    await expect(steps.filter({ hasText: "Deposit corrected" })).toHaveCount(2);
    await expect(steps.nth(0)).toContainText(/£199 by bank transfer\s*to\s*£99 by card machine/);
    await expect(steps.nth(0)).toContainText(/One nought too many\s*by E2E Sales/);
    await expect(steps.nth(1)).toContainText(/£990 by bank transfer\s*to\s*£199 by bank transfer/);
    await expect(steps.nth(2)).toContainText("Reserved / Deposit");
    await expect(steps.nth(2)).toContainText("£990 by bank transfer");
  }
  await expectAccessible(manager, "dialog[open]");
  await shot(manager, "3-history");

  // On a phone the button is on the same tab and the pop-up is a sheet.
  await manager.setViewportSize({ width: 390, height: 844 });
  await manager.goto(`${leadUrl}?tab=deals`);
  await expect(correctButton(manager)).toBeVisible();
  await shot(manager, "4-phone-lead");
  await correctButton(manager).click();
  await expect(popUp(manager)).toBeVisible();
  await settled(manager);
  await expectAccessible(manager, "dialog[open]");
  await shot(manager, "5-phone-pop-up");
  await popUp(manager).getByRole("button", { name: "Cancel" }).click();
  await expect(popUp(manager)).toHaveCount(0);

  // Taken off the lead, with a reason: it no longer counts and stays in the history. Not for whoever
  // typed it.
  await page.goto(`${leadUrl}?tab=deals`);
  await expect(page.getByRole("tabpanel")).toContainText("£99");
  await expect(page.getByRole("button", { name: "Remove deposit" })).toHaveCount(0);
  await manager.getByRole("button", { name: "Remove deposit" }).click();
  const removal = manager.getByRole("dialog", { name: "Remove deposit" });
  await expect(removal).toContainText("£99 by card machine, typed by E2E Executive on ");
  await removal.getByRole("button", { name: "Remove deposit" }).click();
  await expect(removal.getByRole("alert")).toContainText("Give a reason");
  await removal.getByLabel("Reason for removing it").fill("Paid back to the customer");
  await removal.evaluate((d) =>
    Promise.all(d.getAnimations().map((a) => a.finished)).then(() => {}),
  );
  await expectAccessible(manager, "dialog[open]");
  await shot(manager, "7-phone-remove");
  await removal.getByRole("button", { name: "Remove deposit" }).click();
  await expect(removal).toHaveCount(0);
  await expect(marker(manager, "£99")).toHaveCount(0);
  await expect(manager.getByText("No deposit recorded.")).toBeVisible();
  await expect(manager.getByRole("list", { name: "Changes to deposits" })).toContainText(
    /£99 by card machine.*Paid back to the customer/s,
  );
  await expect(manager.getByRole("button", { name: "Remove deposit" })).toHaveCount(0);
  await shot(manager, "8-phone-removed");

  // The customer comes back after the lead was lost: the new lead shows the correction as well.
  await page.goto(leadUrl);
  await markLost(page);
  await page.goto("/crm/leads/new");
  await page.getByLabel("First name").fill("Sam");
  await page.getByLabel("Last name").fill(`Deposit${run}`);
  await page.getByLabel("Phone", { exact: true }).fill(`07700 4${run}`);
  await page.getByLabel("Source", { exact: true }).selectOption({ index: 1 });
  await page.getByRole("button", { name: "Save enquiry" }).click();
  await page
    .getByRole("region", { name: "Other enquiries" })
    .getByRole("button", { name: /Lost/ })
    .click();
  const earlier = page.getByRole("dialog", { name: /^Enquiry of / });
  await expect(earlier).toContainText("Deposit corrected: £990 by bank transfer to £199 by bank transfer");
  await expect(earlier).toContainText("Deposit corrected: £199 by bank transfer to £99 by card machine");
  await expect(earlier).toContainText("Deposit removed: £99 by card machine");
  await shot(page, "6-next-lead");

  await manager.context().close();
});
