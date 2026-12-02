import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

/**
 * Browser-hardening headers, mirrored from the Caddy configuration so the dev server behaves like
 * production. Without this, a header regression is invisible until deploy — the app "works" locally
 * and fails its security checks in staging.
 */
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
        target: "http://localhost:8080",
        changeOrigin: false,
      },
    },
  },
  build: {
    sourcemap: true,
  },
});
