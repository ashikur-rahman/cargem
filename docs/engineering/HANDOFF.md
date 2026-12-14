# HANDOFF — Resume Here

> **Purpose:** everything a fresh session needs to continue without re-reading the whole planning set.
> **Read this first, then run `node scripts/session-start.mjs`, then the newest `docs/journal/` entry.**
> **Last updated:** 2026-12-14 · branch `docs/rebaseline` · the script prints the exact commit.

---

## 0. Where to start, right now

### 0.0 Baseline verified 2026-12-14 — read this before anything below

[The 2026-12-14 journal](../journal/2026-12-14-baseline-verification.md) is the current position. **Measured,
executed:** Flyway `V1–V19` apply to a clean PostgreSQL 16 (`V19` included); `./gradlew test` **71/71**;
`./gradlew securityTest` **26/26**; `./gradlew integrationTest` **0 tests — empty suite, not a pass** (`D-011`);
frontend build clean, `npm test` **13/13**, lint clean. The "88 backend tests" below is superseded.

**The application did not start against PostgreSQL before this session** — three boot defects (`D-007` CHAR
mapping, `D-008` missing `IdentityPort` implementation, `D-009` stale JPQL) plus stale security fixtures
(`D-010`). All fixed; see `DEFECT_REGISTER`.

**Machine note:** on Docker Engine 29, Testcontainers 1.21.0 needs `%USERPROFILE%\.docker-java.properties` with
`api.version=1.44` (`D-012`). Without it every `@SpringBootTest` fails with "Could not find a valid Docker
environment".

**Phase 1 slice 1 done (same day):** `CONTROLLER` (10 codes) and `RECEPTIONIST` (3 codes) seeded by `V19_1`
(`ADR-093`), existing §14 codes only — `users.manage_salespeople` and `crm.book_appointment` are still not
created. `PermissionMatrixTest` covers both roles' grants and refusals; `securityTest` **31/31**. It also caught
`D-013` (lead creation 500 since `V19`), now fixed. Tenancy keeps `V20–V23`.

**Tenancy design review written (same day, analysis only):**
[TENANCY_DESIGN_REVIEW_2026-12-14](./TENANCY_DESIGN_REVIEW_2026-12-14.md). Key findings: the app connects as a
superuser, so RLS needs separate owner/app roles (`TQ-7`); `set_config(…, true)` in `doBegin` is pool-safe
(tested); plain FKs cross tenants, so child tables need composite FKs.

**Revision 2 (same day):** direction received on `TQ-1` (multi-membership), `TQ-2` (dealership roles, separate site access), `TQ-12` (`dealership_id`), `TQ-4a` (default site Rainham, configurable; yard mapping to come from the user). Ten questions remain open and five are new (`TQ-14…18`); see the review §9.

**Revision 3 (same day):** site = vehicle position with per-site lat/long/radius; leads backfill to Rainham; codes confirmed; current users all sites. **Revision 4 (13:06):** `TQ-1R` resolved — one dealership per user, many sites per dealership.

**Revision 5 (13:13):** `MD-08` approved — platform authority separate from dealership RBAC; `ADR-094` proposed (own catalogue + per-person assignments); review §11.

**Revision 6 (13:19):** `TQ-22` approved (eight platform codes); `TQ-20` answered (Gulam Rabbani, Ashikur Rahman). Nothing but final approval blocks V20.

**V20 implemented and tested (2026-12-14, `MD-09`).** `V20__tenancy_foundation.sql`: dealerships, sites, memberships, site access, support grants, platform catalogue and assignments; Cargem + four sites, Rainham default; existing users → one Cargem membership, `ALL` sites, status-validated. Tests: integrationTest 18/18, test 71/71, securityTest 31/31, build green. Applied only to throwaway databases. **Not demonstrated** in a browser — nothing user-facing changed.

**V21 + V21_1 implemented and tested (2026-12-14 14:22 authorisation).** `dealership_id` on 24 existing tables with a transitional Cargem default (no row rewrite); `leads.site_id` (Rainham default), `vehicles.current_site_id`, `stock_locations.site_id` (NULL); `audit_logs.support_grant_id`; memberships for users created after V20; `user_activity_log` (partitioned, storage only, `MD-10`). Tests: integrationTest 27/27, test 71/71, securityTest 31/31, build green. Throwaway databases only.

**Next action:** user reviews V21. Not authorised: V22, V23, platform bootstrap (usernames `gulam`, `ashikur` now known). Pending from the user: yard-area mapping (`TQ-5`).
authentication/authorisation changes, applying migrations.
