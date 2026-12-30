import { expect, type Locator, type Page } from "@playwright/test";

/**
 * The parts of a lead's page as a person finds them (ADR-158): the pills in the bar, the tabs on the
 * right, the customer and the cars on the left. The specs go through these, so a change of the
 * page's layout is a change here.
 */

/** Where the lead stands: "New Lead 3 days", "Won" or "Lost: Bought elsewhere". */
export const stagePill = (page: Page): Locator => page.locator(".lw-pills .pill").first();

export async function stageMenu(page: Page): Promise<Locator> {
  await stagePill(page).click();
  return page.getByRole("group", { name: /^(Move to another stage|This lead is closed)$/ });
}

/** Presses a stage in the menu; what the stage asks for opens next (stage-pop-ups.ts). */
export async function moveTo(page: Page, stage: string) {
  await (await stageMenu(page)).getByRole("button", { name: stage, exact: true }).click();
}

export async function markLost(page: Page) {
  await (await stageMenu(page)).getByRole("button", { name: "Mark lost" }).click();
  const dialog = page.getByRole("dialog", { name: /^Mark lost/ });
  await dialog.getByLabel("Reason").selectOption({ index: 1 });
  await dialog.getByRole("button", { name: "Mark lost" }).click();
  await expect(stagePill(page)).toContainText(/^Lost: /);
}

export const salesperson = (page: Page, name: string): Locator =>
  page.locator(".lw-pills").getByText(`Salesperson: ${name}`);

export async function assignTo(page: Page, name: string) {
  await page.getByRole("button", { name: /^Salesperson: / }).click();
  const panel = page.getByRole("group", { name: "Assign this lead" });
  await panel.getByLabel("Salesperson").selectOption({ label: name });
  await panel.getByRole("button", { name: "Assign" }).click();
  await expect(salesperson(page, name)).toBeVisible();
}

type Tab = "Details" | "Timeline" | "WhatsApp" | "Documents" | "Appointments" | "Quotes & deals";

/** Opens a tab and returns what it shows. */
export async function openTab(page: Page, tab: Tab): Promise<Locator> {
  const name = new RegExp(`^${tab}`);
  await page.getByRole("tab", { name }).click();
  return page.getByRole("tabpanel", { name });
}

/** The History dialog, from the button on the Timeline tab. */
export async function openHistory(page: Page): Promise<Locator> {
  await page.getByRole("button", { name: /^Show History/ }).click();
  return page.getByRole("dialog", { name: "History" });
}

export const customer = (page: Page): Locator =>
  page.getByRole("region", { name: "Customer profile" });

/** The customer's name, which opens their own page. */
export const customerLink = (page: Page): Locator =>
  customer(page).locator("a[href^='/crm/customers/']");

/** The lead's cars with their reservations, and the customer's other enquiries. */
export const enquiries = (page: Page): Locator =>
  page.getByRole("region", { name: "Enquiries", exact: true });

export async function saveNote(page: Page, text: string) {
  await page.getByLabel("Note", { exact: true }).fill(text);
  await page.getByRole("button", { name: "Save note" }).click();
  await expect(page.getByRole("list", { name: "Notes, newest first" })).toContainText(text);
}

/** The Schedule button among the quick actions at the top. */
export const scheduleButton = (page: Page): Locator =>
  page.getByRole("group", { name: "Quick actions" }).getByRole("button", { name: "Schedule" });
