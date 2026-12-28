import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { freshTotp } from "./support/totp";

/**
 * The theme control (user 28 Dec, ADR-147): four colour schemes and a dark mode switch in the top bar,
 * or on the More page on a phone. The choice applies at once and is kept after a reload.
 * Runs as the local-only user made by `node e2e/support/seed-e2e-user.mjs`.
 */
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";

async function signIn(page: Page) {
  const code = await freshTotp("e2e.sales", TOTP_SECRET);
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.sales");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(code);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
}

/** Colours fade from one scheme to the next; they are only right once that has ended. */
const settled = (page: Page) =>
  page.evaluate(async () => {
    const fades = document
      .getAnimations()
      .filter((a) => a.effect?.getComputedTiming().iterations !== Infinity);
    await Promise.allSettled(fades.map((a) => a.finished));
  });

async function expectAccessible(page: Page, where: string) {
  await settled(page);
  const result = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(
    result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => `${n.target} ${n.failureSummary}`).join(" | ")}`),
    where,
  ).toEqual([]);
}

const canvas = (page: Page) => page.evaluate(() => getComputedStyle(document.body).backgroundColor);

test("a scheme and dark mode apply at once, survive a reload and stay readable", async ({ page }) => {
  test.setTimeout(180_000);
  await signIn(page);
  const html = page.locator("html");
  const dark = page.getByRole("switch", { name: "Dark mode" });
  await expect(page.getByRole("radio", { name: "Teal" })).toBeChecked();
  await expect(dark).toHaveAttribute("aria-checked", "false");

  for (const [name, id] of [["Lime", "lime"], ["Lilac", "lilac"], ["Peach", "peach"], ["Teal", "ocean"]] as const) {
    await page.getByRole("radio", { name }).check();
    await expect(html).toHaveAttribute("data-palette", id);
    const light = await canvas(page);
    await dark.click();
    await expect(html).toHaveAttribute("data-theme", "dark");
    expect(await canvas(page)).not.toBe(light);

    for (const path of ["/dashboard", "/crm/leads", "/crm/leads/board", "/crm/reports"]) {
      await page.goto(path);
      await expect(html).toHaveAttribute("data-palette", id);
      await expect(html).toHaveAttribute("data-theme", "dark");
      await expect(page.getByRole("heading", { level: 1 }).first()).toBeVisible();
      await page.waitForLoadState("networkidle");
      await expectAccessible(page, `${id} dark ${path}`);
    }

    // Paper is always light.
    await page.emulateMedia({ media: "print" });
    expect(await canvas(page)).toBe(light);
    await page.emulateMedia({ media: "screen" });

    await dark.click();
    await expect(html).toHaveAttribute("data-theme", "light");
    await expectAccessible(page, `${id} light`);
  }
});

test("on a phone the control is on the More page", async ({ page }) => {
  // A second sign-in may have to wait for the next authenticator code.
  test.setTimeout(90_000);
  await page.setViewportSize({ width: 390, height: 844 });
  await signIn(page);
  await expect(page.getByRole("switch", { name: "Dark mode" })).toHaveCount(0);
  await page.getByRole("navigation", { name: "Main" }).getByRole("link", { name: "More" }).click();
  await page.getByRole("radio", { name: "Lilac" }).check();
  await page.getByRole("switch", { name: "Dark mode" }).click();
  await page.reload();
  await expect(page.locator("html")).toHaveAttribute("data-palette", "lilac");
  await expect(page.getByRole("switch", { name: "Dark mode" })).toHaveAttribute("aria-checked", "true");
  await expectAccessible(page, "More, lilac dark");
});
