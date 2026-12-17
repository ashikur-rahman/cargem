import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

/**
 * In-house signing on the customer page (ADR-123, EP-DOC-022). The server side, including every
 * refusal and the evidence, is covered by CustomerDocumentTest; this drives the page itself: type a
 * name, draw in the box, tick both boxes, sign, and see the signature on the receipt. The API is
 * answered here so the check does not change the dealership's own IDD template.
 */
const SHOTS = process.env.E2E_SHOTS;
const TOKEN = "S".repeat(43);

const base = {
  dealershipName: "Cargem",
  reference: "IDD-000099",
  title: "Initial Document Disclosure",
  blocks: [
    {
      kind: "PARAGRAPH",
      items: [
        [{ text: "Before we look at finance options we need your consent." }],
      ],
    },
  ],
  acknowledgementRequired: false,
  signatureRequired: true,
  consentText:
    "I have read this Initial Document Disclosure and I authorise Cargem to carry out a credit check. I understand that this is not an approval of finance.",
  expiresAt: "2026-12-31T12:00:00Z",
};

test("the customer types their name, draws a signature, ticks both boxes and signs", async ({
  page,
}) => {
  let sent: Record<string, unknown> | null = null;
  await page.route(`**/api/v1/public/documents/${TOKEN}`, (route) =>
    route.fulfill({ json: { ...base, status: "OPEN" } }),
  );
  await page.route(`**/api/v1/public/documents/${TOKEN}/sign`, (route) => {
    sent = route.request().postDataJSON() as Record<string, unknown>;
    return route.fulfill({
      json: {
        ...base,
        status: "SIGNED",
        receipt: {
          at: "2026-12-17T16:00:00Z",
          reference: "IDD-000099",
          templateVersionNo: 4,
          bodySha256: "a".repeat(64),
          signerName: sent.signerName,
          signature: sent.strokes,
        },
      },
    });
  });

  await page.goto(`/d/${TOKEN}`);
  await expect(
    page.getByRole("heading", { name: "Sign this document" }),
  ).toBeVisible();
  const button = page.getByRole("button", { name: "Sign and Authorise" });
  await expect(button).toBeDisabled();

  await page.getByLabel("Your full name").fill("Iris Customer");
  const pad = page.locator(".cd-sign-pad");
  const box = (await pad.boundingBox())!;
  await page.mouse.move(box.x + 30, box.y + box.height * 0.6);
  await page.mouse.down();
  for (let i = 1; i <= 20; i++) {
    await page.mouse.move(
      box.x + 30 + i * 15,
      box.y + box.height * (0.6 + 0.2 * Math.sin(i / 2)),
    );
  }
  await page.mouse.up();
  await expect(button).toBeDisabled();

  const boxes = page.getByRole("checkbox");
  await expect(boxes).toHaveCount(2);
  await boxes.nth(0).check();
  await expect(button).toBeDisabled();
  await boxes.nth(1).check();
  await expect(button).toBeEnabled();

  const scan = await new AxeBuilder({ page })
    .withTags(["wcag2a", "wcag2aa"])
    .analyze();
  expect(scan.violations.map((v) => v.id)).toEqual([]);
  if (SHOTS)
    await page.screenshot({
      path: `${SHOTS}/customer-sign.png`,
      fullPage: true,
    });

  await button.click();
  await expect(page.getByRole("heading", { name: "Signed" })).toBeVisible();
  await expect(
    page.getByRole("img", { name: "Signature of Iris Customer" }),
  ).toBeVisible();
  expect(sent).not.toBeNull();
  const body = sent as unknown as {
    consent: boolean;
    electronicSignature: boolean;
    signerName: string;
    strokes: number[][][];
  };
  expect(body.consent).toBe(true);
  expect(body.electronicSignature).toBe(true);
  expect(body.signerName).toBe("Iris Customer");
  expect(body.strokes).toHaveLength(1);
  expect(body.strokes[0]!.length).toBeGreaterThanOrEqual(10);
  for (const [x, y] of body.strokes[0]!) {
    expect(x).toBeGreaterThanOrEqual(0);
    expect(x).toBeLessThanOrEqual(600);
    expect(y).toBeGreaterThanOrEqual(0);
    expect(y).toBeLessThanOrEqual(200);
  }
  if (SHOTS)
    await page.screenshot({
      path: `${SHOTS}/customer-signed.png`,
      fullPage: true,
    });
});
