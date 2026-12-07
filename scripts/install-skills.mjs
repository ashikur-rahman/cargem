// Installs the skills pinned in skills-lock.json into .commandcode/skills/.
// Uses the immutable commit SHA in the lock; see docs/journal/2026-12-06-skills-installed.md.

import { readFileSync, writeFileSync, mkdirSync, existsSync } from "node:fs";
import { join } from "node:path";

const lock = JSON.parse(readFileSync("skills-lock.json", "utf8"));
const names = Object.keys(lock.skills);

async function listDir(source, commit, path) {
  const url = `https://api.github.com/repos/${source}/contents/${path}?ref=${commit}`;
  const res = await fetch(url, { signal: AbortSignal.timeout(30000) });
  if (!res.ok) throw new Error(`list ${path}: HTTP ${res.status}`);
  return res.json();
}

async function walk(source, commit, path, outDir) {
  const items = await listDir(source, commit, path);
  if (!Array.isArray(items)) throw new Error(`not a directory: ${path}`);

  for (const item of items) {
    if (item.type === "file") {
      const res = await fetch(item.download_url, { signal: AbortSignal.timeout(30000) });
      if (!res.ok) throw new Error(`get ${item.name}: HTTP ${res.status}`);
      const text = await res.text();
      const target = join(outDir, item.name);
      mkdirSync(join(target, ".."), { recursive: true });
      writeFileSync(target, text, "utf8");
    } else if (item.type === "dir") {
      await walk(source, commit, `${path}/${item.name}`, join(outDir, item.name));
    }
  }
}

let ok = 0;
const failed = [];

for (const name of names) {
  const entry = lock.skills[name];
  const outDir = join(".commandcode", "skills", name);

  if (existsSync(join(outDir, "SKILL.md"))) {
    ok++;
    continue;
  }

  try {
    const skillDir = entry.skillPath.replace(/\/SKILL\.md$/, "");
    await walk(entry.source, entry.commit, skillDir, outDir);
    console.log(`ok     ${name}`);
    ok++;
  } catch (e) {
    failed.push(`${name}: ${e.message}`);
    console.log(`FAIL   ${name} — ${e.message}`);
  }
}

console.log(`\ninstalled ${ok}/${names.length}`);
if (failed.length) {
  console.log(`failed ${failed.length}:`);
  for (const f of failed) console.log(`  ${f}`);
  console.log("\nThe GitHub contents API rate-limits unauthenticated calls. Re-run to resume;");
  console.log("installed skills are skipped.");
  process.exitCode = 1;
}
