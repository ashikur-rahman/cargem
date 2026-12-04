# Session 2026-12-04 — Multi-tenant / multi-site architecture alignment

> **Goal:** align the planning set with the client's multi-tenant, multi-site business architecture.
> **Status:** complete. **Documents only** — no code, no migration, no schema change.
> **Approval state:** proposed; awaiting client review before implementation.

## 1. What this was, and was not

An **architecture evolution**, not a rebuild. Every existing requirement, workflow, rule and module
specification is preserved. Measured before and after:

| | Before | After |
|---|---|---|
| ADRs | 44 | 44 + **7** (`ADR-045…051`) |
| Module specs | 4 (243 rules) | 4, **all rules intact** |
| Functional requirements | 186 | 186 (additive platform/site/tenant FRs deferred to the next cycle) |
| Parity rows | 109 | 109 |
| Milestones | MS-R0…R7 | MS-R0…R7 **+ MS-R8**, MS-R1 expanded |
| Documents linted | 24 | **30** |

## 2. What the audit found

Nine conflicting assumptions, of which four were material:

1. **`ADR-010`** decided *against* row-level scoping, because a single-site dealership had no need to
   hide stock. Multi-tenancy makes tenant scoping mandatory. **Superseded by `ADR-045`**, with its reasoning
   preserved — it was correct for the product it was written for.
2. **`ASM-001`, `OD-007`, `AGENTS.md` §1 and `NG4`** all assumed a single site. Multi-site is now confirmed;
   `OD-007` is **closed** and `NG4` repurposed to inter-entity accounting.
3. **`AR-02`** recorded "no row-level scoping" as an *accepted risk*. It is **withdrawn** — it is now a
   defect, not a risk.
4. **`stock_locations`** holds yard areas (`FORECOURT-A`, `WORKSHOP`, `OFFSITE`), not the four sites. Those
   rows are not wrong; they are **one level too low**. A `sites` level sits above them and nothing is deleted.

## 3. The correction I had to make mid-session

My first draft introduced **site-level module enablement** — a `site_modules` table and a four-level
resolution. The client corrected it:

> *"site wise module will not be configured, all modules will be present for all sites but restrictions will
> be applied based upon the user role and permission."*

`site_modules` is removed and the model is now three levels: **catalogue → tenant entitlement → permission**.
Recorded in `ADR-047` and in the superseded-assumptions table, because it is a proposal this session made and
then withdrew — that should be visible, not quietly edited.

**Why the correction is better:** fewer concepts, fewer joins per capability check, and the restriction lands
on the actor, where it is already mandatory on every endpoint. The trade-off, recorded honestly: a manager
*could* be granted workshop capabilities at a sales-only site, so that becomes a permission decision the
dealership owns rather than a structural impossibility.

## 4. The three delivered decisions that made this affordable

| Decision | Why it carries the weight |
|---|---|
| `ADR-039` module kit | The catalogue and entitlements are metadata — exactly what "do not hardcode module availability" asks for |
| `ADR-042` privilege sets | Grants are already runtime data; tenant and site scope is a new dimension, not a new mechanism |
| `ADR-040` change log | Support access and cross-tenant configuration changes are auditable with what exists |

Only two feature areas have shipped, and they are metadata-driven. This is the **cheapest possible moment**
to introduce tenancy; after MS-R2 carries real vehicle data it becomes a much larger problem.

## 5. Files created

- `docs/architecture/MULTI_TENANCY.md` — model, RLS, isolation by layer, support access, migration path
- `docs/architecture/SITES_AND_OPERATIONS.md` — site vs location area, membership, transfers, reporting
- `docs/architecture/MODULE_CONFIGURATION.md` — catalogue, entitlement, resolution rule, sharing patterns
- `docs/architecture/LEGAL_ENTITY_AND_FINANCE.md` — ownership vs location, VAT registrations
- `docs/engineering/ARCHITECTURE_ALIGNMENT.md` — the audit, traceability, change register, preservation
  matrix, impact assessment, revised roadmap

## 6. Files amended (additive only)

`DECISIONS.md` (7 ADRs, `ADR-010` superseded, `OD-007` closed, `AR-02` withdrawn, 12 new ODs) ·
`SECURITY_DESIGN.md` (§4.1 and `AR-02`) · `AGENTS.md` (scale, new §6.1a) · `PRODUCT_REQUIREMENTS.md`
(`ASM-001`, `NG4`) · `IMPLEMENTATION_ROADMAP.md` (MS-R1 expanded, MS-R8 added) · `END_TO_END_FLOW.md`
v1.5 · `scripts/doc-lint.mjs` (five new required documents).

**No requirement, story, rule or parity row was removed.**

## 7. The 22 client-listed requirements

All **preserved**, each traced to the section that owns it — see `ARCHITECTURE_ALIGNMENT.md` §5. Beyond the
client's list, also preserved: the £99 booking hold, PX provisional/final values, the delivery metric, the
MPI 48-hour rule, the parts-arrival gate, the readiness override, the diary filter model, and job-based
logistics.

## 8. Next step

**Awaiting approval.** No migration, schema change or code will be written until the architecture is
reviewed. Then the order is: approve → revise these documents if the review changes them → implement
tenancy in MS-R1.

Twelve questions need answers before implementation; the three that block most:

- `OD-TEN-1` — is the DMS a product Cargem will **sell**, or internal-but-maybe-sold? Decides whether
  MS-R8 is built now.
- `OD-TEN-3` — is historical data migrated as tenant 1, or only open stock?
- `OD-SITE-3` — which sites will have staff holding workshop capabilities at launch?
