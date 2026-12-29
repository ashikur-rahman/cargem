import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import {
  assignTo,
  customer,
  enquiries,
  moveTo,
  openHistory,
  openTab,
  salesperson,
  saveNote,
  scheduleButton,
  stageMenu,
  stagePill,
} from "./support/lead-page";
import { contacted, paid } from "./support/stage-pop-ups";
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

test("capture an enquiry, work it on the board and lead page, email it, win it and hide it", async ({
  page,
}) => {
  // The whole CRM path with an axe check on every screen takes about 40 seconds.
  test.setTimeout(90_000);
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
  await page.getByLabel("Email").fill(`avery.${run}@example.com`);
  await page.getByLabel("Phone").fill(`07700 9${run}`);
  await page.getByLabel("Vehicle registration").fill("TY14MAZ");
  await page.getByLabel("Source", { exact: true }).selectOption("WEBSITE");
  await page.getByRole("button", { name: "Save enquiry" }).click();

  // The lead page: created, assigned to its creator, with its history.
  await expect(page.getByRole("heading", { name, level: 1 })).toBeVisible();
  await expect(page.getByText("New lead created.")).toBeVisible();
  await expect(salesperson(page, "E2E Sales")).toBeVisible();
  // On the left: the registration as a plate and the source as a tag.
  await expect(enquiries(page).getByText("TY14MAZ")).toBeVisible();
  await expect(customer(page).getByText("Source: WEBSITE")).toBeVisible();
  await expectNoAxeViolations(page);
  const leadUrl = page.url().replace(/\?.*$/, "");

  // The list and the board both show it.
  await page.goto("/crm/leads");
  await expect(page.getByRole("link", { name })).toBeVisible();
  await expectNoAxeViolations(page);
  await page.getByRole("navigation", { name: "Lead views" }).getByRole("link", { name: "Board" }).click();
  await expect(page).toHaveURL(/\/crm\/leads\/board/);
  // By name: among many leads a new one is not in the first cards drawn (longest in stage first).
  await page.getByPlaceholder("Name, phone or registration").fill(name);
  const card = page.getByRole("listitem").filter({ has: page.getByRole("link", { name }) });
  await expect(card).toBeVisible();
  // The salesperson beside the registration, by the first four letters of the first name; the whole
  // name on hover and for screen readers (user 28 Dec 14:48).
  await expect(card.getByTitle("E2E Sales")).toHaveText("E2EAssigned to E2E Sales");
  // New Lead cards start collapsed (client 21 Dec); the details open with the small toggle.
  await expect(card.getByText("Follow-up")).toBeHidden();
  await card.getByRole("button", { name: `Show details for ${name}` }).click();
  await expect(card.getByText("Follow-up")).toBeVisible();
  await expectNoAxeViolations(page);

  // A New Lead card has only the forward arrow (client 18 Dec); it lands in the next column.
  await expect(card.getByRole("button", { name: /^Move back/ })).toHaveCount(0);
  await card.getByRole("button", { name: "Move on to Commu. Started" }).click();
  await contacted(page, ["Call"], "Wants a finance quote");
  const qualified = page.getByRole("region", { name: "Commu. Started" });
  await expect(qualified.getByRole("link", { name })).toBeVisible();
  const moved = qualified.getByRole("listitem").filter({ has: page.getByRole("link", { name }) });
  await expect(moved.getByRole("button", { name: /^Move back/ })).toHaveCount(0);

  // The customer made from the enquiry, with the enquiry on it.
  await page.goto(leadUrl);
  await page.getByRole("link", { name: "Open customer" }).click();
  await expect(page.getByRole("heading", { name, level: 1 })).toBeVisible();
  await expect(page.getByText("1 open enquiry")).toBeVisible();
  await expect(page.getByRole("cell", { name: "Commu. Started" })).toBeVisible();
  await expectNoAxeViolations(page);

  // A Sales Manager fills in the address and adds a second phone (ADR-104).
  await page.getByRole("button", { name: "Edit details" }).click();
  const editDialog = page.getByRole("dialog", { name: "Edit customer details" });
  await editDialog.getByLabel("Address line 1").fill("1 High Street");
  await editDialog.getByLabel("Postcode", { exact: true }).fill("RM13 8AA");
  await expectNoAxeViolations(page);
  await editDialog.getByRole("button", { name: "Save details" }).click();
  await expect(editDialog).toBeHidden();
  await expect(page.getByText("1 High Street, RM13 8AA")).toBeVisible();
  await page.getByLabel("Label").selectOption("WORK");
  await page.getByLabel("Phone number").fill(`020 7${run}0`);
  await page.getByRole("button", { name: "Add", exact: true }).click();
  await expect(
    page.getByRole("list", { name: "Other phones and emails" }).getByText(`+44207${run}0`),
  ).toBeVisible();
  // Both changes are listed on the customer: who and what, never the values (EP-CUST-006).
  const changesCard = page.getByRole("region", { name: "Changes" });
  await expect(changesCard.getByText("Added a phone number")).toBeVisible();
  await expect(changesCard.getByText("Changed address")).toBeVisible();
  await expect(changesCard.getByText("by E2E Sales").first()).toBeVisible();
  await expectNoAxeViolations(page);
  await expectNoAxeViolations(page);

  // Back on the lead page: the move is in the history; comment on it.
  await page.goto(leadUrl);
  // The history opens from its button on the Timeline tab (client 18 Dec, ADR-158).
  const history = await openHistory(page);
  await expect(history.getByText("Contacted by call: Wants a finance quote")).toBeVisible();
  await expect(
    history.getByRole("listitem").filter({ hasText: "Customer details" }).filter({ hasText: "Changed address" }),
  ).toBeVisible();
  await expectNoAxeViolations(page);
  await history.getByRole("button", { name: "Close" }).click();
  await saveNote(page, "Called, will visit on Saturday");
  const timeline = page.getByRole("tabpanel", { name: "Timeline" });
  await expect(timeline.getByText("Called, will visit on Saturday")).toBeVisible();

  // Email needs the salesperson's own address: the dialog says so and links to My profile.
  await page.getByRole("button", { name: "Send an email" }).click();
  await expect(page.getByRole("dialog").getByText(/no email address on your account/)).toBeVisible();
  await expectNoAxeViolations(page);
  await page.getByRole("dialog").getByRole("link", { name: "Add it in My profile" }).click();
  await expect(page.getByRole("heading", { name: "My profile", level: 1 })).toBeVisible();
  await expectNoAxeViolations(page);
  await page.getByLabel("Email", { exact: true }).fill(`e2e.sales.${run}@example.test`);
  await page.locator("#profile-email-password").fill(PASSWORD);
  await page.getByRole("button", { name: "Save email" }).click();
  await expect(page.getByText("Email saved.")).toBeVisible();

  // Now the email goes from that address (locally it lands in Mailpit, never outside).
  await page.goto(leadUrl);
  await page.getByRole("button", { name: "Send an email" }).click();
  const dialog = page.getByRole("dialog");
  await expect(dialog.getByText(`<e2e.sales.${run}@example.test>`)).toBeVisible();
  await dialog.getByLabel("Subject").fill("Your enquiry");
  // The editor's toolbar formats the text; the email and the conversation keep the formatting.
  const editor = dialog.getByRole("textbox", { name: "Message" });
  await editor.click();
  await dialog.getByRole("button", { name: "Bold" }).click();
  await page.keyboard.type("Hello Avery");
  await dialog.getByRole("button", { name: "Bold" }).click();
  await page.keyboard.type(", thank you for your enquiry.");
  await expect(dialog.getByRole("button", { name: "Bold" })).toHaveAttribute("aria-pressed", "false");
  await expectNoAxeViolations(page);
  await dialog.getByRole("button", { name: "Send email" }).click();
  // The timeline has its first lines and what became of it; the whole email opens with its formatting.
  const sent = timeline.getByRole("listitem").filter({ hasText: "Your enquiry" });
  await expect(sent).toContainText("Hello Avery, thank you for your enquiry.");
  await expect(sent.getByText(/^Email (being sent|sent|not sent)$/)).toBeVisible();
  await sent.getByRole("button", { name: /^View email/ }).click();
  const email = page.getByRole("dialog", { name: "Your enquiry" });
  await expect(email.locator("strong", { hasText: "Hello Avery" })).toBeVisible();
  await expect(email.getByText(/^(Sending|Sent|Not sent)/)).toBeVisible();
  await expectNoAxeViolations(page);
  // Reply answers under the same subject; left without sending, nothing of it stays for the next email.
  await email.getByRole("button", { name: "Reply" }).click();
  await expect(dialog.getByLabel("Subject")).toHaveValue("Re: Your enquiry");
  await dialog.getByRole("button", { name: "Close" }).click();
  await page.getByRole("button", { name: "Send an email" }).click();
  await expect(dialog.getByLabel("Subject")).toHaveValue("");
  await dialog.getByRole("button", { name: "Close" }).click();

  // Unassign it; the history says so.
  await assignTo(page, "Unassigned");
  await openHistory(page);
  await expect(history.getByRole("listitem").filter({ hasText: "Unassigned" })).toBeVisible();
  await history.getByRole("button", { name: "Close" }).click();

  // Won stays on the board until a manager hides it; hidden leads are found with the check box.
  // Won asks for the deposit it needs (ADR-148).
  await moveTo(page, "Won / Sold");
  await paid(page, "401");
  await expect(stagePill(page)).toHaveText("Won");
  await page.goto("/crm/leads/board");
  const wonColumn = page.getByRole("region", { name: "Won / Sold" });
  await expect(wonColumn.getByRole("link", { name })).toBeVisible();
  await wonColumn.getByRole("link", { name }).click();
  await (await stageMenu(page)).getByRole("button", { name: "Hide from board" }).click();
  await expect(page.getByText("Hidden from board")).toBeVisible();
  await expectNoAxeViolations(page);
  await page.goto("/crm/leads");
  await expect(page.getByRole("link", { name })).toHaveCount(0);
  await page.getByLabel("Show hidden leads").check();
  await expect(page.getByRole("link", { name })).toBeVisible();
  await page.getByLabel("Source").selectOption("WEBSITE");
  await expect(page).toHaveURL(/source=WEBSITE/);
  await expectNoAxeViolations(page);

  // Follow-ups (ADR-106), booked through Schedule (ADR-137): a follow-up call already due on the
  // lead; the reminder appears; My day lists it. The button is at the top of the lead's page and what
  // is booked is on its Appointments tab (ADR-158).
  await page.goto(leadUrl);
  await scheduleButton(page).click();
  const booking = page.getByRole("dialog");
  await booking.getByRole("radio", { name: "Follow-up call" }).check();
  await booking.getByLabel("What is the call about?").fill(`Call back ${run}`);
  const yesterday = new Date(Date.now() - 24 * 60 * 60 * 1000);
  const pad = (n: number) => String(n).padStart(2, "0");
  await booking
    .getByLabel("Date *")
    .fill(`${yesterday.getFullYear()}-${pad(yesterday.getMonth() + 1)}-${pad(yesterday.getDate())}`);
  await booking.getByLabel("Time *").selectOption("09:00");
  await booking.getByRole("button", { name: "Schedule call" }).click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await expect(page.getByRole("tab", { name: /^Appointments/ })).toContainText("1 overdue");
  await openTab(page, "Appointments");
  const followUps = page.getByRole("region", { name: "Schedule" });
  await expect(followUps.getByRole("list", { name: "Booked" }).getByText(`Call back ${run}`)).toBeVisible();
  await expect(followUps.getByText(/^Overdue/)).toBeVisible();
  await expectNoAxeViolations(page);
  // The sidebar link; a reminder banner may also link to My day.
  await page.getByRole("navigation", { name: "Main" }).getByRole("link", { name: "My day" }).click();
  await expect(page.getByRole("heading", { name: "My day", level: 1 })).toBeVisible();
  // The reminder is in the bell beside the user's name (client 22 Dec), unread until marked.
  await page.getByRole("button", { name: /^Notifications, \d+ unread$/ }).click();
  const panel = page.getByRole("region", { name: "Notifications" });
  await expect(panel.getByText(`Call back ${run}`)).toBeVisible();
  await expectNoAxeViolations(page);
  await panel.getByRole("button", { name: `Mark as read: Call back ${run}` }).click();
  await expect(panel.getByRole("button", { name: `Mark as read: Call back ${run}` })).toHaveCount(0);
  await page.keyboard.press("Escape");
  await expect(panel).toHaveCount(0);
  const today = page.getByRole("region", { name: "Overdue and today" });
  const row = today.getByRole("row").filter({ hasText: `Call back ${run}` });
  await expect(row).toBeVisible();
  await expectNoAxeViolations(page);
  await row.getByRole("button", { name: "Done" }).click();
  await expect(today.getByText(`Call back ${run}`)).toHaveCount(0);

  // Default Leads view (ADR-105): choose the board, Leads then opens as the board; put it back.
  await page.goto("/crm/leads");
  await page.getByLabel("Opens as").selectOption("BOARD");
  await expect(page.getByLabel("Opens as")).toHaveValue("BOARD");
  await page.getByRole("link", { name: "Leads", exact: true }).click();
  await expect(page).toHaveURL(/\/crm\/leads\/board$/);
  await page.getByLabel("Opens as").selectOption("LIST");
  await expect(page.getByLabel("Opens as")).toHaveValue("LIST");

  // Automatic assignment (ADR-103): the page a Sales Manager uses to switch it on or off.
  await page.getByRole("link", { name: "Lead assignment" }).click();
  await expect(page.getByRole("heading", { name: "Lead assignment" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Salespeople who can receive leads" })).toBeVisible();
  await expect(page.getByLabel("Open-lead limit")).toHaveValue(/\d+/);
  await expect(page.getByRole("button", { name: /Switch (on|off)/ })).toBeVisible();
  await expectNoAxeViolations(page);

  // Quiet lead sources (ADR-107): a 6-hour window on eBay makes it quiet; Leads warns; back to default.
  const sources = page.getByRole("region", { name: "Lead sources" });
  await expect(sources).toBeVisible();
  await sources.getByLabel("Warn after, eBay").selectOption("6");
  const ebayRow = sources.getByRole("row").filter({ hasText: "eBay" });
  await expect(ebayRow.getByText("Quiet")).toBeVisible();
  await expectNoAxeViolations(page);
  await page.getByRole("link", { name: "Leads", exact: true }).click();
  await expect(page.getByRole("status").filter({ hasText: /gone quiet/ })).toContainText("eBay");
  await page.goto("/crm/assignment");
  await page.getByRole("region", { name: "Lead sources" }).getByLabel("Warn after, eBay").selectOption("");
  await expect(
    page.getByRole("region", { name: "Lead sources" }).getByLabel("Warn after, eBay"),
  ).toHaveValue("");

  // Source weight (ADR-053): a manager changes it in the same table, and it is kept.
  const weight = page.getByRole("region", { name: "Lead sources" }).getByLabel("Weight, eBay");
  const original = await weight.inputValue();
  await weight.selectOption("4");
  await page.reload();
  await expect(page.getByRole("region", { name: "Lead sources" }).getByLabel("Weight, eBay")).toHaveValue("4");
  await page.getByRole("region", { name: "Lead sources" }).getByLabel("Weight, eBay").selectOption(original);
  await expect(page.getByRole("region", { name: "Lead sources" }).getByLabel("Weight, eBay")).toHaveValue(original);
});
