# Documentation Defects

> **Owner:** Technical Lead
> **Purpose:** every place where a document contradicts itself, another document, or the code — with the
> evidence and the proposed correction. Distinct from the [DEFECT_REGISTER](./DEFECT_REGISTER.md), which
> holds build/tooling defects.
> **Rule applied:** a document that misstates its own contents is a **defect**, so factual corrections are
> applied. A disagreement about a **business rule** is not a defect — it is a question in the
> [CLARIFICATION_REGISTER](./CLARIFICATION_REGISTER.md) and is not resolved here.
> **Found:** 2026-12-09, during the stakeholder reconciliation. **Last verified:** 2026-12-09.

---

## 1. Corrected in this pass

| ID | Defect | Evidence | Correction |
|---|---|---|---|
| **DD-04** | `WORKFLOWS` §2 heading said "Status enum (**16** values)" over a table with **17** rows (`DEPOSIT` was added as row 12a without renumbering) | Heading vs rows 25–41 | Heading now says 17. **No enum change** — the value already existed |
| **DD-05** | `WORKFLOWS` §2 claimed the list is "identical in ERD.md **§5.2**"; ERD §5.2 is `vehicle_purchases`. The vehicle table is **§4.4** | `ERD.md` section headings | Cross-reference corrected to §4.4 |
| **DD-24a** | `END_TO_END_FLOW` §4 "five status layers" omitted `DEPOSIT`, contradicting its own §2 stage 20c | §2 vs §4 | `DEPOSIT` added; a note now states the labels are a display layer and points at `WORKFLOWS` §2.2 |

---

## 2. Still open — factual contradictions

| ID | Defect | Where | Proposed correction | Blocks |
|---|---|---|---|---|
| **DD-01** | Endpoint total says **156** but the listed rows sum to **152**; the same section says the total "moved from 100 to **124**" | `API_SPECIFICATION.md` §9 vs its own tables | Recount from the rows and state one number. Do not adjust rows to fit the total | Nothing, but an unreliable count undermines `doc-lint`'s endpoint check |
| **DD-02** | The documented migration sequence (`V6__inventory_lookups`, `V8__files`, `V13__audit`, `V14__notifications_settings`, …) does not match the 15 files that exist (`V6__audit`, `V8__system_settings`, `V13__username_identity`, `V14__permission_catalog_44`, `V15__totp_and_recovery`) | `ERD.md` §12 vs `db/migration/` | Replace the planned list with the applied list plus the planned remainder | MS-R0 migration harness work |
| **DD-03** | `FR-LIFE-004` ("at most one active reservation") and the TR-014 guard still forbid what `ADR-062` requires (a dated queue with positions 2..n) | `PRODUCT_REQUIREMENTS.md`, `WORKFLOWS.md` TR-014 | Rewrite `FR-LIFE-004` to "position 1 is unique per vehicle". **This is `Q-011`** — the decision exists, the requirement text was never updated | Reservation module |
| **DD-06** | The lifecycle diagram has **no `DEPOSIT` edges**, though TR-014a/b/c exist | `WORKFLOWS.md` §3 | Add the three edges | None; the matrix is authoritative |
| **DD-07** | `DEPOSIT` is missing from the ERD status enum, the API filter enum and the **applied** DB check constraint (`V10` lists 16 values) | `ERD.md`, `API_SPECIFICATION.md`, `V10__inventory_core.sql` | New migration (`V16+`) dropping and re-adding `ck_vehicles_status`. **Never edit `V10`** | MS-R3 |
| **DD-08** | ERD still models `leads.vehicle_id` and `sales.vehicle_id` as single columns while `lead_vehicles` and `sale_vehicles` join tables are specified | `ERD.md` §6a.5, §6b.5 | Remove the single column from the specification; keep the join | CRM/deal build |
| **DD-09** | ERD still specifies `hold_rank` and `ux_reservation_primary_vehicle`, both superseded by `queue_position`/`ux_reservation_queue_head` | `ERD.md` vs `crm-reservation/04-DATABASE-DESIGN.md` | Adopt the queue model in the ERD | Reservation build |
| **DD-10** | `SECURITY_DESIGN` header/canonical-artefacts line says "permission catalog (31 codes)"; the catalogue is 44 | `SECURITY_DESIGN.md` line 4 vs §4.2 | Correct to 44 | Misleads every reader |
| **DD-11** | "**~28 named privilege sets**" in `AGENTS.md` (×2), `PROJECT_PLAN` (×6), `ERD`, `IMPLEMENTATION_ROADMAP` (×2), `DECISIONS` (×3). Measured: **9 modelled**, **23 in the legacy system** | Multiple | State "9 modelled, 23 observed, mapping pending (`Q-006`)" | Permission matrix scope |
| **DD-12** | ERD enumerates `permissions.module` as **8** modules; the catalogue has **11** | `ERD.md` vs `SECURITY_DESIGN` §4.2 | Correct the enumeration | DB check constraint design |
| **DD-13** | `DEVELOPMENT_READINESS` says field gating (`FieldAccessPolicy`) is **"Complete"**. No such class exists; the identifier appears in eight documents and zero lines of code | `DEVELOPMENT_READINESS.md:36` | Change to "Not implemented" and move it to the backlog | Field-gating claims everywhere |
| **DD-14** | Four literal permission strings in `App.tsx` bypass the `P` constants map; `AGENTS.md` documents a `<Can>` component that does not exist | `frontend/src/app/App.tsx:81,89,97,105`; `AGENTS.md` §7 | Use `P.usersView` etc.; correct the `AGENTS.md` wording to `useCan`/`RequirePermission` | None today — latent typo risk |
| **DD-15** | Invoicing is simultaneously external (`NG1`, `OD-002`) and internal (`ADR-060`, `M-PAYMENT`, `FR-PAY-*`) | `PRODUCT_REQUIREMENTS` §3 vs `M-PAYMENT` | **`Q-003`.** Not corrected until answered | Payment module |
| **DD-16** | `NG6` says the mobile app is **not** built; `MS-R5` builds two mobile apps and `M-MOBILE` has 44 rules | `PRODUCT_REQUIREMENTS` vs `IMPLEMENTATION_ROADMAP` | Correct `NG6` to "no public app; internal driver and workshop apps are in scope at MS-R5" | Roadmap credibility |
| **DD-17** | `MET-R-12` requires nightly materialisation into a summary table; `ADR-011` decides **no materialised views** | `M-METRICS` vs `DECISIONS` | Align `MET-R-12` to indexed queries + 60 s cache, or supersede `ADR-011` with a new decision | Dashboard build |
| **DD-18** | PRD §7.4 defines "realised gross profit" as `sale_price_snapshot − landed_cost_snapshot`, which is gross *margin*; `VAT-8` and `MET-R-4` forbid exactly that | `PRODUCT_REQUIREMENTS` §7.4 vs §7.2/§9 | Correct the KPI formula to the VAT model's `net_profit`. **Money-producing defect** | Every profit figure |
| **DD-19** | Undefined rule references: `CRM-R-100` (cited by TR-014b), `CRM-R-42` (cited by `CFG-R-46`), `CRM-R-38` (cited by the FSD) | `WORKFLOWS`, `M-CRM-CONFIG`, `02-FSD` | Point at the real rules or add the missing ones | Traceability |
| **DD-20** | `BOOK-R-22` and `BOOK-R-23` are each defined twice with different meanings | `M-BOOKING` §3.3 and §4.3 | Renumber the second pair; ids are permanent, so add `-a` suffixes rather than reusing | Booking build |
| **DD-21** | `M-PAYMENT` has **two** "Open questions" tables and no §7 | `M-PAYMENT` §9 | Merge into one table; restore §7 numbering | Readability |
| **DD-22** | `PAR-170…178` is claimed by two modules; six module specs have parity rows but no §0 register row; headings `8b`/`8c` appear twice | `PARITY_MATRIX` §0 | Split the range, add the six rows, renumber headings | Parity tracking |
| **DD-23** | `09-BUSINESS-DECISIONS` summary says OPEN for `BD-001/004/008/010` while their bodies say APPROVED, and omits `BD-011…019` | `09-BUSINESS-DECISIONS` | **`Q-004`.** Correct only after the client confirms which side is current | Refund and secondary-reservation work |
| **DD-25** | `DECISIONS` index still shows `ADR-027` as "Accepted (risk accepted)" though `ADR-075` superseded it; `ADR-014` still says "31 codes" though the catalogue is 44 | `DECISIONS.md` §2 | Mark `ADR-027` superseded; correct the `ADR-014` title reference without editing the ADR body | Trust in the index |
| **DD-26** | `API_SPECIFICATION` §7 claims CI generates the TypeScript client and fails on drift; there is no generator, no script, no `src/generated`, and no OpenAPI annotations | `API_SPECIFICATION` §7 vs `frontend/package.json` | Mark the claim as planned, not implemented | False assurance |
| **DD-27** | `doc-lint`'s endpoint check compares the declared total with the document's own rows, so it proves self-consistency, not implementation. A green lint is not evidence of code | `scripts/doc-lint.mjs` | Add a line to the lint output stating what it does and does not verify | Expectation management |

---

## 3. Pattern worth naming

Three of these are the same mistake made repeatedly: **a count or name was written into a summary and then
drifted from the artefact it described** (DD-01, DD-10, DD-11). The project already learned this about time
and money — "measure, never estimate" is in `AGENTS.md`. The lesson generalises: **any number in prose should
be generated or checked by a script, or it will be wrong within two sessions.**

Two are **money-producing** defects (DD-18, and historically the VAT document) — a figure that a report or
return would take at face value. Those are the ones that matter most; a stale count wastes a reader's time,
but a wrong profit formula costs money.

---

## 4. Status summary

| Status | Count | Ids |
|---|---|---|
| Corrected this pass | 3 | DD-04, DD-05, DD-24a |
| Open — factual | 21 | DD-01, 02, 06…14, 16…22, 25…27 |
| Open — business-rule conflict (needs `Q-`) | 3 | DD-03 (`Q-011`), DD-15 (`Q-003`), DD-23 (`Q-004`) |

The three business-rule items are **deliberately not corrected**, because choosing one side is a business
decision, not a documentation fix.

*Version 1.0 · 2026-12-09 · owner: Technical Lead*
