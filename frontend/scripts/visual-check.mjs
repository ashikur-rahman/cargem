import { chromium } from "@playwright/test";

const out = process.argv[2];

const b = await chromium.launch();
const p = await b.newPage({ viewport: { width: 1440, height: 900 } });

const errs = [];
p.on("console", (m) => {
  if (m.type() === "error") errs.push(m.text());
});
p.on("pageerror", (e) => errs.push(`pageerror: ${e.message}`));

await p.goto("http://localhost:5173/", { waitUntil: "networkidle" });
await p.screenshot({ path: out, fullPage: true });

const info = await p.evaluate(() => {
  const cs = getComputedStyle(document.body);
  const root = getComputedStyle(document.documentElement);
  return {
    palette: document.documentElement.dataset.palette,
    theme: document.documentElement.dataset.theme,
    bodyFont: cs.fontFamily,
    canvas: cs.backgroundColor,
    accentFill: root.getPropertyValue("--color-accent").trim(),
    onAccent: root.getPropertyValue("--color-on-accent").trim(),
    radiusCard: root.getPropertyValue("--radius-md").trim(),
    sidebar: root.getPropertyValue("--sidebar-width").trim(),
  };
});

console.log(JSON.stringify(info, null, 2));
console.log("console errors:", errs.length ? errs.join(" | ") : "none");

await b.close();
