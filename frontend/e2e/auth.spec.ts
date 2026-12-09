import { expect, test } from "@playwright/test";

/**
 * MS-0 acceptance: the walking skeleton is genuinely usable in a browser.
 *
 * These tests assert behaviour a user or an attacker would exercise, not implementation detail:
 * the redirect, the uniform error, the session, and the fact that the permissions the server
 * granted are the ones displayed.
 */

const EMAIL = process.env.E2E_ADMIN_EMAIL ?? "admin@cargem.local";
const PASSWORD = process.env.E2E_ADMIN_PASSWORD ?? "change-me-in-production-1";

test.describe("authentication", () => {
  test("redirects to login when unauthenticated and returns to the intended page", async ({
    page,
  }) => {
    await page.goto("/inventory");
    await expect(page).toHaveURL(/\/login\?returnTo=%2Finventory/);
    await expect(page.getByRole("heading", { name: "Cargem Inventory" })).toBeVisible();
    await expect(page.getByLabel("Username or email")).toBeVisible();
    await expect(page.getByLabel("Password")).toBeVisible();
  });

  test("rejects a wrong password without disclosing whether the account exists", async ({
    page,
  }) => {
    await page.goto("/login");
    await page.getByLabel("Username or email").fill(EMAIL);
    await page.getByLabel("Password").fill("definitely-not-the-password");
    await page.getByRole("button", { name: "Sign in" }).click();

    const alert = page.getByRole("alert");
    await expect(alert).toBeVisible();
    await expect(alert).toHaveText("Invalid username or password.");
    await expect(page).toHaveURL(/\/login/);
  });

  test("shows the identical error for an unknown account", async ({ page }) => {
    await page.goto("/login");
    await page.getByLabel("Username or email").fill("someone.who.does.not.exist@cargem.local");
    await page.getByLabel("Password").fill("irrelevant-password");
    await page.getByRole("button", { name: "Sign in" }).click();

    await expect(page.getByRole("alert")).toHaveText("Invalid username or password.");
  });

  test("signs in, shows the granted permissions and logs out", async ({ page }) => {
    await page.goto("/login");
    await page.getByLabel("Username or email").fill(EMAIL);
    await page.getByLabel("Password").fill(PASSWORD);
    await page.getByRole("button", { name: "Sign in" }).click();

    await expect(page).toHaveURL(/\/dashboard/);
    await expect(page.getByRole("heading", { name: "Dashboard" })).toBeVisible();

    // The role and permission count come from the server, so seeing them proves the session
    // carries authorities rather than just a cookie.
    await expect(page.getByText("SYSTEM_ADMIN")).toBeVisible();
    await expect(page.getByRole("heading", { name: /Permissions \(31\)/ })).toBeVisible();

    await page.getByRole("button", { name: "Log out" }).click();
    await expect(page).toHaveURL(/\/login/);

    // After logout the session is gone: a protected route must redirect again.
    await page.goto("/dashboard");
    await expect(page).toHaveURL(/\/login/);
  });

  test("never exposes the session cookie to JavaScript", async ({ page, context }) => {
    await page.goto("/login");
    await page.getByLabel("Username or email").fill(EMAIL);
    await page.getByLabel("Password").fill(PASSWORD);
    await page.getByRole("button", { name: "Sign in" }).click();
    await expect(page).toHaveURL(/\/dashboard/);

    const cookies = await context.cookies();
    const session = cookies.find((c) => c.name.includes("session"));
    expect(session, "a session cookie must exist").toBeDefined();
    expect(session?.httpOnly, "session cookie must be HttpOnly").toBe(true);

    // The CSRF cookie must be readable, because the SPA has to echo it in a header.
    const csrf = cookies.find((c) => c.name === "XSRF-TOKEN");
    expect(csrf, "csrf cookie must exist").toBeDefined();
    expect(csrf?.httpOnly, "csrf cookie must be readable by the SPA").toBe(false);
  });
});

test.describe("security headers", () => {
  test("serves the SPA with hardening headers", async ({ page }) => {
    const response = await page.goto("/login");
    const headers = response?.headers() ?? {};
    expect(headers["x-content-type-options"]).toBe("nosniff");
    expect(headers["x-frame-options"]).toBe("DENY");
  });
});
