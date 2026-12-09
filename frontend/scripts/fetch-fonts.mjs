import { writeFileSync, mkdirSync } from "node:fs";
import { createHash } from "node:crypto";
import { join } from "node:path";

const UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";

const families =
  "family=Funnel+Display:wght@500;600&family=Schibsted+Grotesk:wght@400;500;600&family=JetBrains+Mono:wght@400;500";
const url = `https://fonts.googleapis.com/css2?${families}&display=swap`;

const outDir = join("public", "fonts");
mkdirSync(outDir, { recursive: true });

const res = await fetch(url, { headers: { "User-Agent": UA } });
if (!res.ok) throw new Error(`css ${res.status}`);
let css = await res.text();

/* Collect unique font URLs */
const urls = [...new Set([...css.matchAll(/url\((https:[^)]+)\)/g)].map((m) => m[1]))];
console.log(`font files to download: ${urls.length}`);

const local = new Map();
for (const u of urls) {
  const r = await fetch(u);
  if (!r.ok) throw new Error(`${u} -> ${r.status}`);
  const buf = Buffer.from(await r.arrayBuffer());
  const hash = createHash("sha256").update(buf).digest("hex").slice(0, 10);
  const name = `f${hash}.woff2`;
  writeFileSync(join(outDir, name), buf);
  local.set(u, `/fonts/${name}`);
  console.log(`  ${name}  ${(buf.length / 1024).toFixed(1)} KB`);
}

/* Rewrite URLs to local paths and prefix the file with a provenance note */
for (const [remote, path] of local) css = css.split(remote).join(path);

const header = `/*
 * Self-hosted webfonts — downloaded from Google Fonts and served from /fonts/.
 *
 * Self-hosted rather than linked because vite.config.ts sets \`font-src 'self' data:\`.
 * A third-party font host would be blocked by that CSP, and widening the CSP to
 * fonts.googleapis.com would send every visitor's IP to Google — not appropriate for a
 * dealership handling customer data. Keeping the control, moving the files.
 *
 * Families: Funnel Display (display), Schibsted Grotesk (UI), JetBrains Mono (money).
 * SKILL.md §2 forbids the "overused AI defaults" (Inter, DM Sans, Plus Jakarta, Figtree).
 *
 * Regenerate: node scripts/fetch-fonts.mjs   (from frontend/)
 */

`;

writeFileSync(join("src", "styles", "fonts.css"), header + css, "utf8");
console.log("wrote src/styles/fonts.css");
