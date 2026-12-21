import { defineConfig, devices } from "@playwright/test";

/**
 * E2E configuration.
 *
 * The suite runs against the real backend and the Vite dev server, which proxies /api exactly as
 * Caddy does in production. That is deliberate: a mocked API cannot catch a cookie, CSRF or
 * session-regeneration bug, and those are the failures that matter here.
 */
export default defineConfig({
  testDir: "./e2e",
  fullyParallel: false,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  workers: 1,
  reporter: process.env.CI ? [["list"], ["html", { open: "never" }]] : "list",
  use: {
    // E2E_BASE_URL runs the suite against another dev server, e.g. a second worktree.
    baseURL: process.env.E2E_BASE_URL ?? "http://localhost:5173",
    trace: "retain-on-failure",
    screenshot: "only-on-failure",
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
  webServer: {
    command: "npm run dev",
    url: process.env.E2E_BASE_URL ?? "http://localhost:5173",
    reuseExistingServer: !process.env.CI,
    timeout: 60_000,
  },
});
