# 2026-12-28 — Stage targets in clock hours, stage titles open the list, History timeline

**Goal.** The user (12:36) asked for: shorter stage titles; stage titles that open the list view for that stage;
targets per stage set in the backend in clock hours (New Lead 48, Commu. Started 48, Reserved / Deposit 24,
Booking / Viewing 48, Handover 24); a nicer History timeline.

**Inspected.** `pipeline_stages` (`max_days`, `warning_days`, `ADR-084`), `StageAgeing`, `LeadService` board/card, the
board column header and card, `LeadsPage` stage filter (only for `crm.assign_lead`), the lead page History dialog.
Classification: day targets existed (fixed by migration, no screen); stage filter on the list existed; no hour targets,
no settings screen, no title link.

**Decisions.** `ADR-143`: `target_hours`/`warning_hours`/`version` on `pipeline_stages` (`V22_42`, additive);
`EP-LBC-031/032` under the existing `crm.configure` (System Admin, Sales Manager); the stage filter on the list is shown
to everyone; "Qualified — Communication Started" retitled "Commu. Started"; warning default 12 hours (assumption).

**Changed.** Commits `4e6075a`, `b9acbf0` on branch `board-stages-28dec` (from `3f3ea40`). Backend: migration, entity,
`StageAgeing` hours, `StageSettingsService`/`Controller`, DTOs; tests `StageSettingsTest` (incl. tenant isolation and
403s), `StageAgeingTest.hoursTarget`. Frontend: `StageTargetsDialog`, `HistoryTimeline`, board title link, target and
hours, Leads stage filter for everyone, styles, regenerated client; `e2e/crm.spec.ts` title.

**Tested.** Backend `spotlessCheck test integrationTest securityTest`: 153 / 222 / 117, 0 failures. Frontend `tsc -b`,
`eslint`, vitest 58/58; doc-lint clean. Manual browser check on 8089 (read only): targets shown 48/48/48/24/24; the
Handover title opens `/crm/leads?stage=HANDOVER` with 14 rows; the timeline renders. The Stage targets dialog was opened
and cancelled, not saved.

**Later the same day.** The user answered the order (13:04): Reserved / Deposit before Booking / Viewing (`ADR-144`, `V22_43`,
`74e19f5`), and asked for the order to be a setting (13:13): up and down buttons on the Stage targets screen (`583ec18`,
`41b685a`). The Review emails tab was merged in (`89f8e45`). Backend 153 / 223 / 118, 0 failures; vitest 58/58. On the PC the
stage was retitled "Viewing" on that screen; the shipped title stays "Booking / Viewing". The board card and the stage
pop-ups followed: [stage-details](./2026-12-28-stage-details.md).

**Open.** The 48-hour review in business hours is separate and not built. Many leads now show
"Stage overdue" because the targets are shorter than the old day limits.

**Deployed.** PC 8089 only (DB `V22.43` after the order change; backups `cargem-before-v22-42-20261228.dump` and
`cargem-before-v22-43-20261228.dump`). Not pushed.

## Next step

See [stage-details](./2026-12-28-stage-details.md).
