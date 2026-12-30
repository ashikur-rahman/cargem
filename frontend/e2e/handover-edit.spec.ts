import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * Editing a vehicle handover (ADR-139, client 24 Dec): the Edit button on a handover under the lead's
 * Appointments and in the Diary opens a form that needs a reason; the edit is kept and listed.
 */
const SHOTS = process.env.E2E_SHOTS;

async function signIn(page: Page) {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.admin");
  await page.getByLabel("Password").fill(process.env.E2E_PASSWORD ?? "e2e-crm-password-2026");
  await page
    .getByLabel("Authenticator code")
    .fill(totp(process.env.E2E_TOTP_SECRET ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5"));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
}

test("a handover is edited with a reason, and the edit is kept", async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await signIn(page);

  // A lead to book on: capture one through the API, then book a handover on it tomorrow at 10:00.
  const stamp = Date.now() % 1_000_000;
  const vrm = `HE${String(stamp).padStart(6, "0").slice(0, 2)}EDT`;
  const day = new Date(Date.now() + 86_400_000);
  day.setHours(10, 0, 0, 0);
  const booked = await page.evaluate(
    async ({ stamp, vrm, due }) => {
      const token = decodeURIComponent(
        document.cookie.split("; ").find((c) => c.startsWith("XSRF-TOKEN="))?.split("=")[1] ?? "",
      );
      const headers = { "Content-Type": "application/json", "X-XSRF-TOKEN": token };
      const lead = await fetch("/api/v1/crm/leads", {
        method: "POST",
        headers,
        body: JSON.stringify({
          firstName: "Hana",
          lastName: `Edit${stamp}`,
          phone: `07700 9${String(stamp).padStart(5, "0").slice(0, 5)}`,
          sourceCode: "WEBSITE",
          vehicleRegistration: vrm,
        }),
      }).then((r) => r.json());
      const a = await fetch("/api/v1/crm/activities", {
        method: "POST",
        headers,
        body: JSON.stringify({
          leadPublicId: lead.publicId,
          typeCode: "HANDOVER",
          dueAt: due,
          endsAt: new Date(Date.parse(due) + 3_600_000).toISOString(),
        }),
      }).then((r) => r.json());
      return { lead: lead.publicId as string, id: a.id as number };
    },
    { stamp, vrm, due: day.toISOString() },
  );
  expect(booked.id).toBeGreaterThan(0);

  await page.goto(`/crm/leads/${booked.lead}?tab=appointments`);
  const schedule = page.getByRole("region", { name: "Schedule" });
  await schedule.getByRole("button", { name: "Edit" }).click();
  const dialog = page.getByRole("dialog", { name: "Edit vehicle handover" });
  await expect(dialog.getByText("Not edited yet.")).toBeVisible();
  await dialog.getByLabel("Time start *").fill("11:00");
  await dialog.getByLabel("Time end").fill("12:30");

  // Without a reason it is not saved.
  await dialog.getByRole("button", { name: "Save changes" }).click();
  await expect(dialog.getByRole("alert")).toHaveText("Give a reason for the change.");
  const axe = await new AxeBuilder({ page }).include("dialog[open]").withTags(["wcag2a", "wcag2aa"]).analyze();
  expect(axe.violations.map((v) => v.id)).toEqual([]);

  await dialog.getByLabel("Reason for the change *").fill("Customer running late");
  await dialog.getByRole("button", { name: "Save changes" }).click();
  await expect(dialog).toBeHidden();
  await expect(schedule).toContainText("11:00–12:30");

  // The edit is kept: open it again and read the history.
  await schedule.getByRole("button", { name: "Edit" }).click();
  const history = page.getByRole("region", { name: /Edit history/ });
  await expect(history).toContainText("Edit history (1)");
  await expect(history).toContainText("Reason: Customer running late");
  await expect(history).toContainText("10:00");
  if (SHOTS) await page.getByRole("dialog").screenshot({ path: `${SHOTS}/handover-edit.png` });
  await page.getByRole("dialog").getByRole("button", { name: "Cancel" }).click();
});
