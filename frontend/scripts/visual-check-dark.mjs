import { chromium } from "@playwright/test";

const out = process.argv[2];

const b = await chromium.launch();
const p = await b.newPage({ viewport: { width: 1440, height: 900 } });

/* Simulate a returning dark-mode user: the pre-paint script reads these keys. */
await p.addInitScript(() => {
  localStorage.setItem("cargem.theme", "dark");
  localStorage.setItem("cargem.palette", "ocean");
});

await p.goto("http://localhost:5173/", { waitUntil: "networkidle" });
await p.screenshot({ path: out, fullPage: true });

const info = await p.evaluate(() => {
  const cs = getComputedStyle(document.body);
  const root = getComputedStyle(document.documentElement);
  return {
    theme: document.documentElement.dataset.theme,
    bodyBg: cs.backgroundColor,
    bodyColor: cs.color,
    accent: root.getPropertyValue("--color-accent").trim(),
    onAccent: root.getPropertyValue("--color-on-accent").trim(),
  };
});

console.log(JSON.stringify(info, null, 2));
await b.close();
