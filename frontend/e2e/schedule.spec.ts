import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { openTab, scheduleButton } from "./support/lead-page";
import { totp } from "./support/totp";

/**
 * ADR-137 (user 21 Dec 16:25): Schedule and the shared diary. A salesperson books a test drive
 * from the lead page (the customer and their car filled in); reception sees it in the Diary, marks
 * the customer arrived, opens the customer's profile and books a meeting for the salesperson; the
 * salesperson sees "Customer arrived" until they press Seen. Local-only accounts from
 * `seed-e2e-reception.mjs`.
 */
const PASSWORD = process.env.E2E_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

const lastStep = new Map<string, number>();

async function signIn(page: Page, username: string) {
  // A code is accepted once per account: wait for a fresh one when this account used this one.
  const step = () => Math.floor(Date.now() / 30_000);
  if (lastStep.get(username) === step()) {
    await page.waitForTimeout(30_000 - (Date.now() % 30_000) + 500);
  }
  await page.context().clearCookies();
  await page.goto("/login");
  await page.getByLabel("Username or email").fill(username);
  await page.getByLabel("Password").fill(PASSWORD);
  lastStep.set(username, step());
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
}

function day(offset: number): string {
  const d = new Date(Date.now() + offset * 86_400_000);
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

async function expectNoAxeViolations(page: Page, selector: string) {
  const result = await new AxeBuilder({ page }).include(selector).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`)).toEqual([]);
}

async function shot(page: Page, name: string) {
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/${name}.png`, fullPage: false });
}

test("book from the lead, see it in the diary, mark the customer arrived, alert the salesperson", async ({ page }) => {
  test.setTimeout(150_000);
  await page.setViewportSize({ width: 1440, height: 900 });
  const run = Date.now().toString().slice(-6);
  const vrm = `SD${run}`;
  const last = `Sched${run}`;
  const tomorrow = day(1);

  // A salesperson takes an enquiry and books a test drive from the lead page.
  await signIn(page, "e2e.exec");
  await page.goto("/crm/leads/new");
  await page.getByLabel("First name").fill("John");
  await page.getByLabel("Last name").fill(last);
  await page.getByLabel("Email").fill(`john.${run}@example.com`);
  await page.getByLabel("Vehicle registration").fill(vrm);
  await page.getByLabel("Source", { exact: true }).selectOption({ index: 1 });
  await page.getByRole("button", { name: "Save enquiry" }).click();
  await expect(page.getByRole("heading", { name: `John ${last}`, level: 1 })).toBeVisible();

  // The Schedule button is at the top of the page, whichever tab is open; nothing is booked yet.
  const appointments = await openTab(page, "Appointments");
  await expect(appointments).toContainText("Nothing booked.");
  await openTab(page, "Timeline");
  await scheduleButton(page).click();
  const dialog = page.getByRole("dialog");
  await expect(dialog.getByRole("heading", { name: "Schedule" })).toBeVisible();
  await expect(dialog.getByRole("radio", { name: "Meeting" })).toBeChecked();
  await expect(dialog.getByLabel("Event title")).toBeVisible();
  await shot(page, "1-schedule-meeting");

  await dialog.getByRole("radio", { name: "Test Drive / Viewing" }).check();
  await expect(dialog.getByLabel("Event title")).toHaveCount(0);
  await expect(dialog.getByRole("combobox", { name: "Vehicle *" })).toHaveValue(vrm);
  await dialog.getByLabel("Date *").fill(tomorrow);
  await dialog.getByLabel("Time start *").selectOption("10:00");
  await expect(dialog.getByLabel("Time end *")).toHaveValue("10:30");
  await dialog.getByLabel("Description").fill("Bring driving licence");
  await shot(page, "2-schedule-test-drive");
  await expectNoAxeViolations(page, "dialog");
  await dialog.getByRole("button", { name: "Book test drive / viewing" }).click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  // The tab counts it, and lists it.
  await expect(page.getByRole("tab", { name: "Appointments 1" })).toBeVisible();
  await openTab(page, "Appointments");
  await expect(appointments.getByText("Test Drive / Viewing").first()).toBeVisible();
  await expect(appointments.getByText(vrm)).toBeVisible();

  // The Task tab asks for a title and a single time.
  await scheduleButton(page).click();
  await page.getByRole("dialog").getByRole("radio", { name: "Task" }).check();
  await expect(page.getByRole("dialog").getByLabel("Task title *")).toBeVisible();
  await expect(page.getByRole("dialog").getByLabel("Time *")).toBeVisible();
  await expect(page.getByRole("dialog").getByLabel("Time end *")).toHaveCount(0);
  await shot(page, "3-schedule-task");
  await page.getByRole("dialog").getByRole("button", { name: "Cancel" }).click();

  // Reception sees it in the diary and marks the customer arrived.
  await signIn(page, "e2e.reception");
  await page.getByRole("link", { name: "Diary" }).click();
  await expect(page.getByRole("heading", { name: "Diary", level: 1 })).toBeVisible();
  await page.goto(`/crm/diary?date=${tomorrow}`);
  const entry = page.locator("li.diary-entry", { hasText: `John ${last}` });
  await expect(entry).toContainText("Test Drive / Viewing");
  await expect(entry).toContainText("10:00–10:30");
  await expect(entry).toContainText(vrm);
  await expectNoAxeViolations(page, "main");
  await shot(page, "4-diary-week");
  await entry.getByRole("button", { name: "Customer arrived" }).click();
  await expect(entry.getByText(/^Arrived/)).toBeVisible();
  await shot(page, "5-diary-arrived");

  // Reception opens the profile, where missing details can be filled in, and books a meeting.
  await entry.getByRole("link", { name: `John ${last}` }).click();
  await expect(page.getByRole("heading", { name: `John ${last}`, level: 1 })).toBeVisible();
  await expect(page.getByRole("button", { name: /Edit details|Add missing details/ })).toBeVisible();
  await page.goto(`/crm/diary?date=${tomorrow}`);
  await page.getByRole("button", { name: "New booking" }).click();
  const booking = page.getByRole("dialog");
  await booking.getByLabel("Customer *").fill(last);
  await booking.getByRole("button", { name: new RegExp(`John ${last}`) }).click();
  await booking.getByLabel("Event title").fill("Finance chat");
  await booking.getByLabel("Date *").fill(tomorrow);
  await booking.getByLabel("Time start *").selectOption("14:00");
  await booking.getByLabel("With").selectOption({ label: "E2E Executive" });
  await shot(page, "6-diary-new-booking");
  await booking.getByRole("button", { name: "Create event" }).click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await expect(page.locator("li.diary-entry", { hasText: "Finance chat" }).filter({ hasText: last })).toContainText("14:00–15:00");

  // A walk-in who is not a customer yet: reception adds them while booking, and a note is a task in
  // the diary (user 21 Dec 16:55, ADR-138).
  const walkIn = `Walkin${run}`;
  await page.getByRole("button", { name: "New booking" }).click();
  const note = page.getByRole("dialog");
  await note.getByLabel("Customer *").fill(`Mary ${walkIn}`);
  await expect(note.getByText("No customer found.")).toBeVisible();
  await note.getByRole("button", { name: "New walk-in customer" }).click();
  await expect(note.getByLabel("First name")).toHaveValue("Mary");
  await expect(note.getByLabel("Last name")).toHaveValue(walkIn);
  // John's email offers John. Changed to Mary's, he is gone at once, and nothing can be saved until
  // hers has been looked up (user 31 Dec 10:26).
  await note.getByLabel("Email").fill(`john.${run}@example.com`);
  await expect(note.getByRole("button", { name: "Use this customer" })).toBeEnabled();
  await expect(note.getByLabel("First name")).toHaveValue("John");
  let answer = () => {};
  const held = new Promise<void>((resolve) => (answer = resolve));
  await page.route("**/api/v1/crm/customers/match", async (route) => {
    await held;
    await route.continue();
  });
  await note.getByLabel("Email").fill(`mary.${run}@example.com`);
  await expect(note.getByRole("button", { name: "Checking…" })).toBeDisabled();
  await expect(note.getByRole("button", { name: "Use this customer" })).toHaveCount(0);
  answer();
  await expect(note.getByRole("button", { name: "Add customer" })).toBeEnabled();
  await page.unroute("**/api/v1/crm/customers/match");
  await expect(note.getByLabel("First name")).toHaveValue("Mary");
  await note.getByLabel("Mobile").fill(`07700 9${String(run).slice(-5).padStart(5, "0")}`);
  await note.getByRole("button", { name: "Add customer" }).click();
  await expect(note.getByText(`Mary ${walkIn}`)).toBeVisible();
  await note.getByRole("radio", { name: "Note" }).check();
  await note.getByLabel("Date *").fill(tomorrow);
  await note.getByLabel("Time *").selectOption("11:00");
  await note.getByLabel("Note *").fill("Wants a call about part exchange");
  // A walk-in has no salesperson yet, so reception says who the note is for: anyone who uses the diary.
  await note.getByLabel("With").selectOption({ label: "E2E Reception" });
  await shot(page, "6b-walk-in-note");
  await expectNoAxeViolations(page, "dialog");
  await note.getByRole("button", { name: "Save note" }).click();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  const noteEntry = page.locator("li.diary-entry", { hasText: `Mary ${walkIn}` });
  await expect(noteEntry).toContainText("Task");
  await expect(noteEntry).toContainText("Note");

  // The salesperson is told the customer is here until they press Seen.
  await signIn(page, "e2e.exec");
  const alert = page.locator(".arrival-banner", { hasText: `John ${last}` });
  await expect(alert).toContainText("Customer arrived");
  await shot(page, "7-arrival-alert");
  await alert.getByRole("button", { name: "Seen" }).click();
  await expect(alert).toHaveCount(0);

  // Logistics shares the diary but not the customer's profile (ADR-138).
  await signIn(page, "e2e.logistics");
  await page.getByRole("link", { name: "Diary" }).click();
  await page.goto(`/crm/diary?date=${tomorrow}`);
  const seenByLogistics = page.locator("li.diary-entry", { hasText: `John ${last}` });
  await expect(seenByLogistics.first()).toBeVisible();
  await expect(seenByLogistics.getByRole("link", { name: `John ${last}` })).toHaveCount(0);
  await expect(page.getByRole("link", { name: "Leads" })).toHaveCount(0);
  await shot(page, "8-logistics-diary");
});
