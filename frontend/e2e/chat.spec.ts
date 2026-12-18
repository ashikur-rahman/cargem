import AxeBuilder from "@axe-core/playwright";
import { type Browser, expect, type Page, test } from "@playwright/test";
import { photoLikePng } from "./support/png";
import { totp } from "./support/totp";

/**
 * TST-CHAT-006 (M-CHAT, ADR-125…127): a Sales Manager starts a private chat and a group with a Sales
 * Executive; the executive sees the unread count, reads and replies; neither page offers edit or
 * delete. Runs as the local-only accounts made by `node e2e/support/seed-e2e-user.mjs`; their test
 * password and authenticator secret are in that file.
 */
const PASSWORD = process.env.E2E_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET = process.env.E2E_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

async function shot(page: Page, name: string) {
  if (SHOTS)
    await page.screenshot({ path: `${SHOTS}/${name}.png`, fullPage: false });
}

/** Both test accounts share one authenticator secret, and a code is accepted once: wait for a new step. */
let lastStep = 0;
async function nextTotpStep() {
  await expect
    .poll(() => Math.floor(Date.now() / 30_000), {
      timeout: 35_000,
      intervals: [1_000],
    })
    .toBeGreaterThan(lastStep);
}

async function signIn(browser: Browser, username: string): Promise<Page> {
  if (lastStep) await nextTotpStep();
  lastStep = Math.floor(Date.now() / 30_000);
  const context = await browser.newContext({
    viewport: { width: 1440, height: 900 },
  });
  const page = await context.newPage();
  await page.goto("/login");
  await page.getByLabel("Username or email").fill(username);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
  return page;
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

test("a manager messages an executive privately and in a group; the executive reads and replies", async ({
  browser,
}) => {
  test.setTimeout(120_000);
  const run = Date.now().toString().slice(-6);
  const manager = await signIn(browser, "e2e.sales");

  // Private conversation.
  await manager.getByRole("link", { name: /^Chat/ }).click();
  await expect(
    manager.getByRole("heading", { name: "Chat", level: 1 }),
  ).toBeVisible();
  await manager.getByRole("button", { name: "New conversation" }).click();
  const pick = manager.getByRole("dialog", { name: "New conversation" });
  await pick.getByLabel("Search colleagues by name").fill("E2E Exec");
  await pick.getByRole("button", { name: /E2E Executive/ }).click();
  await expect(
    manager.getByRole("heading", { name: "E2E Executive", level: 2 }),
  ).toBeVisible();
  await manager
    .getByLabel("Message", { exact: true })
    .fill(`Private hello ${run}`);
  await manager.getByRole("button", { name: "Send" }).click();
  await expect(
    manager.getByText(`Private hello ${run}`, { exact: true }),
  ).toBeVisible();

  // Group with the executive.
  await manager.getByRole("button", { name: "New group" }).click();
  const group = manager.getByRole("dialog", { name: "New group" });
  await group.getByLabel("Group name").fill(`Rainham team ${run}`);
  await group.getByLabel("Description (optional)").fill("Daily handovers");
  await group.getByLabel("Search colleagues by name").fill("E2E Exec");
  await group.getByRole("button", { name: /E2E Executive/ }).click();
  await expectNoAxeViolations(manager);
  await shot(manager, "chat-1-new-group");
  await group.getByRole("button", { name: "Create group" }).click();
  await expect(
    manager.getByRole("heading", { name: `Rainham team ${run}`, level: 2 }),
  ).toBeVisible();
  await manager
    .getByLabel("Message", { exact: true })
    .fill(`Group hello ${run}`);
  await manager.getByRole("button", { name: "Send" }).click();
  await expect(
    manager.getByText(`Group hello ${run}`, { exact: true }),
  ).toBeVisible();
  // The message box formats text (ADR-100 markup) and Enter sends.
  const box = manager.getByRole("textbox", { name: "Message" });
  await box.click();
  await manager
    .getByRole("toolbar", { name: "Formatting" })
    .getByRole("button", { name: "Bold" })
    .click();
  await manager.keyboard.type(`Keys at reception ${run}`);
  await manager.keyboard.press("Enter");
  await expect(
    manager.locator(".chat-message-body strong", {
      hasText: `Keys at reception ${run}`,
    }),
  ).toBeVisible();
  // Messages are permanent: nothing on the page edits or deletes them.
  await expect(
    manager.getByRole("button", { name: /edit|delete/i }),
  ).toHaveCount(0);
  // Attachments (ADR-131): a large photo is compressed in the browser before it is sent; a PDF goes as it is.
  const photo = photoLikePng(2600, 1800);
  await manager.getByLabel("Attach files").setInputFiles([
    { name: "yard-photo.png", mimeType: "image/png", buffer: photo },
    {
      name: "handover.pdf",
      mimeType: "application/pdf",
      buffer: Buffer.from("%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF"),
    },
  ]);
  const pendingFiles = manager.getByRole("list", { name: "Files to send" });
  await expect(pendingFiles.getByText("yard-photo.jpg")).toBeVisible({
    timeout: 15_000,
  });
  await expect(pendingFiles.getByText(/MB → .*(KB|MB)/)).toBeVisible();
  await expectNoAxeViolations(manager);
  await shot(manager, "chat-2a-files-ready");
  await manager.getByRole("button", { name: "Send" }).click();
  const sentFiles = manager.getByRole("list", { name: "Attachments" }).last();
  await expect(
    sentFiles.getByRole("img", { name: "yard-photo.jpg" }),
  ).toBeVisible();
  await expect(
    sentFiles.getByRole("link", { name: /handover\.pdf/ }),
  ).toBeVisible();
  await expect(pendingFiles).toHaveCount(0);
  await expectNoAxeViolations(manager);
  await shot(manager, "chat-2-group-conversation");

  // The executive sees the unread count, reads the group and replies.
  const exec = await signIn(browser, "e2e.exec");
  await expect(exec.getByRole("link", { name: /^Chat/ })).toContainText(/\d/);
  await expectNoAxeViolations(exec);
  await shot(exec, "chat-0-unread-badge");
  await exec.getByRole("link", { name: /^Chat/ }).click();
  await expect(exec.getByRole("button", { name: "New group" })).toHaveCount(0);
  await exec.getByRole("button", { name: /Unread/ }).click();
  await exec
    .getByRole("button", { name: new RegExp(`Rainham team ${run}`) })
    .click();
  await expect(
    exec.getByText(`Group hello ${run}`, { exact: true }),
  ).toBeVisible();
  await exec.getByLabel("Message", { exact: true }).fill(`Reply ${run}`);
  await exec.getByRole("button", { name: "Send" }).click();
  await expect(exec.getByText(`Reply ${run}`, { exact: true })).toBeVisible();
  await exec.getByRole("button", { name: "Group info" }).click();
  const info = exec.getByRole("dialog", { name: `Rainham team ${run}` });
  await expect(info.getByText("Members (2)")).toBeVisible();
  await expect(info.getByRole("button", { name: "Remove" })).toHaveCount(0);
  await expectNoAxeViolations(exec);
  await shot(exec, "chat-3-group-info-executive");
  await info.getByRole("button", { name: "Close" }).click();

  // The manager sees the reply arrive without reloading (polling, ADR-126) and that it was read.
  await expect(manager.getByText(`Reply ${run}`, { exact: true })).toBeVisible({
    timeout: 15_000,
  });
  await expect(manager.getByText("Read by 1").first()).toBeVisible({
    timeout: 15_000,
  });
  await expectNoAxeViolations(manager);
  await shot(manager, "chat-4-reply-arrives");

  // Monitoring is not offered to a Sales Manager, and the route refuses.
  await expect(
    manager.getByRole("link", { name: "Chat monitoring" }),
  ).toHaveCount(0);
  await manager.goto("/admin/chat-monitor");
  await expect(manager).toHaveURL(/\/403/);
});
