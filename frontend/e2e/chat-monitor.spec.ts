import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * TST-CHAT-006 (ADR-127): the System Administrator's read-only monitoring panel. Run after chat.spec.ts,
 * as the local-only account made by `node e2e/support/seed-e2e-admin.mjs`.
 */
const PASSWORD = process.env.E2E_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

async function shot(page: Page, name: string) {
  if (SHOTS)
    await page.screenshot({ path: `${SHOTS}/${name}.png`, fullPage: false });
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

test("a system administrator reads conversations and searches messages, and nothing can be changed", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.admin");
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);

  await page.getByRole("link", { name: "Chat monitoring" }).click();
  await expect(
    page.getByRole("heading", { name: "Chat monitoring", level: 1 }),
  ).toBeVisible();
  await expect(page.getByText("recorded in the audit log")).toBeVisible();
  await page.getByLabel("Type").selectOption("GROUP");
  await expect(
    page.getByRole("cell", { name: /Rainham team/ }).first(),
  ).toBeVisible();
  await expectNoAxeViolations(page);
  await shot(page, "monitor-1-conversations");

  await page.getByRole("button", { name: "Open" }).first().click();
  await expect(
    page.getByRole("heading", { name: "Membership history" }),
  ).toBeVisible();
  await expect(page.getByText(/Group hello \d+/).first()).toBeVisible();
  await expect(
    page.getByRole("button", { name: /edit|delete|send/i }),
  ).toHaveCount(0);
  await expect(page.getByRole("textbox", { name: "Message" })).toHaveCount(0);
  await expectNoAxeViolations(page);
  await shot(page, "monitor-2-conversation");

  await page.getByRole("button", { name: "← Back to the list" }).click();
  await page.getByRole("button", { name: "Search messages" }).click();
  await page.getByLabel("Words").fill("Group hello");
  await page.getByRole("button", { name: "Search", exact: true }).click();
  await expect(page.getByText(/\d+ messages/)).toBeVisible();
  await shot(page, "monitor-3-search");
});
