import { expect, type Page, test } from "@playwright/test";
import { paid, stagePopUp } from "./support/stage-pop-ups";
import { freshTotp } from "./support/totp";

/**
 * ADR-142 (client 28 Dec): several leads hidden from the board at once, a question before Won,
 * reopening, a form that fills from the customer already here, and the diary's customer search.
 */
const stamp = String(Date.now() % 100_000).padStart(5, "0");
const phone = (n: number) => `07700 ${n}${stamp}`;

async function signIn(page: Page) {
  const code = await freshTotp(
    "e2e.admin",
    process.env.E2E_TOTP_SECRET ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5",
  );
  await page.goto("/login");
  await page.getByLabel("Username or email").fill("e2e.admin");
  await page.getByLabel("Password").fill(process.env.E2E_PASSWORD ?? "e2e-crm-password-2026");
  await page.getByLabel("Authenticator code").fill(code);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
}

async function lead(page: Page, firstName: string, number: string): Promise<string> {
  return page.evaluate(
    async ([firstName, number, stamp]) => {
      const token = decodeURIComponent(
        document.cookie.split("; ").find((c) => c.startsWith("XSRF-TOKEN="))?.split("=")[1] ?? "",
      );
      const made = await fetch("/api/v1/crm/leads", {
        method: "POST",
        headers: { "Content-Type": "application/json", "X-XSRF-TOKEN": token },
        body: JSON.stringify({
          firstName,
          lastName: `Outcome${stamp}`,
          phone: number,
          email: `${firstName}.${stamp}@example.com`.toLowerCase(),
          city: "Rainham",
          sourceCode: "WEBSITE",
        }),
      });
      return (await made.json()).publicId as string;
    },
    [firstName, number, stamp] as const,
  );
}

const shot = (page: Page, name: string) =>
  process.env.SHOTS ? page.screenshot({ path: `${process.env.SHOTS}/${name}.png` }) : undefined;

test("leads leave the board together, Won asks first, and a mistake is reopened", async ({ page }) => {
  await page.setViewportSize({ width: 1600, height: 950 });
  await signIn(page);
  await lead(page, "Hideone", phone(1));
  await lead(page, "Hidetwo", phone(2));
  const won = await lead(page, "Winner", phone(3));

  await page.goto(`/crm/leads/board?q=outcome${stamp}`);
  const cards = page.locator(".board-card");
  await expect(cards).toHaveCount(3);
  await page.getByRole("button", { name: "Select leads" }).click();
  await cards.filter({ hasText: "Hideone" }).getByRole("checkbox").check();
  await cards.filter({ hasText: "Hidetwo" }).getByRole("checkbox").check();
  await expect(page.getByText("2 leads chosen")).toBeVisible();
  await shot(page, "board-select");
  await page.getByRole("button", { name: "Hide from board" }).click();
  await expect(page.getByText("2 leads hidden from the board.")).toBeVisible();
  await expect(cards).toHaveCount(1);
  await page.getByRole("button", { name: "Undo" }).click();
  await expect(cards).toHaveCount(3);
  await page.getByRole("button", { name: "Done" }).click();

  // The list hides several too, and brings hidden ones back.
  await page.goto(`/crm/leads?status=open`);
  await page.getByRole("button", { name: "Select leads" }).click();
  await page.getByRole("checkbox", { name: `Choose Hideone Outcome${stamp}` }).check();
  await shot(page, "list-select");
  await page.getByRole("button", { name: "Hide from board" }).click();
  await expect(page.getByRole("link", { name: `Hideone Outcome${stamp}` })).toHaveCount(0);

  await page.goto(`/crm/leads/${won}`);
  await page.getByLabel("Stage", { exact: true }).selectOption("WON");
  await page.getByRole("button", { name: "Move", exact: true }).click();
  await expect(stagePopUp(page)).toContainText("The lead closes.");
  await stagePopUp(page).getByRole("button", { name: "Cancel" }).click();
  await expect(page.locator(".badge-success", { hasText: "Won" })).toHaveCount(0);
  await page.getByRole("button", { name: "Move", exact: true }).click();
  await paid(page, "401");
  await expect(page.locator(".badge-success", { hasText: "Won" })).toBeVisible();
  await shot(page, "won-reopen");
  await page.getByRole("button", { name: "Reopen lead" }).click();
  await expect(page.getByRole("heading", { name: "Actions" })).toBeVisible();
  await expect(page.locator(".badge-success", { hasText: "Won" })).toHaveCount(0);
});

test("a known phone or email fills the form, another takes it out, and the diary finds a number as typed", async ({ page }) => {
  test.setTimeout(70_000);
  await signIn(page);
  await lead(page, "Known", phone(4));

  await page.goto("/crm/leads/new");
  await page.getByLabel("First name").fill("Someone");
  await page.getByLabel("Phone", { exact: true }).fill(`+44${phone(4).slice(1)}`);
  await expect(page.getByText("is already a customer")).toBeVisible();
  await expect(page.getByLabel("First name")).toHaveValue("Known");
  await expect(page.getByLabel("Town or city")).toHaveValue("Rainham");
  await shot(page, "enquiry-filled");
  await page.getByLabel("Phone", { exact: true }).fill(phone(9));
  await expect(page.getByText("is already a customer")).toHaveCount(0);
  await expect(page.getByLabel("First name")).toHaveValue("Someone");
  await expect(page.getByLabel("Town or city")).toHaveValue("");

  await page.goto("/crm/diary");
  await page.getByRole("button", { name: /Schedule|New booking|Book/ }).first().click();
  const search = page.getByLabel("Customer *");
  for (const typed of [phone(4), phone(4).replace(/ /g, ""), `+44 ${phone(4).slice(1)}`]) {
    await search.fill(typed);
    await expect(page.getByRole("list", { name: "Customers found" })).toContainText(`Known Outcome${stamp}`);
  }
  await shot(page, "diary-search");
  await search.fill("");
  await page.getByRole("button", { name: "New walk-in customer" }).click();
  await page.getByLabel("Mobile").fill(phone(4).replace(/ /g, ""));
  await expect(page.getByText("is already a customer")).toBeVisible();
  await expect(page.getByLabel("First name")).toHaveValue("Known");
  await shot(page, "walkin-filled");
  await page.getByRole("button", { name: "Use this customer" }).click();
  await expect(page.locator(".schedule-chip")).toContainText(`Known Outcome${stamp}`);
});
