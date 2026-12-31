import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { customer, enquiries, openTab, salesperson, saveNote, stagePill } from "./support/lead-page";
import { freshTotp } from "./support/totp";

/**
 * The lead page as a workspace (ADR-158, user 29 Dec 14:54): the next lead of the list or the board
 * column it was opened from, the tabs and what they keep, logging a call, and a WhatsApp message that
 * is recorded here and opened in WhatsApp; then every tab on a desk and on a tablet. A phone is in
 * phone.spec.ts. Runs as the local-only user made by `node e2e/support/seed-e2e-user.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;
const stamp = String(Date.now() % 1_000_000).padStart(6, "0");

// One sign-in for the file: the server takes a code once in its 30 seconds.
test.describe.configure({ mode: "serial" });
let page: Page;
test.beforeAll(async ({ browser }) => {
  page = await (await browser.newContext()).newPage();
  await signIn(page);
});
test.afterAll(() => page.context().close());

async function signIn(page: Page) {
  const code = await freshTotp("e2e.sales", TOTP_SECRET);
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.sales");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(code);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
}

/** A lead made through the API with the signed-in session; each has a phone number of its own, and a
 *  car of its own unless it is about the car of another one. */
async function lead(page: Page, firstName: string, lastName: string, n: number, car = n): Promise<string> {
  const cookies = await page.context().cookies();
  const xsrf = cookies.find((c) => c.name === "XSRF-TOKEN")?.value ?? "";
  const made = await page.request.post("/api/v1/crm/leads", {
    headers: { "X-XSRF-TOKEN": decodeURIComponent(xsrf) },
    data: {
      firstName,
      lastName,
      phone: `07700 ${n}${stamp.slice(1)}`,
      email: `${firstName}.${lastName}@example.com`.toLowerCase(),
      sourceCode: "WEBSITE",
      vehicleRegistration: `W${car}${stamp.slice(3)}LWS`,
    },
  });
  expect(made.status(), await made.text()).toBeLessThan(300);
  return (await made.json()).publicId as string;
}

async function shot(page: Page, name: string) {
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/${name}.png` });
}

async function expectFitsAndAccessible(page: Page, where: string) {
  const [content, screen] = await page.evaluate(() => [
    document.documentElement.scrollWidth,
    document.documentElement.clientWidth,
  ]);
  expect(content, `${where} scrolls sideways`).toBeLessThanOrEqual(screen ?? 0);
  const result = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(
    result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`),
    where,
  ).toEqual([]);
}

test("the next lead follows the list or the stage it was opened from, and back keeps its filters", async () => {
  await page.setViewportSize({ width: 1645, height: 917 });
  const last = `Next${stamp}`;
  for (const [i, first] of ["Ann", "Ben", "Cat"].entries()) await lead(page, first, last, i + 1);
  const heading = page.getByRole("heading", { level: 1 });
  const nav = page.getByRole("navigation", { name: "Leads in this list" });
  const next = nav.getByRole("link", { name: /^Next lead/ });
  const previous = nav.getByRole("link", { name: "Previous lead" });

  // From the list, newest first: three leads of this run, in the order they are listed.
  await page.goto("/crm/leads?source=WEBSITE");
  const links = page.getByRole("link", { name: new RegExp(last) });
  await expect(links).toHaveCount(3);
  const names = await links.allTextContents();
  await links.nth(1).click();
  await expect(heading).toHaveText(names[1]!);
  await expect(nav).toContainText(/Next lead\s*2 of \d+/);
  // The open tab stays open on the next lead.
  await openTab(page, "Documents");
  await next.click();
  await expect(heading).toHaveText(names[2]!);
  await expect(page.getByRole("tab", { name: /^Documents/ })).toHaveAttribute("aria-selected", "true");
  await previous.click();
  await previous.click();
  await expect(heading).toHaveText(names[0]!);
  await expect(nav).toContainText("1 of");
  await expect(previous).toHaveCount(0);
  await page.reload();
  await expect(nav).toContainText("1 of");
  await page.getByRole("link", { name: "Back to leads" }).click();
  await expect(page).toHaveURL(/\/crm\/leads\?source=WEBSITE$/);

  // From the board: the cards of its stage, as they were found.
  await page.goto(`/crm/leads/board?q=${last}`);
  const cards = page.locator("li.board-card").getByRole("link", { name: new RegExp(last) });
  await expect(cards).toHaveCount(3);
  const onBoard = await cards.allTextContents();
  await cards.nth(1).click();
  await expect(heading).toHaveText(onBoard[1]!);
  await expect(nav).toContainText("2 of 3");
  await next.click();
  await expect(heading).toHaveText(onBoard[2]!);
  await expect(nav).toContainText("3 of 3");
  await expect(next).toHaveCount(0);
  await page.getByRole("link", { name: "Back to leads" }).click();
  await expect(page).toHaveURL(new RegExp(`/crm/leads/board\\?q=${last}$`));
  await expect(cards).toHaveCount(3);
});

test("tabs keep what is typed; a call and a WhatsApp message are recorded on the lead", async () => {
  test.setTimeout(60_000);
  await page.setViewportSize({ width: 1645, height: 917 });
  const id = await lead(page, "Tia", `Work${stamp}`, 4);
  await lead(page, "Ria", `Work${stamp}`, 8, 4);
  await page.goto(`/crm/leads/${id}`);
  await expect(stagePill(page)).toContainText("Stage: New Lead");
  await expect(salesperson(page, "E2E Sales")).toBeVisible();
  await expect(customer(page)).toContainText("+44770");
  await expect(enquiries(page)).toContainText("LWS");

  // One stop for the Tab key; the arrows, Home and End open the tabs, and the address keeps the tab.
  const tab = (name: RegExp) => page.getByRole("tab", { name });
  await tab(/^Timeline/).focus();
  await page.keyboard.press("End");
  await expect(tab(/^Quotes & deals/)).toBeFocused();
  await expect(page).toHaveURL(/\?tab=deals$/);
  const deals = page.getByRole("tabpanel", { name: "Quotes & deals" });
  await expect(deals).toContainText("Cargem does not make quotes yet");
  await expect(deals).toContainText("No deposit recorded");
  await page.reload();
  await expect(deals).toBeVisible();
  await tab(/^Quotes & deals/).focus();
  await page.keyboard.press("ArrowRight");
  await expect(tab(/^Timeline/)).toBeFocused();
  await expect(page).toHaveURL(new RegExp(`/crm/leads/${id}$`));

  // A half-written note is still there after a look at the documents.
  await page.getByLabel("Note", { exact: true }).fill("Prefers");
  await openTab(page, "Documents");
  await expect(page.getByLabel("Note", { exact: true })).toHaveValue("Prefers");
  await saveNote(page, "Prefers to be called after five");
  await expect(page.getByLabel("Note", { exact: true })).toHaveValue("");

  // A call: the number dials from this device, and what came of it is asked for. That is under the
  // tabs only (user 30 Dec 12:58).
  await expect(page.getByRole("group", { name: "Quick actions" }).getByRole("button")).toHaveText([
    "Schedule",
    /^Ask AI/,
  ]);
  await page.getByRole("button", { name: "Log a call" }).click();
  const call = page.getByRole("dialog", { name: `Call Tia Work${stamp}` });
  await expect(call.getByRole("link", { name: /^\+44770/ })).toHaveAttribute("href", /^tel:\+44770\d+$/);
  await expect(call.getByRole("button", { name: "Save call" })).toBeDisabled();
  await call.getByText("No answer", { exact: true }).click();
  await call.getByLabel("What was said (optional)").fill("Left a voicemail");
  await expectFitsAndAccessible(page, "the call pop-up");
  await shot(page, "lead-workspace-call");
  await call.getByRole("button", { name: "Save call" }).click();
  await expect(call).toHaveCount(0);

  // WhatsApp is not connected: the message is recorded, and WhatsApp itself opens with the same text.
  // The address it would open is kept here instead, so the test reaches nothing outside.
  await page.evaluate(() => {
    window.open = (url) => {
      document.body.dataset.opened = String(url);
      return null;
    };
  });
  await page.getByRole("button", { name: "Send a WhatsApp message" }).click();
  const write = page.getByRole("dialog", { name: "Send WhatsApp message" });
  await expect(write).toContainText("not sent");
  await write.getByLabel("Message").fill("Is Saturday still fine?");
  await write.getByRole("button", { name: "Open in WhatsApp and record" }).click();
  await expect(write).toHaveCount(0);
  expect(await page.evaluate(() => document.body.dataset.opened)).toMatch(
    /^https:\/\/wa\.me\/44770\d+\?text=Is%20Saturday%20still%20fine%3F$/,
  );
  await expect(page.getByRole("tab", { name: "WhatsApp 1" })).toBeVisible();
  // What was typed and closed without sending is gone: every kind of message starts empty, or it would
  // go out unseen with the next email (user 31 Dec 10:26).
  await page.getByRole("button", { name: "Send a WhatsApp message" }).click();
  await write.getByLabel("Message").fill("Only a note to myself");
  await page.keyboard.press("Escape");
  await expect(write).toHaveCount(0);
  await page.getByRole("button", { name: "Send a WhatsApp message" }).click();
  await expect(write.getByLabel("Message")).toHaveValue("");
  await page.keyboard.press("Escape");
  await expect(write).toHaveCount(0);
  const whatsApp = await openTab(page, "WhatsApp");
  await expect(whatsApp).toContainText("WhatsApp is not connected to Cargem.");
  await expect(whatsApp).toContainText("Is Saturday still fine?");

  // All three are on the timeline, oldest first; Messages leaves out what nobody wrote.
  const timeline = await openTab(page, "Timeline");
  const rows = timeline.getByRole("list", { name: "Timeline, oldest first" }).getByRole("listitem");
  await expect(rows.first()).toContainText("Lead created in New Lead");
  await expect(rows.filter({ hasText: "Prefers to be called after five" })).toHaveCount(1);
  await expect(rows.filter({ hasText: "Call logged" })).toContainText("No answer: Left a voicemail");
  await expect(rows.filter({ hasText: "WhatsApp message recorded" })).toContainText("Is Saturday still fine?");
  await shot(page, "lead-workspace-timeline");
  await timeline.getByRole("button", { name: /^Messages/ }).click();
  await expect(page).toHaveURL(/show=messages/);
  await expect(rows.filter({ hasText: "Call logged" })).toHaveCount(0);
  await expect(rows.filter({ hasText: "Is Saturday still fine?" })).toHaveCount(1);

  // Another enquiry from this customer: their details are filled in, and it joins their open lead.
  await enquiries(page).getByRole("button", { name: "New enquiry" }).click();
  const again = page.getByRole("dialog", { name: `New enquiry from Tia Work${stamp}` });
  await expect(again.getByLabel("First name")).toHaveValue("Tia");
  await again.getByLabel("Vehicle registration").fill(`A${stamp.slice(3)}LWS`);
  await again.getByLabel("Source", { exact: true }).selectOption("AUTOTRADER");
  await again.getByRole("button", { name: "Save enquiry" }).click();
  await expect(page.getByText("This customer already has this open lead")).toBeVisible();
  await expect(page).toHaveURL(new RegExp(`/crm/leads/${id}\\?outcome=ATTACHED$`));
  await expect(enquiries(page).getByRole("list", { name: "Other cars" })).toContainText(
    `A${stamp.slice(3)}LWS`,
  );
  await expect(rows.filter({ hasText: "Enquired again from AUTOTRADER" })).toHaveCount(1);

  // Where the enquiries came from looks the same as where the lead is handled, and the customer is
  // changed with a pencil (user 30 Dec 12:15).
  const looks = await customer(page)
    .locator(".lw-chips > *")
    .evaluateAll((chips) =>
      chips.map((chip) => {
        const { font, color, backgroundColor } = getComputedStyle(chip);
        return `${font} ${color} ${backgroundColor} ${chip.getBoundingClientRect().height}`;
      }),
    );
  expect(looks.length).toBeGreaterThan(1);
  expect(new Set(looks).size).toBe(1);
  // How to reach them and what is known about the car are the same text, a line as close to the next
  // (user 30 Dec 12:58).
  const lines = (selector: string) =>
    page.locator(selector).evaluateAll((all) =>
      all.map((line) => {
        const text = [...line.querySelectorAll("span:not(.visually-hidden)")].map((span) => {
          const { fontFamily, fontSize, fontWeight } = getComputedStyle(span);
          return `${fontSize} ${fontWeight} ${fontFamily}`;
        });
        return `${line.getBoundingClientRect().height} ${[...new Set(text)].join()}`;
      }),
    );
  await expect(enquiries(page).getByRole("button", { name: "Other leads on this car 1 open" })).toBeVisible();
  const reach = await lines(".lw-contact .contact-line");
  expect(reach).toHaveLength(3);
  expect(new Set([...reach, ...(await lines(".lw-fact"))]).size).toBe(1);

  await customer(page).getByRole("button", { name: "Edit customer details" }).click();
  const edit = page.getByRole("dialog", { name: "Edit customer details" });
  await expect(edit.getByLabel("First name")).toHaveValue("Tia");
  await edit.getByRole("button", { name: "Cancel" }).click();
  await expect(edit).toHaveCount(0);

  // There is no assistant behind the AI button, and it says so before and after it is pressed.
  const ai = page.getByRole("button", { name: "Ask AI off" });
  await ai.click();
  const off = page.getByRole("dialog", { name: "The AI assistant is off" });
  await expect(off).toContainText("Cargem has no AI assistant yet");
  await off.getByRole("button", { name: "Close" }).click();
  await expect(off).toHaveCount(0);
});

for (const [n, device, width, height] of [
  [5, "a wide desk", 1645, 917],
  [6, "a small desk", 1280, 720],
  [7, "a tablet", 1024, 1366],
] as const)
  test(`every tab fits ${device} and is accessible`, async () => {
    test.setTimeout(60_000);
    await page.setViewportSize({ width, height });
    const id = await lead(page, "Uma", `Fits${stamp}`, n);
    await page.goto(`/crm/leads/${id}`);
    await expect(page.getByRole("heading", { level: 1 })).toHaveText(`Uma Fits${stamp}`);
    const tablet = width < 1100;
    // Side by side on a desk; on a tablet the left side is the first tab and the page scrolls as one.
    await expect(page.getByRole("tab", { name: "Details" })).toHaveCount(tablet ? 1 : 0);
    await expect(customer(page)).toBeVisible();
    await expect(page.getByLabel("Note", { exact: true })).toBeVisible();
    for (const name of ["Timeline", "WhatsApp", "Documents", "Appointments", "Quotes & deals"] as const) {
      await openTab(page, name);
      await page.waitForLoadState("networkidle");
      await expectFitsAndAccessible(page, `${name} on ${device}`);
      await expect(customer(page)).toBeVisible({ visible: !tablet });
    }
    if (tablet) {
      await openTab(page, "Details");
      await expectFitsAndAccessible(page, `Details on ${device}`);
    }
    await stagePill(page).click();
    await expectFitsAndAccessible(page, `the stage menu on ${device}`);
  });
