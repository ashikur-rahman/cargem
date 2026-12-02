#!/usr/bin/env node
/**
 * Applies the Flyway migrations directly to a PostgreSQL instance and reports the result.
 *
 * Used to verify migration SQL independently of Spring, which is useful when Docker's exec path is
 * unavailable. It reads the .sql files in Flyway order and executes each one with
 * ON_ERROR_STOP semantics.
 *
 *   node scripts/apply-migrations.mjs postgres://user:pass@host:port/db
 */
import { readdir, readFile } from "node:fs/promises";
import { join } from "node:path";

const url = process.argv[2];
if (!url) {
  console.error("usage: node scripts/apply-migrations.mjs <postgres-url>");
  process.exit(2);
}

const dir = join(process.cwd(), "backend", "src", "main", "resources", "db", "migration");
const files = (await readdir(dir)).filter((f) => f.endsWith(".sql")).sort();

console.log(`Applying ${files.length} migrations from ${dir}`);

// Use the psql binary from the local PostgreSQL install; it is already available on this machine.
const psql = "C:\\Program Files\\PostgreSQL\\17\\bin\\psql.exe";
const { spawnSync } = await import("node:child_process");

let failed = 0;
for (const file of files) {
  const sql = await readFile(join(dir, file), "utf8");
  const result = spawnSync(psql, [url, "-v", "ON_ERROR_STOP=1", "-q", "-f", "-"], {
    input: sql,
    encoding: "utf8",
  });
  if (result.status !== 0) {
    failed++;
    console.log(`FAILED  ${file}`);
    console.log((result.stderr || "").split("\n").slice(0, 6).join("\n"));
  } else {
    console.log(`ok      ${file}`);
  }
}

if (failed > 0) {
  console.error(`\n${failed} migration(s) failed`);
  process.exit(1);
}
console.log("\nAll migrations applied.");
