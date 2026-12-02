# Legacy Reference Material

> **Owner:** Technical Lead
> **Purpose:** Index and transcribe everything the client supplies about the existing FileMaker system
> **Last updated:** 2026-12-02

---

## 1. What goes here

The client supplies **guidance, screenshots and legacy code**. This folder is the durable, committed
record of that material so any engineer or agent can work from the repository alone.

| Folder | Contents | Committed |
|---|---|---|
| `MANIFEST.md` | Generated index of every supplied asset with its SHA-256 hash | Yes |
| `screens/` | One ledger per screen: fields, actions, rules, open questions | Yes |
| `notes/` | Client guidance transcribed and dated | Yes |
| `code/` | Small text/code/script excerpts (FileMaker calculations, script exports) | Yes |

Original screenshots and large binaries are **not** committed. They live in `.legacy-assets/` at the
repository root, which is gitignored — a full-fidelity copy stays with the team without making the
repository uncloneable (the legacy solution is ~11.5 GB).

## 2. How to ingest a handover

1. Drop the new files into `.legacy-assets/` (any subfolder structure is fine).
2. Run `node scripts/ingest-legacy.mjs`.
3. The script writes `MANIFEST.md` deterministically and creates a ledger stub in `screens/` for each
   new image.
4. Fill in each ledger stub: **Fields**, **Actions**, **Rules**, **Questions**.
5. Commit `MANIFEST.md`, `screens/`, `notes/` and `code/` — never `.legacy-assets/`.

## 3. Rules

- A screenshot without a ledger entry is a gap the script will report. Every supplied image must map
  to a screen ledger, and every ledger must reference an image that exists.
- Transcribe faithfully; do not "improve" legacy behaviour in a ledger. Where legacy behaviour is
  wrong, record it as a question, not a correction.
- When a ledger contradicts [LEGACY_SYSTEM_ANALYSIS.md](../LEGACY_SYSTEM_ANALYSIS.md), the supplied
  material wins, and the analysis is corrected in a new session entry.

## 4. Screen ledger template

Each `screens/S-nnn-<slug>.md` uses this shape:

```markdown
# S-nnn — <screen name>

- **Asset(s):** .legacy-assets/<path>
- **Legacy table(s):** e.g. 129
- **Purpose:** one sentence

## Fields
| Field | Type | Rules | Notes |

## Actions
| Action | Actor (privilege set) | Effect |

## Rules
- Business rules visible on this screen.

## Questions
- Unclear behaviour to confirm with the client.
```
