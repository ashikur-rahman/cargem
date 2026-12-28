import { expect, test } from "@playwright/test";
import { contacted } from "./support/stage-pop-ups";
import { totp } from "./support/totp";

/**
 * Board order (client 24 Dec, 10:47): each stage opens with the leads that have waited longest
 * first; a card dragged into a stage lands where it was dropped, until the board is loaded again.
 */
test("a stage opens longest-waiting first, and a dropped card stays where it was put", async ({ page }) => {
  await page.setViewportSize({ width: 1600, height: 950 });
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.admin");
  await page.getByLabel("Password").fill(process.env.E2E_PASSWORD ?? "e2e-crm-password-2026");
  await page
    .getByLabel("Authenticator code")
    .fill(totp(process.env.E2E_TOTP_SECRET ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5"));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);

  // Two leads already in Commu. Started, so there is a second card to drop on, then the one to drag.
  const stamp = Date.now() % 1_000_000;
  const name = `Drag Test${stamp}`;
  const moved = await page.evaluate(async (stamp) => {
    const token = decodeURIComponent(
      document.cookie.split("; ").find((c) => c.startsWith("XSRF-TOKEN="))?.split("=")[1] ?? "",
    );
    const post = (path: string, body: object) =>
      fetch(`/api/v1/crm/leads${path}`, {
        method: "POST",
        headers: { "Content-Type": "application/json", "X-XSRF-TOKEN": token },
        body: JSON.stringify(body),
      });
    const add = async (firstName: string, n: number) => {
      const phone = `07700 8${String((stamp + n) % 100_000).padStart(5, "0")}`;
      const made = await post("", { firstName, lastName: `Test${stamp}`, phone, sourceCode: "WEBSITE" });
      return ((await made.json()) as { publicId: string }).publicId;
    };
    const statuses: number[] = [];
    for (const [i, first] of ["Waiting", "Second"].entries()) {
      const id = await add(first, i);
      const details = { stageCode: "QUALIFIED", contact: { channels: ["CALL"] } };
      statuses.push((await post(`/${id}/stage`, details)).status);
    }
    await add("Drag", 2);
    return statuses;
  }, stamp);
  expect(moved).toEqual([200, 200]);

  // New Lead newest first here, so the new card is among the first drawn.
  await page.goto("/crm/leads/board?sort.NEW_LEAD=newest");
  const second = page.locator(".board-column").nth(1);
  await expect(second.getByRole("combobox", { name: /^Sort / })).toHaveValue("stage");
  const hours = await second.locator(".board-card").evaluateAll((cards) =>
    cards.map((c) => {
      const [, n, unit] = c.textContent?.match(/(?:In stage|Stage overdue|Stage due soon)\s*(\d+) (hour|day)/) ?? [];
      return Number(n) * (unit === "day" ? 24 : 1);
    }),
  );
  const known = hours.filter((h) => !Number.isNaN(h));
  expect(known.length).toBeGreaterThan(1);
  expect(known).toEqual([...known].sort((a, b) => b - a));

  // Dropped on the top half of the second card: it lands second.
  const target = second.locator(".board-card").nth(1);
  const box = (await target.boundingBox())!;
  await page.locator(".board-card", { hasText: name }).dragTo(target, {
    targetPosition: { x: box.width / 2, y: 10 },
  });
  await contacted(page);
  await expect(second.locator(".board-card").nth(1)).toContainText(name);

  // Loaded again, the stage sorts by time in stage: a card that just arrived is not first.
  await page.reload();
  await expect(second.locator(".board-card").first()).toBeVisible();
  const names = await second.locator(".board-card .board-card-title").allInnerTexts();
  expect(names.indexOf(name)).not.toBe(0);
});
