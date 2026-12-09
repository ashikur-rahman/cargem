# D-004 — `./gradlew checkstyleMain` does not exist

**Labels:** `type: defect` `area: backend` `area: tooling` `priority: low`
**Status:** resolved (documentation corrected) — file this issue, then close it with the evidence below.

---

## Summary

`AGENTS.md` §3 lists `./gradlew spotlessApply checkstyleMain` as a sanctioned command. `checkstyleMain` has never
existed:

```
$ ./gradlew checkstyleMain
FAILURE: Build failed with an exception.
* What went wrong:
Task 'checkstyleMain' not found in root project 'cargem-platform'.
```

## Investigation

Checkstyle was never configured, on any of the three independent checks:

| Check | Result |
|---|---|
| `backend/build.gradle.kts` plugins | `java`, Spring Boot, dependency-management, **Spotless** — no Checkstyle |
| `glob **/checkstyle*.{xml,properties}` | **no files** |
| `./gradlew tasks --all \| grep checkstyle` | **no task** |

## Resolution

`AGENTS.md` §3 now references the tasks that exist, and records that formatting is enforced by Spotless
(`googleJavaFormat 1.22.0`, `removeUnusedImports`, `trimTrailingWhitespace`, `endWithNewline`).

**Checkstyle was deliberately not added.** It is a rules engine, not a formatter, and adopting a ruleset is a
quality-gate decision in its own right — not a fix for a stale command. If the team wants it, it should be
proposed with its own record, config and a plan for the violations it will surface on existing code.

## Test evidence

```
$ ./gradlew spotlessApply   → BUILD SUCCESSFUL
$ ./gradlew build           → BUILD SUCCESSFUL (compile, 55 tests, spotless)
$ ./gradlew test            → 55 tests, 0 failed
```
