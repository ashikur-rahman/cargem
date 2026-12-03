# Session 2026-12-03 — Close of day and tomorrow's agenda

> **Goal:** record the state at the end of the session and set up the next one.
> **Status:** closed clean. Working tree clean, `docs/rebaseline` in sync at `0824aa5`.

---

## 1. What was done today

Six commits, each a discrete piece of work. Read in this order for the day's story:

| Commit | What it did |
|---|---|
| `2bc7f0b` | HANDOFF created; the flow-update rule moved into `AGENTS.md`; a drifted count corrected |
| `d04ceb1` | Logistics remodelled from trips to **jobs** after the transporter confirmation |
| `3d40d1d` | Fault log → sign-off → **parts-arrival gate**; the two anchor dates |
| `4ff9f4a` | Module renamed **Stock → New In**; full inspection taxonomy, tyre map, tasks |
| `3cd66ca` | **MOT belongs to Due-In**; **Docs Log** is the purchase document pack |
| `6c8558d` | Readiness gate + override, dual sign-off, parts cost policy |
| `0824aa5` | **A working logistics application already exists** — largest correction of the day |

(The list above is seven; the first is a handoff, the last a discovery. All are on `docs/rebaseline`.)

## 2. What is now specified

| Module | State |
|---|---|
| **Due-In** | Complete — two captures, money rules verified against a real record, 49 rules |
| **New In** | Substantially complete — 88 rules, inspection taxonomy, parts gate, readiness, anchor dates |
| **Logistics** | Corrected to the job model after discovering the existing app; open pending `OD-LOGAPP-3` |
| Stock / sales | Not started |
| Workshop, CRM, finance, documents/AI, HR | Not started |

`docs/product/END_TO_END_FLOW.md` is at **v1.3** with 23 stages, the four sites and five status layers.

## 3. The corrections made today

Worth a glance before tomorrow, because three of them overturned earlier work:

1. **Notes and Tasks are not duplication** — they are separation of duties (service man observes,
   workshop manager decides). I had called this a defect.
2. **Logistics is a job per vehicle, not a trip with a manifest** — the existing app already solves the
   transporter case more simply.
3. **Geo-fencing already works** — it is not a future capability awaiting a mobile app.

Each is recorded rather than silently overwritten, so the client can see what changed and why.

---

## 4. Tomorrow's agenda

### 4.1 Diary and booking

Two related but distinct things, and I should ask which is meant before writing anything:

| Term | Likely meaning | Existing material |
|---|---|---|
| **Diary** | The 15-tab diary seen on the vehicle record: Today's / Tomorrow's Summary, Leads, Follow Up, Viewing, Delivery/Handover, Recalls, Williams/GardX, ±14 Days, Workshop, Interviews, Wanted, All Future, All Past | Captured in `LEGACY_SYSTEM_ANALYSIS` §9.7 |
| **Booking** | The `Booking` button on the vehicle record, and possibly customer test-drive / viewing bookings | Not yet specified |

**Questions to ask:**
- Is "diary" the staff-facing day view (appointments per person), the vehicle-facing view (viewings and
  deliveries for that car), or both?
- Does a booking mean a **customer appointment** (test drive, viewing, handover), a **resource booking**
  (ramp, bay, valet slot), or a **vehicle hold**?
- Who owns a booking — a person, a site, or the vehicle?
- What happens to bookings when a car is reserved or sold underneath them?

### 4.2 Marketing to other dealers — the big one

The client wants to **sell this platform to other dealerships**. That changes the product from
"an internal system for Cargem" into a **multi-tenant commercial product**, and it touches almost every
architectural decision:

| Area | What changes |
|---|---|
| Tenancy | Separate database per dealer, shared schema with a tenant column, or separate deployment? |
| Identity | Users belong to a dealership; can one person work at two? |
| Roll-up reporting | Does a group owner see across dealerships? |
| Data isolation | A dealer must never see another dealer's stock — this is a hard commercial requirement |
| Branding | Per-dealer logo, colours, domain? |
| Billing | Subscriptions, seats, per-vehicle? |
| Onboarding | How does a new dealer get their reference data, VAT settings, privilege sets? |
| Support | Can the platform operator see into a dealer's data for support, and under what control? |

**This is not a small feature.** It is the difference between building one system and building a SaaS
product. It deserves its own ADR and probably its own phase, and it should be discussed before more
module work is specified — because a multi-tenant decision can change the data model everywhere.

### 4.3 Multiple sites — already assumed wrongly

The docs currently assume **single site** in four places, and that assumption is now wrong:

| Where | Current text |
|---|---|
| `OD-007` | "Single site"; due "Before MS-2" — **already past due** |
| `ADR-010` | No row-level scoping, justified by "a single-site dealership" |
| `ASM-001` | "Cargem trades in the UK, GBP only, single site" |
| `AGENTS.md` §1 | "single site, GBP only" |

Note the distinction that matters: Cargem already has **four physical sites** (Beckton, Canning Town,
Rainham, Thames) — those are *locations*, and the docs handle them. The new question is whether there are
multiple **operating entities or dealership groups**, which is a different thing: separate stock, separate
users, separate reporting, possibly separate VAT registration.

That distinction should be made explicit tomorrow, because "multi-site" could mean either, and the two
have very different consequences.

## 5. What I need from the client tomorrow

In priority order:

1. **Marketing question:** is this a single-dealer build that may later be sold, or a multi-tenant product
   from the start? Everything downstream depends on the answer.
2. **Multiple sites:** are these extra *locations* within Cargem, or separate *dealerships*?
3. **`OD-LOGAPP-3`** — still open from today: replace the existing logistics app, integrate, or leave it?
4. **`OD-NEWIN-1`** — the real vehicle status list; it is the backbone of every report.
5. Diary and booking: which meaning of each.

## 6. How to resume

Follow `docs/engineering/HANDOFF.md` §5. In short: read this entry, then the module being worked on, then
follow the walkthrough procedure — spec, `FR-`, `US-`/`AC-`, `TST-`, `PAR-`, `OD-`, flow document,
journal, commit, push.

The flow document rule in `AGENTS.md` §8.1 now applies automatically to every new module.
