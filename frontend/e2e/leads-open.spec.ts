import { expect, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * Clicking Leads (user 31 Dec): the board or the list, whichever the person chose, opens straight
 * away, without the other one being drawn first; the list can still be chosen on the switch.
 */
test("Leads in the menu opens the person's own view at once", async ({ page }) => {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.sales");
  await page.getByLabel("Password").fill(process.env.E2E_PASSWORD ?? "e2e-crm-password-2026");
  await page
    .getByLabel("Authenticator code")
    .fill(totp(process.env.E2E_TOTP_SECRET ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5"));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);

  const menu = page.getByRole("navigation", { name: "Main" });
  const opensAs = page.getByLabel("Opens as");
  const saved = () =>
    page.waitForResponse((r) => r.url().endsWith("/crm/preferences") && r.request().method() === "PUT");

  await menu.getByRole("link", { name: "Leads" }).click();
  const before = await opensAs.inputValue();
  if (before !== "BOARD") await Promise.all([saved(), opensAs.selectOption("BOARD")]);

  // Note whether the list's table is ever drawn on the way to the board.
  await menu.getByRole("link", { name: "My day" }).click();
  await page.evaluate(() => {
    const w = window as unknown as { listDrawn: boolean };
    w.listDrawn = false;
    new MutationObserver(() => {
      if (document.querySelector(".leads-table")) w.listDrawn = true;
    }).observe(document.body, { childList: true, subtree: true });
  });
  await menu.getByRole("link", { name: "Leads" }).click();
  await expect(page).toHaveURL(/\/crm\/leads\/board$/);
  await expect(page.locator(".board-card").first()).toBeVisible();
  expect(await page.evaluate(() => (window as unknown as { listDrawn: boolean }).listDrawn)).toBe(false);

  // The switch still opens the list, and a list kept as the default stays the list.
  await page.getByRole("navigation", { name: "Lead views" }).getByRole("link", { name: "List" }).click();
  await expect(page.locator(".leads-table")).toBeVisible();
  await Promise.all([saved(), opensAs.selectOption("LIST")]);
  await menu.getByRole("link", { name: "My day" }).click();
  await menu.getByRole("link", { name: "Leads" }).click();
  await expect(page).toHaveURL(/\/crm\/leads$/);
  await expect(page.locator(".leads-table")).toBeVisible();

  if (before !== "LIST") await Promise.all([saved(), opensAs.selectOption(before)]);
});
