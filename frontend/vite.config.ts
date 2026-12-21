import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";

/**
 * Browser-hardening headers, mirrored from the Caddy configuration so the dev server behaves like
 * production. Without this, a header regression is invisible until deploy — the app "works" locally
 * and fails its security checks in staging.
 */
// No @types/node in this project, so read the variable through globalThis.
const apiTarget =
  (globalThis as { process?: { env: Record<string, string | undefined> } })
    .process?.env.API_TARGET ?? "http://localhost:8080";

const securityHeaders: Record<string, string> = {
  "X-Content-Type-Options": "nosniff",
  "X-Frame-Options": "DENY",
  "Referrer-Policy": "no-referrer",
  "Permissions-Policy": "camera=(), microphone=(), geolocation=()",
  "Content-Security-Policy": [
    "default-src 'self'",
    "img-src 'self' data: blob:",
    // Required by Vite's dev-time style injection; production CSP is set by Caddy/Spring.
    "style-src 'self' 'unsafe-inline'",
    "script-src 'self' 'unsafe-inline'",
    "connect-src 'self' ws: http://localhost:8080",
    "font-src 'self' data:",
    "object-src 'none'",
    "frame-ancestors 'none'",
    "base-uri 'self'",
  ].join("; "),
};

export default defineConfig({
  plugins: [react()],
  resolve: {
    alias: { "@": new URL("./src", import.meta.url).pathname },
  },
  server: {
    port: 5173,
    headers: securityHeaders,
    proxy: {
      "/api": {
        // API_TARGET points a second worktree at its own backend (ADR-137 session).
        target: apiTarget,
        changeOrigin: false,
      },
    },
  },
  build: {
    sourcemap: true,
  },
  test: {
    /*
     * Vitest must NOT collect the Playwright specs in e2e/. It did, and `npm test` failed with
     * "Playwright Test did not expect test.describe() to be called here" — a toolchain defect that made
     * the unit-test command always red, which trains people to ignore it.
     */
    include: ["src/**/*.{test,spec}.{ts,tsx}"],
    exclude: ["node_modules/**", "dist/**", "e2e/**"],
    // The frontend currently has few unit tests; a green command that honestly says
    // "nothing to run" is better than a red one that trains people to ignore it.
    passWithNoTests: true,
  },
});
