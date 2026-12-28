import { expect, type Page } from "@playwright/test";

/**
 * Answers the pop-up of the stage a lead is moved into (ADR-145) and saves it. The same pop-up opens
 * from the board's arrow, a drag, the lead's page and Move stage on a phone.
 */
export const stagePopUp = (page: Page) =>
  page.getByRole("dialog", { name: /^Move .+ to / });

export async function saveStage(page: Page) {
  await stagePopUp(page).getByRole("button", { name: /^Move to / }).click();
  await expect(stagePopUp(page)).toHaveCount(0);
}

export async function contacted(page: Page, ways: string[] = ["Call"], note?: string) {
  for (const way of ways) await stagePopUp(page).getByRole("checkbox", { name: way }).check();
  if (note) await stagePopUp(page).getByLabel("Note (optional)").fill(note);
  await saveStage(page);
}

export async function paid(page: Page, amount = "99", how = "Card machine") {
  await stagePopUp(page).getByLabel("Deposit amount").fill(amount);
  await stagePopUp(page).getByRole("radio", { name: how }).check();
  await saveStage(page);
}

/** Chooses a day (yyyy-mm-dd, this month or the next) and a time, without saving. */
export async function chooseWhen(page: Page, day: string, time: string) {
  const cell = stagePopUp(page).locator(`[data-day="${day}"]`);
  if ((await cell.count()) === 0)
    await stagePopUp(page).getByRole("button", { name: "Next month" }).click();
  await cell.click();
  await stagePopUp(page).getByLabel("Time", { exact: true }).selectOption(time);
}

export async function booked(page: Page, day: string, time = "10:00") {
  await chooseWhen(page, day, time);
  await saveStage(page);
}

/** A day so many days from now, as yyyy-mm-dd. */
export function dayFromNow(offset: number): string {
  const d = new Date(Date.now() + offset * 86_400_000);
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}
