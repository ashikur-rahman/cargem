# Session 2026-12-02 — Direct inspection of the live FileMaker system

> **Goal:** open the client's live FileMaker Pro solution and verify the reconstruction against reality.
> **Status:** complete; documentation only. The live file was **not modified**.

## 1. How it was done

Opened `Training.fmp12` (11.48 GB) in FileMaker Pro 26 as the `[Full Access]` account, and inspected
the interface, the security model and the schema. Screenshots were captured, stored under
`.legacy-assets/filemaker-review/` (gitignored) and indexed by `scripts/ingest-legacy.mjs` into
`docs/legacy/reference/`.

`[Full Access]` grants were read directly from the **Edit Privilege Set** dialog, the account list from
**Manage Security**, the table map from the **Relationships** graph, and field definitions from
**Manage Database**.

**Safety:** one dialog offered to save changes; those were **discarded**. The client's file was not
altered.

## 2. What was verified

| Claim in the docs | Result |
|---|---|
| FileMaker Pro solution, ~11.5 GB | Confirmed — 12,328,742,912 bytes, `HBAM` header |
| ~100 tables, denormalised | Confirmed — ~100 table occurrences in the Relationships graph |
| Per-field change logging | Confirmed — row-level `CreatedBy`/`ModifiedBy` plus per-tab attributed stamps |
| ~28 privilege sets | **Corrected** — ~23 sets in use, **80 named accounts** |
| Vehicle record is wide and denormalised | Confirmed — 11 tabs on one record |

## 3. What was wrong or missing

1. **Stock funding (USL/Lombard)** — a whole cost dimension (advance amount, on/off dates, duration,
   funding cost). Not in any planning document.
2. **WIP preparation parts costing** — per-line parts with VAT and net prep cost.
3. **VAT arithmetic** — the Admin tab proves the margin-scheme sale is **VAT-inclusive** with tax
   accounted on the margin (`gross 462.45 → VAT 77.08 → net 385.38`). The earlier written example
   assumed VAT added on top. Corrected in the VAT model; `OD-VAT-1` narrowed to invoice presentation.
4. **Buyer's fee VAT is not reclaimed** and sits in the grand total — a third VAT dimension.
5. **Damage/appraisal tables** (`Aptaisal`, `AptaisalDamage`) not in the reconstruction.
6. **`Veh Data`** carries far more specification fields than the ERD (VED, ULEZ, CO₂/NOx, performance,
   dimensions, MPG, weights).
7. **`Leads`** is a full deal builder with eight finance partners, not a simple lead list.
8. **A second credential store** (`Login.Password`) — security defect D9.

## 4. Files changed

Added:
- `docs/legacy/LEGACY_TO_NEW_MAPPING.md`
- `docs/legacy/reference/MANIFEST.md` and `screens/` ledgers (generated)
- 7 screenshots under `.legacy-assets/filemaker-review/` (gitignored)

Modified:
- `docs/legacy/LEGACY_SYSTEM_ANALYSIS.md` — new §9 (confirmed accounts, privilege model, schema,
  `Login` table, interface structure, unmodelled fields, tab-level detail, capabilities N1–N11)
- `docs/product/VAT_AND_MARGIN_MODEL.md` — new §5a with the observed arithmetic and the correction
- `docs/engineering/PARITY_MATRIX.md` — PAR-009…017, PAR-029/030, PAR-125…127; counts corrected
- `docs/engineering/DECISIONS.md` — OD-PRIV-1 updated with verified facts
- `docs/CHANGELOG.md`

## 5. Open questions carried forward

- OD-PRIV-1: the per-set Records/Layouts/Scripts grants for all 23 sets.
- MAP-1…MAP-5 in the mapping document (80 accounts, `Key No` uniqueness, archive scope, canonical
  sale table, UKVD migration).
- UNCONF-6: whether all 80 accounts migrate or only active staff.

## 6. Next step

MS-R0: build the extraction and reconciliation harness. The inspection proved the *shape* of the data
is knowable; the remaining risk is whether all ~286k rows extract cleanly with their history.
