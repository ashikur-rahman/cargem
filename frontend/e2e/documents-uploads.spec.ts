import AxeBuilder from "@axe-core/playwright";
import { expect, type Page, test } from "@playwright/test";
import { totp } from "./support/totp";

/**
 * Customer documents, Phases 3 and 4 (ADR-123, ADR-124): a reservation confirmation is issued from
 * a lead with its fields and signed by the customer; the customer is asked for a driving licence,
 * uploads a photo through a link without logging in, and the Sales Manager opens and accepts it on
 * the customer's profile. Runs as the local-only Sales Manager made by
 * `node e2e/support/seed-e2e-user.mjs`.
 */
const USERNAME = process.env.E2E_SALES_USERNAME ?? "e2e.sales";
const PASSWORD = process.env.E2E_SALES_PASSWORD ?? "e2e-crm-password-2026";
const TOTP_SECRET =
  process.env.E2E_SALES_TOTP ?? "ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5";
const SHOTS = process.env.E2E_SHOTS;

/** A tiny valid PNG (1 × 1, teal), so the server's re-encoding has real pixels to keep. */
const PNG = Buffer.from(
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==",
  "base64",
);

async function signIn(page: Page) {
  await page.goto("/login");
  await page.getByLabel("Username or email").fill(USERNAME);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByLabel("Authenticator code").fill(totp(TOTP_SECRET));
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/dashboard/);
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

async function newLead(page: Page): Promise<string> {
  const cookies = await page.context().cookies();
  const xsrf = cookies.find((c) => c.name === "XSRF-TOKEN")?.value ?? "";
  const stamp = Date.now().toString().slice(-7);
  const response = await page.request.post("/api/v1/crm/leads", {
    headers: { "X-XSRF-TOKEN": decodeURIComponent(xsrf) },
    data: {
      firstName: "Iris",
      lastName: `Upload ${stamp}`,
      email: `iris.upload.${stamp}@example.test`,
      phone: `07700 8${stamp.slice(-5)}`,
      sourceCode: "CARGURUS",
    },
  });
  expect(response.status(), await response.text()).toBeLessThan(300);
  return (await response.json()).publicId as string;
}

test("issue a reservation confirmation, ask for a licence, the customer uploads, staff accept", async ({
  page,
  browser,
}) => {
  test.setTimeout(120_000);
  await page.setViewportSize({ width: 1400, height: 1000 });
  await signIn(page);
  const lead = await newLead(page);
  await page.goto(`/crm/leads/${lead}?tab=documents`);
  const card = page.locator(".cd-card");
  await expect(
    card.getByRole("heading", { name: "Issue a document" }),
  ).toBeVisible();

  // Phase 3: a reservation confirmation with its fields, as a link.
  await card
    .getByLabel("Document", { exact: true })
    .selectOption("RESERVATION_CONFIRMATION");
  await expect(card.getByText(/still to complete/)).toBeVisible();
  const issue = card.locator(".cd-block", {
    has: page.getByRole("heading", { name: "Issue a document" }),
  });
  for (const input of await issue.locator(".cd-fields input").all()) {
    const type = await input.getAttribute("type");
    await input.fill(type === "date" ? "2026-12-24" : "250");
  }
  await expect(card.getByText("Required fields completed")).toBeVisible();
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/p3-issue.png` });
  await issue.getByRole("button", { name: "Get a link to copy" }).click();
  const docLink = await issue
    .getByLabel("Secure link for the customer (shown once)")
    .inputValue();
  expect(docLink).toMatch(/\/d\/[A-Za-z0-9_-]{43}$/);

  // The customer signs it.
  const customer = await browser.newPage();
  await customer.goto(new URL(docLink).pathname);
  await expect(
    customer.getByRole("heading", {
      name: /reservation confirmation/i,
      level: 1,
    }),
  ).toBeVisible();
  await customer.getByLabel("Your full name").fill("Iris Upload");
  const pad = customer.locator("canvas");
  const box = (await pad.boundingBox())!;
  await customer.mouse.move(box.x + 20, box.y + 40);
  await customer.mouse.down();
  for (let i = 1; i <= 20; i++) {
    await customer.mouse.move(box.x + 20 + i * 12, box.y + 40 + (i % 2) * 30);
  }
  await customer.mouse.up();
  for (const box of await customer.getByRole("checkbox").all()) {
    await box.check();
  }
  await customer.getByRole("button", { name: "Sign and Authorise" }).click();
  await expect(
    customer.getByRole("heading", { name: "Signed", exact: true }),
  ).toBeVisible();

  // Staff open the signed copy from the lead.
  await page.reload();
  const list = card.locator(".cd-block", {
    has: page.getByRole("heading", {
      name: "Documents issued to this customer",
    }),
  });
  await expect(list.getByText("Signed")).toBeVisible();
  await list.getByRole("button", { name: "Open" }).first().click();
  const dialog = page.getByRole("dialog");
  await expect(dialog.getByText("Signed by the customer")).toBeVisible();
  await expect(dialog.getByText("Iris Upload").first()).toBeVisible();
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/p3-copy.png` });
  await dialog.getByRole("button", { name: "Close" }).click();

  // Phase 4: ask for the licence front, as a link.
  const ask = card.locator(".cd-block", {
    has: page.getByRole("heading", { name: "Ask the customer for documents" }),
  });
  await ask.getByLabel("Driving licence (front)").check();
  await ask.getByRole("button", { name: "Get a link to copy" }).click();
  const uploadLink = await ask
    .getByLabel("Secure link for the customer (shown once)")
    .inputValue();
  expect(uploadLink).toMatch(/\/u\/[A-Za-z0-9_-]{43}$/);
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/p4-request.png` });

  // The customer uploads a photo without logging in.
  const phoneContext = await browser.newContext({
    viewport: { width: 390, height: 844 },
    baseURL: process.env.E2E_BASE_URL ?? "http://localhost:5173",
  });
  const phone = await phoneContext.newPage();
  await phone.goto(new URL(uploadLink).pathname);
  await expect(
    phone.getByRole("heading", { name: "Send your documents" }),
  ).toBeVisible();
  await expectNoAxeViolations(phone);
  await phone
    .locator('input[type="file"]')
    .setInputFiles({ name: "licence.png", mimeType: "image/png", buffer: PNG });
  await expect(phone.getByText("Received, thank you")).toBeVisible();
  if (SHOTS) await phone.screenshot({ path: `${SHOTS}/p4-customer.png` });

  // The manager opens and accepts it on the customer's profile.
  const customerId = await page.evaluate(async (l) => {
    const r = await fetch(`/api/v1/crm/leads/${l}/documents`);
    return (await r.json()).customerPublicId as string;
  }, lead);
  await page.goto(`/crm/customers/${customerId}`);
  await page.getByRole("tab", { name: "Uploaded documents" }).click();
  const files = page.locator(".cd-file");
  await expect(files.getByText("Waiting to be checked")).toBeVisible();
  await expectNoAxeViolations(page);
  const download = page.waitForEvent("download");
  await files.getByRole("link", { name: "Open" }).click();
  expect((await download).suggestedFilename()).toBe("licence.png");
  await expect(files.getByText("Being checked")).toBeVisible();
  await files.getByRole("button", { name: "Accept" }).click();
  await expect(files.getByText("Accepted", { exact: true })).toBeVisible();
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/p4-review.png` });

  await page.getByRole("tab", { name: "Signed receipts" }).click();
  await expect(
    page.getByRole("cell", { name: /reservation confirmation/i }),
  ).toBeVisible();
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/p3-centre.png` });

  await phone.reload();
  await expect(
    phone.getByText("We have everything we asked for"),
  ).toBeVisible();
});
