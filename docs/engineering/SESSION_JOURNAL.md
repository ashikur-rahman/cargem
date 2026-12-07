# Session Journal Index

> **Owner:** Technical Lead
> **Canonical artefacts:** the ordered index of working sessions and what each changed
> **Last updated:** 2026-12-02
> **Related:** [CHANGELOG.md](../CHANGELOG.md) · [IMPLEMENTATION_ROADMAP.md](./IMPLEMENTATION_ROADMAP.md)

Each working session writes one entry under `docs/journal/` named `YYYY-MM-DD-<slug>.md`. The entry
records the goal, the decisions taken, the **files changed**, the open questions and the next step.
The chat transcript itself is not committed (it lives in the Command Code session store); the journal
entry is the durable record.

## Index

| Date | Entry | Summary | Files changed |
|---|---|---|---|
| 2026-12-02 | [rebaseline](./../journal/2026-12-02-rebaseline.md) | Re-baselined the programme from greenfield to replatform; VAT model; parity matrix; session journal; admin RBAC plan | see entry |
| 2026-12-02 | [filemaker-inspection](./../journal/2026-12-02-filemaker-inspection.md) | Opened the live FileMaker system read-only and verified/corrected the reconstruction; found stock funding, WIP costing and the real VAT arithmetic | see entry |
| 2026-12-02 | [due-in-module](./../journal/2026-12-02-due-in-module.md) | First module walkthrough: Due-In specified — field priorities, money rules, 20p lookup reuse, OCR review, atomic promotion | see entry |
| 2026-12-02 | [due-in-module-2](./../journal/2026-12-02-due-in-module-2.md) | Second Due-In capture: **corrected** the status model, reversed the colour-key judgement, added the 120-day funding rule | see entry |
| 2026-12-03 | [stock-module](./../journal/2026-12-03-stock-module.md) | Stock specified: brand navigation, tabbed record, Invoice modification log, Deal Builder, arrival metric and the 48-hour MPI rule | see entry |
| 2026-12-03 | [new-in-rename-and-inspection](./../journal/2026-12-03-new-in-rename-and-inspection.md) | **Renamed the module to New In** (Stock is later); added the full inspection taxonomy, tyre map, service history and task categories | see entry |
| 2026-12-03 | [mot-and-docs-log](./../journal/2026-12-03-mot-and-docs-log.md) | **MOT originates at Due-In** from the lookup with an append path; **Docs Log** is the purchase document pack, read-only after handover | see entry |
| 2026-12-03 | [logistics-module](./../journal/2026-12-03-logistics-module.md) | Logistics specified: four sites, separate logistics status, in-transit/stall rules, and the geo-fencing design with its mobile dependency and privacy constraints | see entry |
| 2026-12-03 | [logistics-trips](./../journal/2026-12-03-logistics-trips.md) | Confirmed **no continuous tracking** and **transporters carry several cars**: remodelled tracking around a trip with a vehicle manifest and per-stop unloading | see entry |
| 2026-12-03 | [end-to-end-flow](./../journal/2026-12-03-end-to-end-flow.md) | Created the living end-to-end flow document: whole-flow diagram, 20 stages, four sites, five status layers, maintenance rule | see entry |
| 2026-12-03 | [handoff-and-rules](./../journal/2026-12-03-handoff-and-rules.md) | **HANDOFF.md** for cold-start resumption; the flow-update rule moved into AGENTS.md; parity count corrected 79 → 88 | see entry |
| 2026-12-03 | [faults-parts-gate-dates](./../journal/2026-12-03-faults-parts-gate-dates.md) | Fault log → service-manager sign-off → parts ordering → **parts-arrival gate** before the workshop visit; the two anchor dates; flow document v1.1 | see entry |
| 2026-12-03 | [readiness-and-costs](./../journal/2026-12-03-readiness-and-costs.md) | Closed OD-NEWIN-15/17/18: readiness gate + override, either manager signs off, cancelled tasks never erase cost; **corrected** my Notes-vs-Tasks judgement; flow v1.2 | see entry |
| 2026-12-03 | [existing-logistics-app](./../journal/2026-12-03-existing-logistics-app.md) | Discovered a **working logistics app** already in use: live tracking, jobs, driver app, yard map, bodywork. Largest correction to date — the trip model is superseded by jobs | see entry |
| 2026-12-03 | [session-close-and-tomorrow](./../journal/2026-12-03-session-close-and-tomorrow.md) | **Close of day.** State recorded; tomorrow: diary and booking, marketing to other dealers (multi-tenant), and the multiple-sites question | see entry |
| 2026-12-04 | [booking-module](./../journal/2026-12-04-booking-module.md) | Booking, Diary and Part Exchange specified: £99 + 2-day hold in one transaction, diary as filters not screens, PX with provisional STC and final value | see entry |
| 2026-12-04 | [multi-tenant-alignment](./../journal/2026-12-04-multi-tenant-alignment.md) | **Multi-tenant / multi-site alignment**: audit of 9 conflicting assumptions, 7 new ADRs, 4 new architecture documents, ADR-010 superseded, OD-007 closed, site-level module config proposed and withdrawn | see entry |
| 2026-12-05 | [crm-module](./../journal/2026-12-05-crm-module.md) | **CRM and leads**: intake from every channel, round-robin weighted per source, customer profile from lead, conversation store with advisory AI, funded-stock settlement queue. Booking **corrected** into viewing vs reservation | see entry |
| 2026-12-05 | [crm-reservation-package](./../journal/2026-12-05-crm-reservation-package.md) | **Ten-document CRM/reservation package**: internal customer identity, duplicate detection, multiple reservations per vehicle (one PRIMARY + many SECONDARY — reverses the unique index), deposits as a real ledger, link vs transfer, refunds with provider confirmation. 10 `BD-*` decisions open | see entry |
| 2026-12-05 | [mobile-jobs-metrics](./../journal/2026-12-05-mobile-jobs-metrics.md) | **Mobile apps, automatic jobs, admin metrics** — and a **sequencing change**: build starts with inventory and CRM. Two apps (driver, workshop); a deadline creates a job with a reason and a due time; metrics defined once server-side, drillable | see entry |
| 2026-12-05 | [settlement-and-invoice-gate](./../journal/2026-12-05-settlement-and-invoice-gate.md) | **Invoice only at zero balance** (`ADR-060`): PX, discount and the £99 deducted as lines, cash and bank transfer. Also closed the viewing-trigger rule, parts initiated by a supervisor, company phones, and the £99 as a deductible deposit | see entry |
| 2026-12-05 | [session-close](./../journal/2026-12-05-session-close.md) | **Close of day.** Everything pushed. Added `scripts/session-start.mjs` (measured resume briefing) and rewrote `HANDOFF.md` so this work continues on another machine — chat history does not travel, the repository does | see entry |
| 2026-12-06 | [skills-installed](./../journal/2026-12-06-skills-installed.md) | **Skills installed** — 27 pinned from `skills-lock.json`, validated, and made to travel with the repo (`.commandcode/*` narrowed so taste stays local). Records the `computedHash` limitation honestly, and the `ADR-061` sequencing correction that arrived from the remote | see entry |
| 2026-12-06 | [booking-diary-extension](./../journal/2026-12-06-booking-diary-extension.md) | **Booking and diary extended** from five captures: the real five category groups (three of mine were invented), two-level preset-plus-category grouping, arrival as a location not a flag, car-side entries, the per-user filter, and the **PX Query List** — a PX outlives its booking | see entry |
| 2026-12-06 | [px-and-reservation-queue](./../journal/2026-12-06-px-and-reservation-queue.md) | **The reservation queue replaces my PRIMARY/SECONDARY rank** (`ADR-062`): position 1 holds the car, release promotes the next, £99 refunded via Stripe, remaining customers notified. Dates may move but queue order may not. PX evaluation screen, Modification Log, and lead temperature too | see entry |
| 2026-12-06 | [queue-decisions](./../journal/2026-12-06-queue-decisions.md) | **Ten queue decisions recorded** (`ADR-064`) — the business overruled my "order is never editable" rule, correctly: a manager may reorder, with history. Fresh 2-day window on promotion, full idempotent Stripe refund, rejoin at the back. Also **fixed 17 duplicated rule ids** in `M-CRM`, a defect I introduced, verified by script | see entry |
| 2026-12-07 | [four-decisions](./../journal/2026-12-07-four-decisions.md) | **Provider access and accounting stay open, by decision.** The generic connector framework proceeds with mock adapters and per-provider readiness checklists; `ADR-071` demoted to **provisional** until the accountant answers four invoicing and VAT questions. Stage scope becomes one column: personal, team, company | see entry |
| 2026-12-07 | [lead-acquisition](./../journal/2026-12-07-lead-acquisition.md) | **Automated lead acquisition**: connectors for four marketplaces, the website and the sales mailbox; one ingestion service; **multi-vehicle leads and multi-vehicle deals** - two real schema conflicts, including a sales guard that must move with its data. Stage deletion permitted after migration, with the stage retired rather than erased (`ADR-070`) | see entry |
| 2026-12-06 | [crm-configuration](./../journal/2026-12-06-crm-configuration.md) | **CRM configuration from reference screens** (`ADR-068`): pre-set stages, fields, lost reasons, activity types and labels are **deactivated, never deleted**, because deleting a stage silently rewrites last quarter's funnel. Plus saved filters, a unified history, and an explicit list of what not to copy from the reference product | see entry |
| 2026-12-06 | [client-decisions-integration](./../journal/2026-12-06-client-decisions-integration.md) | **Six client decisions integrated.** Discovery found VAT was already configurable and the margin formula is genuinely undefined — so the rate is stored but inert (`BD-012`). Added the missing **`DEPOSIT` status**, three document/settings/activity/pipeline modules, 8 capabilities, 24 endpoints. Linter caught four real defects | see entry |
| 2026-12-05 | [sequencing-correction](./../journal/2026-12-05-sequencing-correction.md) | **Corrected a half-applied sequencing change.** Milestone ids are permanent (`ADR-061`); priority is a build order (`MS-R2` → `MS-R4` CRM → `MS-R3` deal), not a relabel. Restored the roadmap's internal consistency and fixed a reused `OD-PAY-1` (payroll → `OD-HR-1`) | see entry |

## Conventions

1. One file per working day (or per session if two sessions on one day need separate records).
2. Every entry ends with a commit; the commit message names the session.
3. Never edit a past entry to disagree with it — supersede it from a new entry.
4. The "Files changed" list is authoritative: it names every document, script and source file touched.
