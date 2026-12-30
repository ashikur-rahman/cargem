import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { enquiries, openHistory, openTab } from "./support/lead-page";
import { totp } from "./support/totp";

/**
 * Customer documents, Phase 2 (ADR-120, ADR-122): send the IDD from a lead as a link, the customer
 * opens it without logging in and acknowledges with explicit consent, then the finance application
 * can start and a Finance Approved message is completed and sent. The lead's timeline tells all of it,
 * without a reload (user 30 Dec 09:43). Runs as the local-only Sales Manager made by
 * `node e2e/support/seed-e2e-user.mjs`.
 */
const USERNAME = process.env.E2E_SALES_USERNAME ?? "e2e.sales";
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET =
  process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

async function signIn(page: Page) {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill(USERNAME);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
}

async function expectNoAxeViolations(page: Page) {
  const result = await new AxeBuilder({ page })
    .withTags(["wcag2a", "wcag2aa"])
    .analyze();
  expect(
    result.violations.map(
      (v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`,
    ),
  ).toEqual([]);
}

/** A call to the API with the signed-in session and its CSRF token. */
async function post(page: Page, path: string, data: object) {
  const cookies = await page.context().cookies();
  const xsrf = cookies.find((c) => c.name === "XSRF-TOKEN")?.value ?? "";
  const response = await page.request.post(`/api/v1${path}`, {
    headers: { "X-XSRF-TOKEN": decodeURIComponent(xsrf) },
    data,
  });
  expect(response.status(), await response.text()).toBeLessThan(300);
  return response;
}

/** A fresh lead for this run. */
async function newLead(page: Page): Promise<string> {
  const stamp = Date.now().toString().slice(-7);
  const response = await post(page, "/crm/leads", {
    firstName: "Iris",
    lastName: `Demo ${stamp}`,
    email: `iris.demo.${stamp}@example.test`,
    phone: `07700 9${stamp.slice(-5)}`,
    sourceCode: "CARGURUS",
  });
  return (await response.json()).publicId as string;
}

test("send the IDD by link, the customer acknowledges, finance is approved, and the timeline tells it", async ({
  page,
  browser,
}) => {
  await signIn(page);
  // An email goes out in the member's own name, so they need an address; the seeded one has none.
  await post(page, "/auth/me/email", {
    email: "e2e.sales@example.test",
    currentPassword: PASSWORD,
  });
  const lead = await newLead(page);
  await page.goto(`/crm/leads/${lead}?tab=documents`);

  const card = page.locator(".cd-card");
  await expect(
    card.getByRole("heading", { name: "Customer documents and finance" }),
  ).toBeVisible();
  await expect(card.getByText("Not sent")).toBeVisible();
  await expect(
    card.getByText(/Waiting for the customer to acknowledge/),
  ).toBeVisible();
  await expectNoAxeViolations(page);

  // The IDD's own block: issuing other documents and asking for uploads have the same buttons.
  const iddBlock = card.locator(".cd-block", {
    has: page.getByRole("heading", { name: "Initial Document Disclosure" }),
  });
  await iddBlock.getByRole("button", { name: "Get a link to copy" }).click();
  const linkInput = iddBlock.getByLabel(
    "Secure link for the customer (shown once)",
  );
  await expect(linkInput).toBeVisible();
  const link = await linkInput.inputValue();
  expect(link).toMatch(/\/d\/[A-Za-z0-9_-]{43}$/);
  await expect(card.getByText("Sent, not opened")).toBeVisible();
  if (SHOTS)
    await page.screenshot({
      path: `${SHOTS}/lead-idd-link.png`,
      fullPage: true,
    });

  // The customer, in a separate browser with no session.
  const customerContext = await browser.newContext();
  const customer = await customerContext.newPage();
  await customer.goto(new URL(link).pathname);
  await expect(
    customer
      .getByRole("heading", { name: "Initial Document Disclosure" })
      .first(),
  ).toBeVisible();
  const button = customer.getByRole("button", {
    name: "I Acknowledge and Authorise",
  });
  await expect(button).toBeDisabled();
  await expect(
    customer.getByText(/not an approval of finance/).first(),
  ).toBeVisible();
  await expectNoAxeViolations(customer);
  if (SHOTS)
    await customer.screenshot({
      path: `${SHOTS}/customer-idd.png`,
      fullPage: true,
    });
  await customer.getByRole("checkbox").check();
  await button.click();
  await expect(
    customer.getByRole("heading", { name: "Acknowledged" }),
  ).toBeVisible();
  await expect(customer.getByText("Document fingerprint")).toBeVisible();
  await expectNoAxeViolations(customer);
  if (SHOTS)
    await customer.screenshot({
      path: `${SHOTS}/customer-idd-acknowledged.png`,
      fullPage: true,
    });
  await customerContext.close();

  // Back in the lead's window: acknowledged, the evidence is there, and finance may start.
  await page.evaluate(() => window.dispatchEvent(new Event("visibilitychange")));
  await expect(
    card.getByText("Acknowledged", { exact: true }).first(),
  ).toBeVisible();
  await card.getByText("Show the evidence").click();
  await expect(card.getByText("IP address")).toBeVisible();
  await card.getByRole("button", { name: "Start application" }).click();
  await expect(card.getByText("In progress", { exact: true })).toBeVisible();
  const financeNote = card.getByLabel("Note (optional, for example the lender)");
  await financeNote.fill("Example Finance, 48 months");
  await card.getByRole("button", { name: "Lender approved" }).click();
  await expect(
    card.getByText("Approved by the lender", { exact: true }),
  ).toBeVisible();

  // The Finance Approved message is proposed, with the fields the salesperson completes.
  await expect(card.getByLabel("Template")).toHaveValue("FINANCE_APPROVED");
  await expect(card.getByText(/3 fields still to complete/)).toBeVisible();
  await card.getByLabel("Monthly payment (£)").fill("122");
  await card.getByLabel("Finance term (months)").fill("48");
  await card.getByLabel("APR (%)").fill("0.9");
  await expect(card.getByText("Required fields completed")).toBeVisible();
  await expectNoAxeViolations(page);
  // The lead's timeline carries the link, the customer's acknowledgement (IDD-R-12) and each step of
  // the finance, in the order they happened.
  const timeline = await openTab(page, "Timeline");
  const entries = timeline.getByRole("list").first().getByRole("listitem");
  const started = await entries.count();
  await expect(entries.nth(started - 5)).toContainText(/Link copied: Initial Document Disclosure \(IDD-/);
  await expect(entries.nth(started - 4)).toContainText("The customer opened Initial Document Disclosure");
  await expect(entries.nth(started - 3)).toContainText("The customer acknowledged the Initial Document Disclosure");
  await expect(entries.nth(started - 2)).toContainText("Finance application started");
  await expect(entries.nth(started - 1)).toContainText("Finance approved by the lender");
  await expect(entries.nth(started - 1)).toContainText("Example Finance, 48 months");
  await expectNoAxeViolations(page);
  // Finance shows beside the car, whichever tab is open, and leads back to the documents, where
  // what was typed and not sent yet is still there.
  const chip = enquiries(page).getByRole("button", { name: /^Finance: / });
  await expect(chip).toHaveText("Finance: approved");
  await chip.click();
  await expect(card.getByLabel("APR (%)")).toHaveValue("0.9");
  if (SHOTS)
    await page.screenshot({
      path: `${SHOTS}/lead-idd-finance.png`,
      fullPage: true,
    });

  // The email joins the timeline as soon as it is sent, under the name of its template. Whether it
  // arrives depends on the mail server of the machine that runs this.
  await card.getByRole("button", { name: "Email it to the customer" }).click();
  await expect(card.getByText(/The message is being sent from your address/)).toBeVisible();
  await openTab(page, "Timeline");
  await expect(entries).toHaveCount(started + 1);
  await expect(entries.last()).toContainText(/^Email (being sent|sent|not sent)/);
  await expect(entries.last()).toContainText("Finance Approved");
  await expect(entries.last()).toContainText("Your vehicle finance has been approved");
  await expectNoAxeViolations(page);
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/lead-timeline-finance.png` });

  // A withdrawn application leaves the Documents tab, not the lead's story.
  await chip.click();
  await financeNote.fill("Paying cash instead");
  await card.getByRole("button", { name: "Withdraw" }).click();
  await expect(card.getByText("Not started", { exact: true })).toBeVisible();
  await openTab(page, "Timeline");
  await expect(entries).toHaveCount(started + 2);
  await expect(entries.last()).toContainText(/Finance application withdrawn.*Paying cash instead/);
  await expect(timeline.getByText("Finance approved by the lender")).toBeVisible();
  const history = await openHistory(page);
  for (const [from, to] of [
    ["Not started", "In progress"],
    ["In progress", "Approved by the lender"],
    ["Approved by the lender", "Withdrawn"],
  ])
    await expect(
      history.getByRole("listitem").filter({ hasText: new RegExp(`^Finance.*${from}.*to.*${to}`) }),
    ).toHaveCount(1);
  await expectNoAxeViolations(page);
});
