# What must be done before CRM development starts

> **Owner:** the user (decisions), Claude (engineering). **Written:** 2026-12-14 16:20, at the request of
> the user ("give me a report on what needs to be done before starting development"). **Status vocabulary:**
> `AGENTS.md` §9.1. This is a dated checklist, not a source of truth: each item points at its owning document.

## 1. Where things stand

The tenancy groundwork the brief put first (Phase 1) is **implemented and tested** up to `V22_2`:
dealerships, sites, memberships, per-dealership roles and data, the yard areas, the one-time platform
administrator setup and the sign-in lockout fix. Final run 2026-12-14: `test` 73/73, `integrationTest` 41/41,
`securityTest` 51/51, build, format check and `doc-lint` green. It has run **only on throwaway databases**. It is
**not demonstrated** in a browser and **not deployed**.

"Development" below means Phase 2 of the brief, CRM core, and everything after it.

## 2. Must be done first (blocks development)

| # | Item | Who | Why it blocks | Owning document |
|---|---|---|---|---|
| 1 | **Merge `docs/rebaseline` into `main`** after review | User | All V20–V22 work and the planning rebaseline live only on this branch. New work started from `main` would fork from a pre-tenancy schema | — |
| 2 | **Apply V20–V22_2 to your local development database** (`docker_pgdata`) | User approves, Claude runs | Your local database is still at V19. **Starting the app from this branch** (`bootRun` or `docker compose up`) **applies V20–V22_2 to it automatically** (`spring.flyway.enabled: true`). Back it up first. Everyone has to sign in again afterwards. Until then, do not start this branch against that database | `TENANCY_DESIGN_REVIEW` §0.7 |
| 3 | **Create the accounts `gulam` and `ashikur`**, then set `BOOTSTRAP_PLATFORM_ADMINS=gulam,ashikur` | User (or an existing administrator) | The setup assigns platform authority only to existing, active accounts. It creates no accounts | `CICD_STRATEGY` env table |
| 4 | **Browser walkthrough of the tenancy change** (demo gate) | Claude, then the user | Nothing since V19 has been clicked through. The gate needs a written guide in `docs/demos/` | `AGENTS.md` §8b |
| 5 | **Decide on V23 (row-level security in the database)** | User | V22 isolates data in the application. V23 adds a second, database-level wall. It needs separate owner and application database roles (`TQ-7`), because the app currently connects as a superuser, which bypasses row-level security. Recommended **before** a second dealership or real customer data exists, not necessarily before CRM work | `TENANCY_DESIGN_REVIEW` §9, `TQ-7` |
| 6 | **Enforce `TQ-8`**: dealership administrators may not edit global role definitions | Claude | Approved 13:43, not yet enforced. It is harmless while Cargem is the only dealership. It **must** ship before any second dealership is created | `TENANCY_DESIGN_REVIEW` `TQ-8` |

## 3. Business answers CRM core needs (the brief says: do not guess)

| ID | Question | Blocks |
|---|---|---|
| `Q-073` | **Answered 16:33:** a lead becomes a deal at zero balance (deposit paid, nothing due); deals in their own table; leads linked to vehicles for purchasing insight. `Q-080` answered 16:41: one deal per lead; a second purchase needs a new lead. | Lead → deal conversion |
| `Q-074` | Is the two-day viewing gap calendar days, business days or 48 hours, counted from the viewing or from the booking? | Viewing follow-up rule |
| `Q-075` | Does the performance matrix count leads **currently** in a stage, or leads that **ever reached** it? | CRM metrics |
| `Q-077` | **Answered 16:33:** weight sets the order; equal weights round-robin; with nobody eligible, leads wait and are re-checked every 10 minutes until a manager stops it. `Q-081` answered 16:41: sales role, working today, not on holiday, under a configurable open-lead cap (default 15); exact weights; the existing on/off setting. | Automatic assignment (`MD-06`) also needs HR rota and holiday data, which are not built yet. Manual assignment can proceed without it |
| `Q-079` | Is the 48-hour lead review approved? If so, what counts as inactivity, clock or business hours, and who is notified? | `MD-07`, not built |
| `Q-027` | Which lead fields does each portal actually send? | Partner intake mapping. **Blocked**: there are no provider API docs |
| `Q-065` | One real message per lead source (Auto Trader, CarGurus, AA, Carwow, Cazoo, eBay Motors Group, ClickDealer) | Email lead parsing. **Deferred** |
| `Q-050` | WhatsApp: Cloud API, Business app, or click-to-chat only? | WhatsApp channel |

CRM core can **start** on the parts that need none of these: manual assignment, lead detail, notes and
activities, and customers. The items above gate specific features, not the phase.

## 4. Needed later, not for CRM core

| ID | Item | Blocks |
|---|---|---|
| `OD-009` | Hosting, domain and SMTP provider; credentials | Any staging or production environment |
| `OD-002` | VAT invoices issued by an external accounting system; margin scheme confirmed | Deals and sales (MS-4) |
| `OD-005` | Who approves below-minimum sales | Deals and sales (MS-4) |
| `OD-004` | Publication gate values | Vehicle publishing (MS-3) |
| `BD-001`, `BD-003`, `BD-004`, `BD-008`, `OD-PAY-1`, `OD-MET-1` | Deposit, refund, tax-point and cash-balance rules | Payments |
| `TQ-23`…`TQ-26` | Site editing, support-grant visibility, step-up sign-in for platform actions, support-mode audit | Platform screens and APIs |
| Platform APIs | Screens and endpoints for platform administrators. Until they exist, `gulam` and `ashikur` hold the assignment but have nothing to use it on | Running a second dealership |
| Activity capture | `user_activity_log` exists as storage only (`MD-10`); you said you will name the trigger points | Admin activity viewing |

## 5. Known defects carried forward

- `D-017` (low): staff lead creation is audited as `USER_UPDATED` instead of `LEAD_CREATED`.
  The fix is small, and Claude will make it at the start of CRM core unless you say otherwise.
- After the merge (item 1), `main` needs CI to run the three suites. `integrationTest` ran 0 tests before this
  week (`D-011`); it now runs 41.

## 6. Recommended order

1. Review and merge the branch (1).
2. Back up the local database, apply the migrations and sign in (2), then create `gulam` and `ashikur` (3).
3. Claude writes and runs the browser walkthrough (4).
4. Claude enforces `TQ-8` (6).
5. `Q-073`, `Q-077`, `Q-080`, `Q-081` are answered. Decide when HR rota and holidays are built, because automatic assignment needs them.
6. CRM core starts on the unblocked parts. V23 is decided in parallel.
