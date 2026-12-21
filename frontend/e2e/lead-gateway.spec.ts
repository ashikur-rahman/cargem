import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * ADR-132: the Lead API gateway page, as the local-only account made by
 * `node e2e/support/seed-e2e-admin.mjs`. With E2E_GATEWAY_POLL=1 it also presses Poll now, which calls
 * the provider configured on the server (the Autotrader sandbox locally), so it is off by default.
 */
const PASSWORD = process.env.E2E_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;
const POLL = process.env.E2E_GATEWAY_POLL === "1";

async function shot(page: Page, name: string) {
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/${name}.png`, fullPage: true });
}

test("an administrator sees the gateway providers, their state and what was received", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.admin");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);

  await page.getByRole("link", { name: "Lead API gateway" }).click();
  await expect(page.getByRole("heading", { name: "Lead API gateway", level: 1 })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Autotrader deals" })).toBeVisible();
  await shot(page, "gateway-1-before");

  if (POLL) {
    const polled = page.waitForResponse(
      (r) => r.url().includes("/poll") && r.request().method() === "POST",
      { timeout: 60_000 },
    );
    await page.getByRole("button", { name: "Poll now" }).click();
    expect((await polled).status()).toBe(200);
    await expect(page.getByRole("button", { name: "Poll now" })).toBeVisible({ timeout: 60_000 });
    await expect(page.getByText(/\d+ listed, \d+ new or changed/)).toBeVisible();
    await shot(page, "gateway-2-after-poll");
  }

  const result = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(
    result.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`),
  ).toEqual([]);
});
