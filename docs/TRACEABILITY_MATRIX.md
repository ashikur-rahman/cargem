# Cargem Inventory — Traceability Matrix

> **Owner:** QA Engineering
> **Canonical artefacts:** FR → user story → acceptance criteria → test links
> **Status:** Verified by `scripts/doc-lint.mjs`
> **Last updated:** 2026-11-30
> **Related:** [PRODUCT_REQUIREMENTS.md](./product/PRODUCT_REQUIREMENTS.md) · [USER_STORIES.md](./product/USER_STORIES.md) · [TESTING_STRATEGY.md](./engineering/TESTING_STRATEGY.md) · [MVP_ACCEPTANCE_CHECKLIST.md](./engineering/MVP_ACCEPTANCE_CHECKLIST.md)

---

## 1. Purpose and rules

Every functional requirement (`FR-*`) must have at least one user story (`US-*`), every story at least one acceptance criterion (`AC-US-*`), and every criterion at least one test (`TST-*`). This document is the human-readable view of that graph; `scripts/doc-lint.mjs` is the enforcement.

Rules:
1. An ID is defined in exactly one document and referenced by bare ID elsewhere.
2. A requirement with no story is an orphan; a story with no criterion is untestable; a criterion with no test is unverified. All three fail the build.
3. When a requirement changes, its story, criteria and tests change in the same pull request.
4. `Won't` requirements are listed with an explicit exclusion so they cannot be mistaken for gaps.

## 2. Authentication (`FR-AUTH`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-AUTH-001 | US-AUTH-001 | AC-US-AUTH-001-01, -02, -03 | TST-AUTH-001, TST-AUTH-002 | MS-1 |
| FR-AUTH-002 | US-AUTH-002 | AC-US-AUTH-002-01, -02 | TST-AUTH-007 | MS-1 |
| FR-AUTH-003 | US-AUTH-003 | AC-US-AUTH-003-01 … -04 | TST-AUTH-005, TST-AUTH-006 | MS-1 |
| FR-AUTH-004 | US-AUTH-004 | AC-US-AUTH-004-01 … -04 | TST-AUTH-008 | MS-1 |
| FR-AUTH-005 | US-AUTH-005 | AC-US-AUTH-005-01 … -03 | TST-AUTH-009 | MS-1 |
| FR-AUTH-006 | US-AUTH-006 | AC-US-AUTH-006-01, -02 | TST-AUTH-011 | MS-1 |
| FR-AUTH-007 | US-AUTH-007 | AC-US-AUTH-007-01 … -03 | TST-AUTH-010 | MS-1 |
| FR-AUTH-008 | US-AUTH-008 | AC-US-AUTH-008-01 … -03 | TST-RBAC-009, TST-RBAC-006 | MS-1 |
| FR-AUTH-009 | US-AUTH-009 | AC-US-AUTH-009-01 … -03 | TST-AUTH-003, TST-AUTH-004, TST-AUTH-015 | MS-1 |
| FR-AUTH-010 | US-AUTH-001, US-AUTH-002 | AC-US-AUTH-001-01, AC-US-AUTH-002-01 | TST-AUTH-013, TST-AUTH-014 | MS-1 |
| FR-AUTH-011 | US-AUTH-009, US-AUTH-006 | AC-US-AUTH-009-03, AC-US-AUTH-005-03 | TST-AUTH-015, TST-AUTH-012 | MS-1 |

## 3. Authorization and users (`FR-RBAC`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-RBAC-001 | US-RBAC-001 | AC-US-RBAC-001-01, -02 | TST-RBAC-001 | MS-1 |
| FR-RBAC-002 | US-RBAC-002 | AC-US-RBAC-002-01 … -03 | TST-RBAC-004, TST-E2E-006 | MS-1 |
| FR-RBAC-003 | US-RBAC-003 | AC-US-RBAC-003-01 | TST-E2E-006 | MS-1 |
| FR-RBAC-004 | US-RBAC-004 | AC-US-RBAC-004-01 … -03 | TST-RBAC-009 | MS-1 |
| FR-RBAC-005 | US-RBAC-005 | AC-US-RBAC-005-01 … -04 | TST-RBAC-004, TST-RBAC-005 | MS-1 |
| FR-RBAC-006 | US-RBAC-006 | AC-US-RBAC-006-01 | TST-RBAC-001 | MS-1 |
| FR-RBAC-007 | US-RBAC-007 | AC-US-RBAC-007-01 … -04 | TST-RBAC-007, TST-RBAC-008 | MS-1 |
| FR-RBAC-008 | US-RBAC-006 | AC-US-RBAC-006-02 | TST-RBAC-012 | MS-1 |
| FR-RBAC-009 | US-RBAC-001 | AC-US-RBAC-001-01 | TST-RBAC-010 | MS-1 |
| FR-RBAC-010 | US-DENY-001 … US-DENY-006 | AC-US-RBAC-001-02, AC-US-VEH-006-02 | TST-RBAC-001, TST-RBAC-011 | MS-1 |
| FR-RBAC-011 | US-RBAC-005, US-AUTH-008 | AC-US-RBAC-005-03, -04; AC-US-AUTH-008-02 | TST-RBAC-004, TST-RBAC-005, TST-RBAC-006 | MS-1 |
| FR-RBAC-012 | US-VEH-006, US-DENY-001 | AC-US-VEH-006-01, -02, -03 | TST-RBAC-002, TST-RBAC-003 | MS-1 |

## 4. Dashboard (`FR-DASH`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-DASH-001 | US-DASH-001 | AC-US-DASH-001-01, -02, -03 | TST-DASH-001, TST-DASH-002 | MS-6 |
| FR-DASH-002 | US-DASH-002 | AC-US-DASH-002-01 … -03 | TST-DASH-003 | MS-6 |
| FR-DASH-003 | US-DASH-003 | AC-US-DASH-003-01 … -03 | TST-DASH-004 | MS-6 |
| FR-DASH-004 | US-DASH-004 | AC-US-DASH-004-01 … -03 | TST-E2E-001 | MS-6 |
| FR-DASH-005 | US-DASH-001, US-DASH-002 | AC-US-DASH-001-01, AC-US-DASH-002-01 | TST-DASH-001, TST-DASH-005 | MS-6 |

## 5. Vehicles (`FR-VEH`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-VEH-001 | US-VEH-001 | AC-US-VEH-001-01 … -05 | TST-VEH-001, TST-VEH-004 | MS-2 |
| FR-VEH-002 | US-VEH-001 | AC-US-VEH-001-01, -04 | TST-VEH-001, TST-VEH-002, TST-VEH-003 | MS-2 |
| FR-VEH-003 | US-VEH-003 | AC-US-VEH-003-01 … -03 | TST-LIFE-007 | MS-2 |
| FR-VEH-004 | US-VEH-002 | AC-US-VEH-002-01 … -03 | TST-E2E-002 | MS-2 |
| FR-VEH-005 | US-VEH-004 | AC-US-VEH-004-01, -02 | TST-VEH-005 | MS-2 |
| FR-VEH-006 | US-VEH-005 | AC-US-VEH-005-01 … -03 | TST-SALE-004, TST-SALE-005 | MS-4 |

## 6. Search (`FR-SRCH`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-SRCH-001 | US-SRCH-001 | AC-US-SRCH-001-01 … -03 | TST-SRCH-001, TST-SRCH-002, TST-SRCH-003 | MS-2 |
| FR-SRCH-002 | US-SRCH-002 | AC-US-SRCH-002-01 … -03 | TST-SRCH-004, TST-SRCH-005 | MS-2 |
| FR-SRCH-003 | US-SRCH-003 | AC-US-SRCH-003-01, -03, -04 | TST-SRCH-005, TST-SRCH-006 | MS-2 |
| FR-SRCH-004 | US-SRCH-003 | AC-US-SRCH-003-01, -02 | TST-SRCH-005 | MS-2 |
| FR-SRCH-005 | — | — | — | Post-MVP (`Won't`, ADR-015) |
| FR-SRCH-006 | US-VEH-007 | AC-US-VEH-007-01, -02 | TST-SRCH-007 | MS-2 |

## 7. Media and documents (`FR-MEDIA`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-MEDIA-001 | US-MEDIA-001 | AC-US-MEDIA-001-01 … -04 | TST-E2E-007, TST-FILE-009 | MS-2 |
| FR-MEDIA-002 | US-MEDIA-002 | AC-US-MEDIA-002-01 … -03 | TST-FILE-002, TST-FILE-007 | MS-2 |
| FR-MEDIA-003 | US-MEDIA-003 | AC-US-MEDIA-003-01 … -04 | TST-FILE-001, TST-FILE-004, TST-FILE-005 | MS-2 |
| FR-MEDIA-004 | US-MEDIA-001 | AC-US-MEDIA-001-01 | TST-FILE-009 | MS-2 |
| FR-MEDIA-005 | US-MEDIA-004 | AC-US-MEDIA-004-01, -02 | TST-FILE-010 | MS-2 |
| FR-MEDIA-006 | US-MEDIA-001, US-MEDIA-002 | AC-US-MEDIA-001-02, -03; AC-US-MEDIA-002-03 | TST-FILE-002, TST-FILE-003, TST-FILE-008 | MS-2 |

## 8. Lifecycle (`FR-LIFE`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-LIFE-001 | US-LIFE-001 | AC-US-LIFE-001-01 … -06 | TST-LIFE-001, TST-LIFE-002, TST-LIFE-003, TST-LIFE-006 | MS-3 |
| FR-LIFE-002 | US-LIFE-001 | AC-US-LIFE-001-01, -05 | TST-LIFE-005 | MS-3 |
| FR-LIFE-003 | US-LIFE-004 | AC-US-LIFE-004-01 … -03 | TST-LIFE-004 | MS-3 |
| FR-LIFE-004 | US-LIFE-005 | AC-US-LIFE-005-01 … -04 | TST-LIFE-008, TST-LIFE-010 | MS-5 |
| FR-LIFE-005 | US-LIFE-006 | AC-US-LIFE-006-01 … -03 | TST-LIFE-011 | MS-5 |
| FR-LIFE-006 | US-LIFE-007 | AC-US-LIFE-007-01, -03, -04 | TST-SALE-001, TST-SALE-002 | MS-5 |
| FR-LIFE-007 | US-LIFE-008, US-SALE-005 | AC-US-LIFE-008-01 … -03; AC-US-SALE-005-01 | TST-SALE-003, TST-SALE-009 | MS-5 |
| FR-LIFE-008 | US-LIFE-001, US-VEH-007 | AC-US-LIFE-001-01, AC-US-VEH-007-02 | TST-LIFE-009 | MS-3 |
| FR-LIFE-009 | US-SALE-003 | AC-US-SALE-003-03, -04 | TST-SALE-004, TST-SALE-005 | MS-4 |
| FR-LIFE-010 | US-LIFE-002 | AC-US-LIFE-002-01 … -04 | TST-LIFE-012, TST-LIFE-013 | MS-3 |
| FR-LIFE-011 | US-LIFE-003 | AC-US-LIFE-003-01 … -04 | TST-LIFE-014, TST-LIFE-015 | MS-3 |

## 9. Procurement and costs (`FR-PROC`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-PROC-001 | US-PROC-001 | AC-US-PROC-001-01, -02 | TST-PROC-001 | MS-4 |
| FR-PROC-002 | US-PROC-002 | AC-US-PROC-002-01 | TST-PROC-001 | MS-4 |
| FR-PROC-003 | US-PROC-002 | AC-US-PROC-002-02 … -04 | TST-PROC-002 | MS-4 |
| FR-PROC-004 | US-PROC-003 | AC-US-PROC-003-01 … -03 | TST-PROC-003 | MS-4 |
| FR-PROC-005 | US-PROC-004 | AC-US-PROC-004-01 … -03 | TST-PROC-005 | MS-4 |
| FR-PROC-006 | US-PROC-005, US-VEH-006 | AC-US-PROC-005-01 … -03; AC-US-VEH-006-01 | TST-PROC-004, TST-PROC-006 | MS-4 |
| FR-PROC-007 | US-PROC-006 | AC-US-PROC-006-01 | TST-FILE-004 | MS-4 |

## 10. Customers and sales (`FR-SALE`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-SALE-001 | US-SALE-001 | AC-US-SALE-001-01 … -03 | TST-E2E-004 | MS-5 |
| FR-SALE-002 | US-SALE-002, US-LIFE-005 | AC-US-SALE-002-01, -02 | TST-LIFE-008 | MS-5 |
| FR-SALE-003 | US-SALE-003, US-LIFE-007 | AC-US-SALE-003-01, -02; AC-US-LIFE-007-01, -05 | TST-SALE-001, TST-SALE-006, TST-SALE-007 | MS-5 |
| FR-SALE-004 | US-SALE-004 | AC-US-SALE-004-01, -02 | TST-SALE-008 | MS-5 |
| FR-SALE-005 | US-SALE-005, US-LIFE-008 | AC-US-LIFE-008-01, -02 | TST-SALE-003 | MS-5 |

## 11. Reports (`FR-RPT`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-RPT-001 | US-RPT-001 | AC-US-RPT-001-01, -02 | TST-RPT-001 | MS-6 |
| FR-RPT-002 | US-RPT-002 | AC-US-RPT-002-01 … -04 | TST-RPT-002 | MS-6 |
| FR-RPT-003 | US-RPT-003 | AC-US-RPT-003-01, -02, -05 | TST-RPT-004, TST-RPT-007 | MS-6 |
| FR-RPT-004 | US-RPT-003 | AC-US-RPT-003-01 | TST-RPT-009 | MS-6 |
| FR-RPT-005 | US-RPT-003 | AC-US-RPT-003-03, -04, -06 | TST-RPT-005, TST-RPT-006, TST-RPT-008 | MS-6 |

## 12. Audit (`FR-AUD`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-AUD-001 | US-AUD-001 | AC-US-AUD-001-01, -02 | TST-AUD-001 | MS-1+ |
| FR-AUD-002 | US-AUD-001 | AC-US-AUD-001-01, -03 | TST-AUD-005 | MS-7 |
| FR-AUD-003 | US-AUD-002 | AC-US-AUD-002-01 | TST-AUD-002 | MS-7 |
| FR-AUD-004 | US-AUD-002 | AC-US-AUD-002-02, -03 | TST-AUD-003, TST-AUD-004 | MS-7 |

## 13. Settings and notifications (`FR-SYS`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-SYS-001 | US-SYS-001 | AC-US-SYS-001-01 … -03 | TST-SYS-001, TST-SYS-002 | MS-7 |
| FR-SYS-002 | US-SYS-002 | AC-US-SYS-002-01 … -03 | TST-SYS-003 | MS-7 |
| FR-SYS-003 | — (engineering requirement) | AC-US-RBAC-006-01 (contract surface) | TST-X-004 | MS-2 |

## 13a. HR records (`FR-HR`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-HR-001 | US-HR-001 | AC-US-HR-001-01 … -03 | TST-HR-001 | MS-R7 |
| FR-HR-002 | US-HR-002 | AC-US-HR-002-01 … -03 | TST-HR-002 | MS-R7 |
| FR-HR-003 | US-HR-003 | AC-US-HR-003-01 … -03 | TST-HR-003 | MS-R7 |
| FR-HR-004 | US-HR-004 | AC-US-HR-004-01 … -03 | TST-HR-004 | MS-R7 |

## 13b. Due-In purchase intake (`FR-DUE`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-DUE-001 | US-DUE-001 | AC-US-DUE-001-04 | TST-DUE-001 | MS-R3 |
| FR-DUE-002 | US-DUE-001 | AC-US-DUE-001-01, -02 | TST-DUE-001 | MS-R3 |
| FR-DUE-003 | US-DUE-001 | AC-US-DUE-001-03 | TST-DUE-002 | MS-R3 |
| FR-DUE-004 | US-DUE-002 | AC-US-DUE-002-02, -04 | TST-DUE-003 | MS-R3 |
| FR-DUE-005 | US-DUE-002 | AC-US-DUE-002-01, -03 | TST-DUE-003 | MS-R3 |
| FR-DUE-006 | US-DUE-003 | AC-US-DUE-003-02, -03 | TST-DUE-004 | MS-R3 |
| FR-DUE-007 | US-DUE-004 | AC-US-DUE-004-01 … -03 | TST-DUE-005 | MS-R3 |
| FR-DUE-008 | US-DUE-005 | AC-US-DUE-005-01, -02 | TST-DUE-006 | MS-R3 |
| FR-DUE-009 | US-DUE-005 | AC-US-DUE-005-03, -04, -05 | TST-DUE-006 | MS-R3 |
| FR-DUE-010 | US-DUE-006 | AC-US-DUE-006-01, -02 | TST-DUE-007 | MS-R3 |
| FR-DUE-011 | US-DUE-005 | AC-US-DUE-005-01 | TST-DUE-006 | MS-R3 |
| FR-DUE-012 | US-DUE-006 | AC-US-DUE-006-03 | TST-DUE-007 | MS-R3 |
| FR-DUE-013 | US-DUE-003 | AC-US-DUE-003-01 | TST-DUE-004 | MS-R3 |
| FR-DUE-014 | US-DUE-006 | AC-US-DUE-006-04 | TST-DUE-008 | MS-R3 |
| FR-DUE-015 | US-DUE-006 | AC-US-DUE-006-07 | TST-DUE-009 | MS-R3 |
| FR-DUE-016 | US-DUE-006 | AC-US-DUE-006-06 | TST-DUE-009 | MS-R3 |
| FR-DUE-017 | US-DUE-006 | AC-US-DUE-006-05 | TST-DUE-010 | MS-R3 |
| FR-DUE-018 | US-DUE-006 | AC-US-DUE-006-01 | TST-DUE-007 | MS-R3 |
| FR-DUE-019 | US-DUE-005 | AC-US-DUE-005-05 | TST-DUE-006 | MS-R3 |
| FR-DUE-020 | US-DUE-003 | AC-US-DUE-003-02 | TST-DUE-004 | MS-R3 |
| FR-DUE-021 | US-DUE-006 | AC-US-DUE-006-08 | TST-DUE-011 | MS-R3 |
| FR-DUE-022 | US-DUE-006 | AC-US-DUE-006-09 | TST-DUE-011 | MS-R3 |
| FR-DUE-023 | US-DUE-006 | AC-US-DUE-006-10 | TST-DUE-012 | MS-R3 |
| FR-DUE-024 | US-DUE-006 | AC-US-NEWIN-009-05 | TST-DUE-013 | MS-R3 |

## 13c. New In record and preparation (`FR-NEWIN`)

> Renamed from `FR-STK` when the client confirmed this module is **New In** and Stock is a separate,
> later module (2026-12-03). The rename is a recorded one-time exception to the "IDs are permanent" rule.

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-NEWIN-001 | US-NEWIN-002 | AC-US-NEWIN-002-01 | TST-NEWIN-001 | MS-R3 |
| FR-NEWIN-002 | US-NEWIN-002 | AC-US-NEWIN-002-02, -04 | TST-NEWIN-001 | MS-R3 |
| FR-NEWIN-003 | US-NEWIN-002 | AC-US-NEWIN-002-03 | TST-NEWIN-002 | MS-R3 |
| FR-NEWIN-004 | US-NEWIN-001 | AC-US-NEWIN-001-01, -02 | TST-NEWIN-003 | MS-R3 |
| FR-NEWIN-005 | US-NEWIN-001 | AC-US-NEWIN-001-03 | TST-NEWIN-004 | MS-R3 |
| FR-NEWIN-006 | US-NEWIN-001 | AC-US-NEWIN-001-03 | TST-NEWIN-004 | MS-R3 |
| FR-NEWIN-007 | US-NEWIN-004 | AC-US-NEWIN-004-01 … -03 | TST-NEWIN-005 | MS-R3 |
| FR-NEWIN-008 | US-NEWIN-002 | AC-US-NEWIN-002-02 | TST-NEWIN-001 | MS-R3 |
| FR-NEWIN-009 | US-NEWIN-002 | AC-US-NEWIN-002-01 | TST-NEWIN-006 | MS-R3 |
| FR-NEWIN-010 | US-NEWIN-005 | AC-US-NEWIN-005-01, -04 | TST-NEWIN-007 | MS-R3 |
| FR-NEWIN-011 | US-NEWIN-005 | AC-US-NEWIN-005-03 | TST-NEWIN-007 | MS-R3 |
| FR-NEWIN-012 | US-NEWIN-005 | AC-US-NEWIN-005-02, -05 | TST-NEWIN-007 | MS-R3 |
| FR-NEWIN-013 | US-NEWIN-006 | AC-US-NEWIN-006-01, -02 | TST-NEWIN-008 | MS-R3 |
| FR-NEWIN-014 | US-NEWIN-006 | AC-US-NEWIN-006-04 | TST-NEWIN-009 | MS-R3 |
| FR-NEWIN-015 | US-NEWIN-006 | AC-US-NEWIN-006-03, -05, -06 | TST-NEWIN-009 | MS-R3 |
| FR-NEWIN-016 | US-NEWIN-003 | AC-US-NEWIN-003-01, -02 | TST-NEWIN-010 | MS-R3 |
| FR-NEWIN-017 | US-NEWIN-006 | AC-US-NEWIN-006-03 | TST-NEWIN-009 | MS-R3 |
| FR-NEWIN-018 | US-NEWIN-006 | AC-US-NEWIN-006-03 | TST-NEWIN-011 | MS-R3 |
| FR-NEWIN-019 | US-NEWIN-007 | AC-US-NEWIN-007-01 | TST-NEWIN-012 | MS-R3 |
| FR-NEWIN-020 | US-NEWIN-007 | AC-US-NEWIN-007-02, -03 | TST-NEWIN-013 | MS-R3 |
| FR-NEWIN-021 | US-NEWIN-004 | AC-US-NEWIN-004-04 | TST-NEWIN-014 | MS-R3 |
| FR-NEWIN-022 | US-NEWIN-004 | AC-US-NEWIN-004-05 | TST-NEWIN-014 | MS-R3 |
| FR-NEWIN-023 | US-NEWIN-004 | AC-US-NEWIN-004-06 | TST-NEWIN-014 | MS-R3 |
| FR-NEWIN-024 | US-NEWIN-008 | AC-US-NEWIN-008-01 | TST-NEWIN-015 | MS-R3 |
| FR-NEWIN-025 | US-NEWIN-008 | AC-US-NEWIN-008-02 | TST-NEWIN-015 | MS-R3 |
| FR-NEWIN-026 | US-NEWIN-008 | AC-US-NEWIN-008-03 | TST-NEWIN-016 | MS-R3 |
| FR-NEWIN-026a | US-NEWIN-008 | AC-US-NEWIN-008-07, -08 | TST-NEWIN-020 | MS-R3 |
| FR-NEWIN-026b | US-NEWIN-008 | AC-US-NEWIN-008-08 | TST-NEWIN-020 | MS-R3 |
| FR-NEWIN-027 | US-NEWIN-008 | AC-US-NEWIN-008-04, -05 | TST-NEWIN-016 | MS-R3 |
| FR-NEWIN-028 | US-NEWIN-008 | AC-US-NEWIN-008-04 | TST-NEWIN-017 | MS-R3 |
| FR-NEWIN-029 | US-NEWIN-008 | AC-US-NEWIN-008-06 | TST-NEWIN-017 | MS-R3 |
| FR-NEWIN-030 | US-NEWIN-009 | AC-US-NEWIN-009-01, -02 | TST-NEWIN-018 | MS-R3 |
| FR-NEWIN-030a | US-NEWIN-009 | AC-US-NEWIN-009-06, -07, -08 | TST-NEWIN-021 | MS-R3 |
| FR-NEWIN-030b | US-NEWIN-009 | AC-US-NEWIN-009-07 | TST-NEWIN-021 | MS-R3 |
| FR-NEWIN-031 | US-NEWIN-009 | AC-US-NEWIN-009-03 | TST-NEWIN-018 | MS-R3 |
| FR-NEWIN-032 | US-NEWIN-009 | AC-US-NEWIN-009-04, -05 | TST-NEWIN-019 | MS-R3 |
| FR-NEWIN-033 | US-NEWIN-007 | AC-US-NEWIN-007-02 | TST-NEWIN-013 | MS-R3 |

## 13d. Logistics and vehicle movement (`FR-LOG`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-LOG-001 | US-LOG-001 | AC-US-LOG-001-01 | TST-LOG-001 | MS-R6 |
| FR-LOG-002 | US-LOG-001 | AC-US-LOG-001-01, -03 | TST-LOG-001 | MS-R6 |
| FR-LOG-003 | US-LOG-003 | AC-US-LOG-003-01 | TST-LOG-002 | MS-R6 |
| FR-LOG-004 | US-LOG-002 | AC-US-LOG-002-02 | TST-LOG-003 | MS-R6 |
| FR-LOG-005 | US-LOG-002 | AC-US-LOG-002-01, -03 | TST-LOG-003 | MS-R6 |
| FR-LOG-006 | US-LOG-001 | AC-US-LOG-001-02 | TST-LOG-001 | MS-R6 |
| FR-LOG-007 | US-LOG-004 | AC-US-LOG-004-01 | TST-LOG-004 | MS-R6 |
| FR-LOG-008 | US-LOG-004 | AC-US-LOG-004-02 | TST-LOG-004 | MS-R6 |
| FR-LOG-009 | US-LOG-005 | AC-US-LOG-005-01 | TST-LOG-005 | MS-R6 |
| FR-LOG-010 | US-LOG-005 | AC-US-LOG-005-02, -03, -04 | TST-LOG-006 | MS-R6 |
| FR-LOG-011 | US-LOG-005 | AC-US-LOG-005-05 | TST-LOG-006 | MS-R6 |
| FR-LOG-012 | US-LOG-005 | AC-US-LOG-005-05 | TST-LOG-007 | MS-R6 |
| FR-LOG-012a | US-LOG-005, US-LOG-006 | AC-US-LOG-006-03, -04, -05 | TST-LOG-010 | MS-R6 |
| FR-LOG-012b | US-LOG-005, US-LOG-006 | AC-US-LOG-006-01, -02 | TST-LOG-010 | MS-R6 |
| FR-LOG-013 | US-LOG-003 | AC-US-LOG-003-02 | TST-LOG-008 | MS-R6 |
| FR-LOG-014 | US-LOG-003 | AC-US-LOG-003-03 | TST-LOG-008 | MS-R6 |
| FR-LOG-015 | US-LOG-004 | AC-US-LOG-004-03 | TST-LOG-009 | MS-R6 |
| FR-LOG-016 | US-LOG-007 | AC-US-LOG-007-01 | TST-LOG-011 | MS-R6 |
| FR-LOG-017 | US-LOG-008 | AC-US-LOG-008-01 | TST-LOG-012 | MS-R6 |
| FR-LOG-018 | US-LOG-009 | AC-US-LOG-009-01 | TST-LOG-013 | MS-R6 |
| FR-LOG-019 | US-LOG-010 | AC-US-LOG-010-01 | TST-LOG-014 | MS-R6 |
| FR-LOG-020 | US-LOG-011 | AC-US-LOG-011-01 | TST-LOG-015 | MS-R6 |
| FR-LOG-021 | US-LOG-012 | AC-US-LOG-012-01 | TST-LOG-016 | MS-R6 |
| FR-LOG-022 | US-LOG-013 | AC-US-LOG-013-01 | TST-LOG-017 | MS-R6 |
| FR-LOG-023 | US-LOG-014 | AC-US-LOG-014-01 | TST-LOG-018 | MS-R6 |
| FR-LOG-024 | US-LOG-008 | AC-US-LOG-008-02 | TST-LOG-012 | MS-R6 |
| FR-LOG-025 | US-LOG-007 | AC-US-LOG-007-02 | TST-LOG-011 | MS-R6 |
| FR-LOG-026 | US-LOG-014 | AC-US-LOG-014-02 | TST-LOG-018 | MS-R6 |

## 13e. Booking, diary and part exchange (`FR-BOOK`)

| FR | Story | Acceptance criteria | Tests | MS |
|---|---|---|---|---|
| FR-BOOK-001 | US-BOOK-001 | AC-US-BOOK-001-01, -02 | TST-BOOK-001 | MS-R3 |
| FR-BOOK-002 | US-BOOK-001 | AC-US-BOOK-001-01, -04 | TST-BOOK-001 | MS-R3 |
| FR-BOOK-003 | US-BOOK-002 | AC-US-BOOK-002-01 | TST-BOOK-002 | MS-R3 |
| FR-BOOK-004 | US-BOOK-003 | AC-US-BOOK-003-01 | TST-BOOK-003 | MS-R3 |
| FR-BOOK-005 | US-BOOK-003 | AC-US-BOOK-003-02 | TST-BOOK-003 | MS-R3 |
| FR-BOOK-006 | US-BOOK-003 | AC-US-BOOK-003-03 | TST-BOOK-003 | MS-R3 |
| FR-BOOK-007 | US-BOOK-002 | AC-US-BOOK-002-02 | TST-BOOK-002 | MS-R3 |
| FR-BOOK-008 | US-BOOK-004 | AC-US-BOOK-004-01, -02 | TST-BOOK-004 | MS-R3 |
| FR-BOOK-009 | US-BOOK-004 | AC-US-BOOK-004-03 | TST-BOOK-004 | MS-R3 |
| FR-BOOK-010 | US-BOOK-004 | AC-US-BOOK-004-04 | TST-BOOK-004 | MS-R3 |
| FR-BOOK-011 | US-BOOK-005 | AC-US-BOOK-005-01 | TST-BOOK-005 | MS-R3 |
| FR-BOOK-012 | US-BOOK-005 | AC-US-BOOK-005-02, -04 | TST-BOOK-005 | MS-R3 |
| FR-BOOK-013 | US-BOOK-005 | AC-US-BOOK-005-02 | TST-BOOK-005 | MS-R3 |
| FR-BOOK-014 | US-BOOK-006 | AC-US-BOOK-006-02 | TST-BOOK-006 | MS-R3 |
| FR-BOOK-015 | US-BOOK-006 | AC-US-BOOK-006-01 | TST-BOOK-006 | MS-R3 |
| FR-BOOK-016 | US-BOOK-006 | AC-US-BOOK-006-03, -04 | TST-BOOK-006 | MS-R3 |
| FR-BOOK-017 | US-BOOK-001 | AC-US-BOOK-001-03 | TST-BOOK-007 | MS-R3 |
| FR-BOOK-018 | US-BOOK-005 | AC-US-BOOK-005-03 | TST-BOOK-005 | MS-R3 |
| FR-BOOK-019 | US-BOOK-007 | AC-US-BOOK-007-01, AC-US-BOOK-007-02, AC-US-BOOK-007-03 | TST-BOOK-008 | MS-R3 |
| FR-CRM-001 | US-CRM-001 | AC-US-CRM-001-01 | TST-CRM-001 | MS-R4 |
| FR-CRM-002 | US-CRM-001 | AC-US-CRM-001-02 | TST-CRM-001 | MS-R4 |
| FR-CRM-003 | US-CRM-002 | AC-US-CRM-002-01 | TST-CRM-002 | MS-R4 |
| FR-CRM-004 | US-CRM-001 | AC-US-CRM-001-03 | TST-CRM-001 | MS-R4 |
| FR-CRM-005 | US-CRM-003 | AC-US-CRM-003-01, AC-US-CRM-003-02 | TST-CRM-003 | MS-R4 |
| FR-CRM-006 | US-CRM-004 | AC-US-CRM-004-02 | TST-CRM-004 | MS-R4 |
| FR-CRM-007 | US-CRM-004 | AC-US-CRM-004-01 | TST-CRM-004 | MS-R4 |
| FR-CRM-008 | US-CRM-005 | AC-US-CRM-005-01, AC-US-CRM-005-02, AC-US-CRM-005-03 | TST-CRM-005 | MS-R4 |
| FR-CRM-009 | US-CRM-005 | AC-US-CRM-005-01 | TST-CRM-005 | MS-R4 |
| FR-CRM-010 | US-CRM-006 | AC-US-CRM-006-01, AC-US-CRM-006-02 | TST-CRM-006 | MS-R4 |
| FR-CRM-011 | US-CRM-007 | AC-US-CRM-007-01, AC-US-CRM-007-02 | TST-CRM-007 | MS-R4 |
| FR-CRM-012 | US-CRM-008 | AC-US-CRM-008-01, AC-US-CRM-008-02 | TST-CRM-008 | MS-R4 |
| FR-CRM-013 | US-CRM-009 | AC-US-CRM-009-01 | TST-CRM-009 | MS-R3 |
| FR-CRM-014 | US-CRM-009 | AC-US-CRM-009-02 | TST-CRM-009 | MS-R3 |
| FR-CRM-015 | US-CRM-010 | AC-US-CRM-010-03 | TST-CRM-010 | MS-R4 |
| FR-CRM-016 | US-CRM-010 | AC-US-CRM-010-03 | TST-CRM-010 | MS-R4 |
| FR-CRM-017 | US-CRM-010 | AC-US-CRM-010-02 | TST-CRM-010 | MS-R4 |
| FR-CRM-018 | US-CRM-011 | AC-US-CRM-011-01 | TST-CRM-011 | MS-R4 |
| FR-CRM-019 | US-CRM-011 | AC-US-CRM-011-02 | TST-CRM-011 | MS-R4 |
| FR-CRM-020 | US-CRM-010 | AC-US-CRM-010-01 | TST-CRM-010 | MS-R4 |
| FR-CRM-021 | US-CRM-012 | AC-US-CRM-012-01 | TST-CRM-012 | MS-R3 |
| FR-CRM-022 | US-CRM-012 | AC-US-CRM-012-02 | TST-CRM-012 | MS-R3 |
| FR-CRM-023 | US-CRM-012 | AC-US-CRM-012-03 | TST-CRM-012 | MS-R3 |
| FR-CRM-024 | US-CRM-013 | AC-US-CRM-013-01 | TST-CRM-013 | MS-R4 |
| FR-JOB-001 | US-JOB-001 | AC-US-JOB-001-01, AC-US-JOB-001-02, AC-US-JOB-001-03 | TST-JOB-001 | MS-R5 |
| FR-JOB-002 | US-JOB-002 | AC-US-JOB-002-01, AC-US-JOB-002-02 | TST-JOB-002 | MS-R5 |
| FR-JOB-003 | US-JOB-002 | AC-US-JOB-002-03 | TST-JOB-002 | MS-R5 |
| FR-JOB-004 | US-JOB-001, US-JOB-006 | AC-US-JOB-006-01 | TST-JOB-006 | MS-R5 |
| FR-JOB-005 | US-JOB-003 | AC-US-JOB-003-01, AC-US-JOB-003-03 | TST-JOB-003 | MS-R5 |
| FR-JOB-006 | US-JOB-003 | AC-US-JOB-003-02 | TST-JOB-003 | MS-R5 |
| FR-JOB-007 | US-JOB-005 | AC-US-JOB-005-01, AC-US-JOB-005-02 | TST-JOB-005 | MS-R5 |
| FR-JOB-008 | US-JOB-004 | AC-US-JOB-004-01 | TST-JOB-004 | MS-R5 |
| FR-JOB-009 | US-JOB-004 | AC-US-JOB-004-02 | TST-JOB-004 | MS-R5 |
| FR-MOB-001 | US-MOB-001 | AC-US-MOB-001-01 | TST-MOB-001 | MS-R5 |
| FR-MOB-002 | US-MOB-001 | AC-US-MOB-001-02, AC-US-MOB-001-03 | TST-MOB-001 | MS-R5 |
| FR-MOB-003 | US-MOB-002 | AC-US-MOB-002-01, AC-US-MOB-002-02 | TST-MOB-002 | MS-R5 |
| FR-MOB-004 | US-MOB-003 | AC-US-MOB-003-03 | TST-MOB-003 | MS-R5 |
| FR-MOB-005 | US-MOB-003 | AC-US-MOB-003-01, AC-US-MOB-003-02 | TST-MOB-003 | MS-R5 |
| FR-MOB-006 | US-MOB-004 | AC-US-MOB-004-01, AC-US-MOB-004-02 | TST-MOB-004 | MS-R5 |
| FR-MOB-007 | US-MOB-004 | AC-US-MOB-004-03 | TST-MOB-004 | MS-R5 |
| FR-MOB-008 | US-MOB-005 | AC-US-MOB-005-01, AC-US-MOB-005-02, AC-US-MOB-005-03 | TST-MOB-005 | MS-R5 |
| FR-MOB-009 | US-MOB-006 | AC-US-MOB-006-01, AC-US-MOB-006-02 | TST-MOB-006 | MS-R5 |
| FR-MET-001 | US-MET-001 | AC-US-MET-001-01, AC-US-MET-001-02 | TST-MET-001 | MS-R5 |
| FR-MET-002 | US-MET-001, US-MET-003 | AC-US-MET-003-01, AC-US-MET-003-02 | TST-MET-003 | MS-R5 |
| FR-MET-003 | US-MET-002 | AC-US-MET-002-03 | TST-MET-002 | MS-R5 |
| FR-MET-004 | US-MET-002 | AC-US-MET-002-01 | TST-MET-002 | MS-R5 |
| FR-MET-005 | US-MET-002 | AC-US-MET-002-02 | TST-MET-002 | MS-R5 |
| FR-MET-006 | US-MET-004 | AC-US-MET-004-01 | TST-MET-004 | MS-R5 |
| FR-MET-007 | US-MET-004 | AC-US-MET-004-03 | TST-MET-004 | MS-R5 |
| FR-MET-008 | US-MET-004 | AC-US-MET-004-02 | TST-MET-004 | MS-R5 |
| FR-PAY-001 | US-PAY-001 | AC-US-PAY-001-01 | TST-PAY-001 | MS-R3 |
| FR-PAY-002 | US-PAY-003 | AC-US-PAY-003-01, AC-US-PAY-003-02, AC-US-PAY-003-03 | TST-PAY-003 | MS-R3 |
| FR-PAY-003 | US-PAY-002 | AC-US-PAY-002-01 | TST-PAY-002 | MS-R3 |
| FR-PAY-004 | US-PAY-001 | AC-US-PAY-001-02 | TST-PAY-001 | MS-R3 |
| FR-PAY-005 | US-PAY-001 | AC-US-PAY-001-03 | TST-PAY-001 | MS-R3 |
| FR-PAY-006 | US-PAY-001 | AC-US-PAY-001-04, AC-US-PAY-004-02 | TST-PAY-001 | MS-R3 |
| FR-PAY-007 | US-PAY-003 | AC-US-PAY-001-01 | TST-PAY-001 | MS-R3 |
| FR-PAY-008 | US-PAY-004 | AC-US-PAY-004-01, AC-US-PAY-004-02 | TST-PAY-004 | MS-R3 |
| FR-PAY-009 | US-PAY-002 | AC-US-PAY-002-03 | TST-PAY-002 | MS-R3 |
| FR-PAY-010 | US-PAY-002 | AC-US-PAY-002-02 | TST-PAY-002 | MS-R3 |
| FR-PAY-011 | US-PAY-004 | AC-US-PAY-003-02 | TST-PAY-003 | MS-R3 |
| FR-PAY-012 | US-PAY-004 | AC-US-PAY-004-03 | TST-PAY-004 | MS-R3 |
| FR-PAY-013 | US-PAY-005 | AC-US-PAY-005-01 | TST-PAY-005 | MS-R3 |
| FR-JOB-010 | US-JOB-007 | AC-US-JOB-007-01, AC-US-JOB-007-02, AC-US-JOB-007-03 | TST-JOB-007 | MS-R5 |
| FR-NEWIN-090 | US-NEWIN-010 | AC-US-NEWIN-010-01, AC-US-NEWIN-010-02, AC-US-NEWIN-010-03 | TST-NEWIN-010 | MS-R5 |
| FR-BOOK-020 | US-BOOK-008 | AC-US-BOOK-008-01, AC-US-BOOK-008-02 | TST-BOOK-009 | MS-R3 |
| FR-BOOK-021 | US-BOOK-009 | AC-US-BOOK-009-01 | TST-BOOK-010 | MS-R3 |
| FR-BOOK-022 | US-BOOK-009 | AC-US-BOOK-009-02 | TST-BOOK-010 | MS-R3 |
| FR-BOOK-023 | US-BOOK-010 | AC-US-BOOK-010-01, AC-US-BOOK-010-02 | TST-BOOK-011 | MS-R3 |
| FR-BOOK-024 | US-BOOK-011 | AC-US-BOOK-011-01 | TST-BOOK-012 | MS-R3 |
| FR-BOOK-025 | US-BOOK-011 | AC-US-BOOK-011-02 | TST-BOOK-012 | MS-R3 |
| FR-BOOK-026 | US-BOOK-012 | AC-US-BOOK-012-01 | TST-BOOK-013 | MS-R3 |
| FR-BOOK-027 | US-BOOK-012 | AC-US-BOOK-012-02 | TST-BOOK-013 | MS-R3 |
| FR-BOOK-028 | US-BOOK-013 | AC-US-BOOK-013-01 | TST-BOOK-014 | MS-R3 |
| FR-BOOK-029 | US-BOOK-013 | AC-US-BOOK-013-02 | TST-BOOK-014 | MS-R3 |
| FR-BOOK-030 | US-BOOK-013 | AC-US-BOOK-013-03 | TST-BOOK-014 | MS-R3 |
| FR-BOOK-031 | US-BOOK-013 | AC-US-BOOK-013-01 | TST-BOOK-014 | MS-R3 |
| FR-BOOK-032 | US-BOOK-014 | AC-US-BOOK-014-01 | TST-BOOK-015 | MS-R3 |
| FR-BOOK-033 | US-BOOK-015 | AC-US-BOOK-015-01 | TST-BOOK-016 | MS-R3 |
| FR-BOOK-034 | US-BOOK-015 | AC-US-BOOK-015-03 | TST-BOOK-016 | MS-R3 |
| FR-BOOK-035 | US-BOOK-015 | AC-US-BOOK-015-04 | TST-BOOK-016 | MS-R3 |
| FR-BOOK-036 | US-BOOK-015 | AC-US-BOOK-015-02, AC-US-BOOK-015-05 | TST-BOOK-016 | MS-R3 |
| FR-BOOK-037 | US-BOOK-016 | AC-US-BOOK-016-01, AC-US-BOOK-016-02 | TST-BOOK-017 | MS-R3 |
| FR-BOOK-038 | US-BOOK-017 | AC-US-BOOK-017-01, AC-US-BOOK-017-02 | TST-BOOK-018 | MS-R3 |
| FR-BOOK-039 | US-BOOK-018 | AC-US-BOOK-018-01 | TST-BOOK-019 | MS-R3 |
| FR-BOOK-040 | US-BOOK-018 | AC-US-BOOK-018-02 | TST-BOOK-019 | MS-R3 |
| FR-CRM-025 | US-CRM-014 | AC-US-CRM-014-01, AC-US-CRM-014-03 | TST-CRM-014 | MS-R3 |
| FR-CRM-026 | US-CRM-014 | AC-US-CRM-014-02 | TST-CRM-014 | MS-R3 |
| FR-CRM-027 | US-CRM-015 | AC-US-CRM-015-01, AC-US-CRM-015-03 | TST-CRM-015 | MS-R3 |
| FR-CRM-028 | US-CRM-015 | AC-US-CRM-015-02 | TST-CRM-015 | MS-R3 |
| FR-CRM-029 | US-CRM-014 | AC-US-CRM-014-04 | TST-CRM-014 | MS-R3 |
| FR-CRM-030 | US-CRM-016 | AC-US-CRM-016-01, AC-US-CRM-016-02 | TST-CRM-016 | MS-R3 |
| FR-CRM-031 | US-CRM-017 | AC-US-CRM-017-01, AC-US-CRM-017-02 | TST-CRM-017 | MS-R3 |
| FR-CRM-032 | US-CRM-017 | AC-US-CRM-017-03 | TST-CRM-017 | MS-R3 |
| FR-CRM-033 | US-CRM-018 | AC-US-CRM-018-01, AC-US-CRM-018-02 | TST-CRM-018 | MS-R3 |
| FR-CRM-034 | US-CRM-018 | AC-US-CRM-018-03 | TST-CRM-018 | MS-R3 |
| FR-CRM-035 | US-CRM-019 | AC-US-CRM-019-01 | TST-CRM-019 | MS-R3 |
| FR-CRM-036 | US-CRM-020 | AC-US-CRM-020-01 | TST-CRM-020 | MS-R3 |
| FR-CRM-037 | US-CRM-020 | AC-US-CRM-020-02, AC-US-CRM-020-03 | TST-CRM-020 | MS-R3 |
| FR-CRM-038 | US-CRM-021 | AC-US-CRM-021-01, AC-US-CRM-021-02 | TST-CRM-021 | MS-R3 |
| FR-CRM-039 | US-CRM-020 | AC-US-CRM-020-04 | TST-CRM-020 | MS-R3 |
| FR-CRM-040 | US-CRM-022 | AC-US-CRM-022-01, AC-US-CRM-022-02 | TST-CRM-022 | MS-R3 |
| FR-CRM-041 | US-CRM-023 | AC-US-CRM-023-01, AC-US-CRM-023-02 | TST-CRM-023 | MS-R3 |
| FR-CRM-042 | US-CRM-023 | AC-US-CRM-023-03 | TST-CRM-023 | MS-R3 |
| FR-CRM-043 | US-CRM-023 | AC-US-CRM-023-04 | TST-CRM-023 | MS-R3 |
| FR-CRM-044 | US-CRM-014 | AC-US-CRM-014-05 | TST-CRM-014 | MS-R3 |
| FR-CRM-045 | US-CRM-024 | AC-US-CRM-024-01 | TST-CRM-024 | MS-R3 |
| FR-CRM-046 | US-CRM-026 | AC-US-CRM-026-01, AC-US-CRM-026-02 | TST-CRM-026 | MS-R3 |
| FR-CRM-047 | US-CRM-025 | AC-US-CRM-025-01, AC-US-CRM-025-03 | TST-CRM-025 | MS-R3 |
| FR-CRM-048 | US-CRM-025 | AC-US-CRM-025-02, AC-US-CRM-025-04 | TST-CRM-025 | MS-R3 |
| FR-CRM-049 | US-CRM-024 | AC-US-CRM-024-02 | TST-CRM-024 | MS-R3 |
| FR-CRM-050 | US-CRM-027 | AC-US-CRM-027-01, AC-US-CRM-027-02 | TST-CRM-027 | MS-R3 |
| FR-CRM-051 | US-CRM-026 | AC-US-CRM-026-03 | TST-CRM-026 | MS-R3 |

## 14. Security denial stories

| Story | Acceptance criteria | Enforced by | Tests |
|---|---|---|---|
| US-DENY-001 | AC-US-DENY-001-01 | `FieldAccessPolicy` for JSON, dashboard cards and export columns | TST-RBAC-002, TST-RBAC-003, TST-RPT-003, TST-E2E-005 |
| US-DENY-002 | AC-US-DENY-002-01 | Privilege-escalation guards in the role services | TST-RBAC-004, TST-RBAC-005 |
| US-DENY-003 | AC-US-DENY-003-01 | Per-endpoint permission | TST-RBAC-013, TST-LIFE-003 |
| US-DENY-004 | AC-US-DENY-004-01 | `security_version` filter and session deletion | TST-RBAC-009, TST-X-005 |
| US-DENY-005 | AC-US-DENY-005-01 | Default-deny security chain | TST-RBAC-014, TST-AUTH-002 |
| US-DENY-006 | AC-US-DENY-006-01, AC-US-DENY-006-02 | Document permission check and storage isolation | TST-FILE-001, TST-FILE-004, TST-FILE-005 |
| US-DENY-007 | AC-US-DENY-007-01 | CSV/XLSX escaping | TST-RPT-004, TST-RPT-009 |
| US-DENY-008 | AC-US-DENY-008-01 | Last-admin protection | TST-RBAC-006, TST-X-006 |

## 14a. Cross-cutting requirements

These are controls exercised across many stories rather than a single one. Each is traced directly to tests.

| FR | Control | Tests |
|---|---|---|
| FR-AUTH-010 | CSRF on every state-changing request | TST-AUTH-013, TST-AUTH-014 |
| FR-RBAC-010 | Server-side enforcement on every endpoint | TST-RBAC-001, TST-RBAC-011 |
| FR-DASH-005 | KPI definitions identical to reports | TST-DASH-001, TST-DASH-005 |
| FR-LIFE-002 | Status history append-only | TST-LIFE-005 |
| FR-MEDIA-006 | Upload validation and sanitisation | TST-FILE-002, TST-FILE-003, TST-FILE-008 |
| FR-SRCH-005 | Saved filters — `Won't` in MVP (ADR-015) | — |

| TST | Covers |
|---|---|
| TST-SALE-010 | AC-US-LIFE-007-06 |
| TST-SALE-011 | AC-US-DENY-004-01 |
| TST-SALE-012 | AC-US-DENY-001-01 |
| TST-FILE-006 | AC-US-MEDIA-001-04 |
| TST-FILE-011 | AC-US-MEDIA-001-04 |
| TST-X-005 | AC-US-DENY-004-01 |
| TST-X-006 | AC-US-DENY-008-01 |
| TST-RBAC-013 | AC-US-DENY-003-01 |
| TST-RBAC-014 | AC-US-DENY-005-01 |

## 14c. Cross-cutting and end-to-end tests

| Test | Purpose | Criteria |
|---|---|---|
| TST-X-001 | Logs contain no credentials, tokens or customer contact details | NFR-017 |
| TST-X-002 | Error responses never include stack traces or SQL | API §1.1 |
| TST-X-003 | Money serialised as two-decimal strings everywhere | PRD §7.1 |
| TST-X-004 | OpenAPI valid; generated client matches the committed client | NFR-018, FR-SYS-003 |
| TST-E2E-001 | Login → dashboard KPIs match seeded data | AC-US-DASH-004-01 |
| TST-E2E-002 | Intake wizard → purchase line → approval → arrival | AC-US-VEH-002-01 |
| TST-E2E-003 | Inspection → preparation cost → publish | AC-US-LIFE-004-01 |
| TST-E2E-004 | Publish → reserve → sell → deliver | AC-US-SALE-001-01 |
| TST-E2E-005 | Sales Executive sees no cost, margin or minimum price anywhere | AC-US-DENY-001-01 |
| TST-E2E-006 | Invite, assign role, revoke role, access lost | AC-US-RBAC-002-01 |
| TST-E2E-007 | Document upload and restricted download denial | AC-US-MEDIA-002-01 |
| TST-E2E-008 | Report export succeeds; button absent without permission | AC-US-RPT-003-01 |
| TST-E2E-009 | Edit conflict: stale version shows the reload prompt | AC-US-VEH-003-02 |

## 15. Non-functional requirements

| NFR | Verification | Evidence |
|---|---|---|
| NFR-001 | k6 vehicle list load test | AC-106 |
| NFR-002 | k6 vehicle detail load test | AC-107 |
| NFR-003 | k6 dashboard load test, cold and cached | AC-108 |
| NFR-004 | 10k-row export test with heap assertion | TST-RPT-007, AC-109 |
| NFR-005 | k6 50-user scenario | AC-110 |
| NFR-006 | Uptime check over 30 days | AC-111 |
| NFR-007 | Restore drill timing | AC-112 |
| NFR-008 | axe-core on every route | AC-113 |
| NFR-009 | Playwright browser/viewport matrix | AC-114 |
| NFR-010 | API upload limit tests | TST-FILE-008, AC-115 |
| NFR-011 | Argon2 parameter and re-hash test | TST-AUTH-012 |
| NFR-012 | Audit write timing integration test | TST-AUD-001 |
| NFR-013 | Retention table review | AC-145 |
| NFR-014 | Formatter unit tests and UI review | AC-116 |
| NFR-015 | CI deploy timing | AC-117, AC-118 |
| NFR-016 | Backup inspection | AC-119 |
| NFR-017 | Log capture review | TST-X-001, AC-120 |
| NFR-018 | OpenAPI validity and client drift check | TST-X-004, AC-121 |
| NFR-019 | Migration timing on seeded data | AC-123 |
| NFR-020 | Vite bundle budget check | AC-122 |

## 16. Orphan report

| Kind | Count | Orphans |
|---|---|---|
| Functional requirements | 81 | 0 |
| Requirements deliberately out of scope | 1 (`FR-SRCH-005`, `Won't`, ADR-015) | — |
| Engineering requirements without a user-facing story | 1 (`FR-SYS-003`, verified by contract test) | — |
| User stories | 60 (52 functional + 8 denial) | 0 without acceptance criteria |
| Acceptance criteria | 196 | 0 without a test |
| Tests | 122 | 0 without a criterion |
| Endpoints | 100 | 0 without a permission or explicit public classification |
| Routes | 30 | 0 without a permission or explicit public classification |
| Permissions | 31 | 0 unused; 0 referenced but undefined |
| Vehicle statuses | 16 | 0 mismatched across ERD, transitions, API, UI |
| Transition rows | 24 | 0 without a permission and an audit event |

Counts are the values `scripts/doc-lint.mjs` reconciles; if a document adds a row without updating this table, the lint fails rather than silently disagreeing.

## 17. Coverage by milestone

| Milestone | FRs in scope | Stories | Primary test suites |
|---|---|---|---|
| MS-0 | — | — | TST-X-001…004, smoke |
| MS-1 | AUTH 11, RBAC 12 | 16 + 8 denial | TST-AUTH-001…015, TST-RBAC-001…012 |
| MS-2 | VEH 001–005, SRCH 001–004, 006, MEDIA 001–006 | 17 | TST-VEH-001…005, TST-SRCH-001…007, TST-FILE-001…010 |
| MS-3 | LIFE 001–003, 008, 010, 011 | 4 | TST-LIFE-001…009, 012–015 |
| MS-4 | PROC 001–007, VEH 006, LIFE 009 | 8 | TST-PROC-001…006, TST-SALE-004…005 |
| MS-5 | SALE 001–005, LIFE 004–007 | 9 | TST-SALE-001…010, TST-LIFE-010…011 |
| MS-6 | DASH 001–005, RPT 001–005 | 7 | TST-DASH-001…005, TST-RPT-001…009 |
| MS-7 | AUD 001–004, SYS 001–003 | 4 | TST-AUD-001…005, TST-SYS-001…003 |

## 18. Maintenance

- Add a requirement: create the `FR-` row in the PRD, a story, at least one criterion, at least one test, then a row here.
- Remove a requirement: mark it `Won't` with an ADR reference; never delete the row, because its ID may be referenced by tests and audit events.
- Renumbering is prohibited; IDs are permanent.
- The matrix is checked in CI by `scripts/doc-lint.mjs`, which resolves every ID reference and reports orphans.
