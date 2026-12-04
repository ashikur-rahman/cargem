# Sites and Operations

> **Owner:** Product & Technical Architecture
> **Canonical artefacts:** site model, site lifecycle, user–site access, vehicle transfers, site reporting
> **Status:** Proposed — awaiting client approval
> **Related:** [ADR-046/050](../engineering/DECISIONS.md) · [MULTI_TENANCY](./MULTI_TENANCY.md) · [MODULE_CONFIGURATION](./MODULE_CONFIGURATION.md) · [M-LOGISTICS](../product/modules/M-LOGISTICS.md) · [ARCHITECTURE_ALIGNMENT](../engineering/ARCHITECTURE_ALIGNMENT.md)

---

## 1. A site is organisational, not just a place

The existing model treated locations as `stock_locations` — yard areas. That is one level too low.

```
Tenant (dealership)
   └── Site            Rainham, Beckton, Canning Town, Thames
          └── Location area   Forecourt A, Workshop bay, Overflow compound
```

| Concept | Purpose | Example |
|---|---|---|
| **Site** | An organisational unit: a manager, staff, reporting, a transfer endpoint | Rainham |
| **Location area** | A physical spot within a site, used for yard position and stock grouping | Forecourt A, row 6, bay 22 |

**Both are needed.** The logistics module already tracks row/section and the yard map needs areas; the
brief needs sites as managed entities with configuration. Conflating them either loses yard precision or
makes sites unconfigurable.

## 2. Sites are data, not code (ADR-046)

| ID | Rule |
|---|---|
| SITE-R-1 | A dealership can create, edit, deactivate and reactivate sites without code or schema change. |
| SITE-R-2 | Cargem's four sites — **Rainham, Beckton, Canning Town, Thames** — are **seed records**, not hard-coded values. |
| SITE-R-3 | A site carries a `site_type` (`SALES`, `INTAKE`, `WORKSHOP`, `STORAGE`, `MIXED`) used for defaults, never for hard-coded behaviour branches. |
| SITE-R-4 | A deactivated site retains its history; vehicles and movements referencing it remain readable. |
| SITE-R-5 | A site cannot be deleted while it holds vehicles, open jobs or movements — it is deactivated instead. |
| SITE-R-6 | Each site has an optional address, geo centre and radius (the existing logistics app uses 150 m / 250 m circles). |

**Note on the seeded rows:** `V12` seeded `FORECOURT-A`, `FORECOURT-B`, `WORKSHOP`, `OFFSITE` as
`stock_locations`. Those remain and become **areas within a site**; they are not wrong, they are one level
low. Nothing is deleted.

## 3. Users and site access

| ID | Rule |
|---|---|
| SITE-R-7 | A user belongs to one dealership (confirmed). Within it, they may be assigned to **one or several sites**. |
| SITE-R-8 | Site membership is explicit (`user_sites`), not inferred from role. |
| SITE-R-9 | A user may hold a **different role per site** — for example manager at Rainham, read-only at Beckton. |
| SITE-R-10 | A user with no site assignment sees only what their role permits dealership-wide; the reason must be explicit rather than accidental. |
| SITE-R-11 | The dealership administrator manages site membership centrally. A site manager may manage membership **within their own site** if granted. |
| SITE-R-12 | A user's effective access to a site is the intersection of their dealership grants and their site assignment. |

**Judgement on `SITE-R-9`:** the alternative — one role per user, dealership-wide — is simpler but wrong
for this business. A workshop manager at Canning Town should not carry workshop permissions at Rainham,
where there is no workshop. Per-site roles are the honest model, and they cost one column on the membership
row.

## 4. Vehicle transfers (ADR-050)

> *"A vehicle must retain its identity and stock history when transferred between sites. A transfer must not
> create a duplicate vehicle or purchase record."*

The existing logistics module already moves vehicles between sites as **jobs**. A transfer is the
**decision** that creates one or more jobs.

```
Request → Approve → Collect → Deliver → Location updated
```

| ID | Rule |
|---|---|
| SITE-R-13 | A transfer records from-site, to-site, requested-by, approved-by, reason and status. |
| SITE-R-14 | A transfer **never** creates a vehicle, a purchase or a sale. It changes `current_site_id` and appends movement history. |
| SITE-R-15 | The vehicle keeps one `vehicles` row, one purchase and its whole cost and status history across every site. |
| SITE-R-16 | A transfer requires approval above a configured route or value threshold (`OD-SITE-5`). |
| SITE-R-17 | Transfer states: `REQUESTED`, `APPROVED`, `REJECTED`, `IN_TRANSIT`, `RECEIVED`, `CANCELLED`. |
| SITE-R-18 | Receipt at the destination updates the site and the yard area, and stamps the receiving actor. |
| SITE-R-19 | A transfer in flight cannot be re-requested for the same vehicle; a second attempt is a conflict. |
| SITE-R-20 | Financial ownership (`owning_legal_entity_id`) is **unaffected** by a transfer — the car moves, the ownership does not. |

**The worked scenario, verified against the rules:** purchased under legal entity A at Beckton → prepared at
Beckton → transferred to Canning Town for repair → transferred to Rainham for sale. One vehicle row, one
purchase, four movement records, `current_site_id` changing, `owning_legal_entity_id` static.

**Why `SITE-R-20` matters:** if a transfer changed financial ownership, every inter-site move would create a
taxable event between entities. Keeping ownership and location separate is what lets a car move four times
without an accounting consequence until it is sold.

## 5. Stock visibility

| ID | Rule |
|---|---|
| SITE-R-21 | Inventory is **one pool per dealership**, shared across its sites, subject to permissions. |
| SITE-R-22 | Site-level allocation shows which site holds what, and cross-site search is available dealership-wide. |
| SITE-R-23 | A user limited to one site sees that site's stock by default, with dealership-wide totals only if granted. |
| SITE-R-24 | Cross-**tenant** inventory visibility is never available, at any permission level. |

`SITE-R-21` preserves existing behaviour: the brief is explicit that Cargem's inventory is shared across its
four sites. `SITE-R-24` is the new invariant.

## 6. Site-level reporting

| Report | Scope |
|---|---|
| Stock on site | Per site, with a dealership total |
| Movements in and out | Per site and per route |
| Ageing by site | Highlights cars parked at `STORAGE` sites doing nothing |
| Workshop throughput | Only where technicians hold workshop capabilities |
| Sales by site | Per site, consolidated dealership-wide |
| Transfer volume and duration | Per route, to expose where cars queue |

**Judgement — the storage-site metric matters most.** A car at Thames is ageing and costing money while
producing nothing. Reporting it identically to a car under preparation hides the cost of overflow.

## 7. What this preserves

Every existing stage of the vehicle lifecycle is unchanged: Due-In at the intake site, promotion to New In,
MPI and health check, workshop, valeting, pricing, readiness, movement to the sales site, booking, PX, sale
and handover. Sites give those stages a **context**, not a new sequence.

`END_TO_END_FLOW` v1.5 gains a transfer stage and a site context, and keeps all 25 existing stages.

## 8. Open questions

| ID | Question |
|---|---|
| `OD-SITE-1` | Do the four sites map to distinct **cost centres**, or only to locations? |
| `OD-SITE-2` | Can a vehicle be **owned** by one site and sold by another, or is ownership dealership-level? |
| `OD-SITE-3` | Which sites will have staff holding workshop capabilities at launch? |
| `OD-SITE-5` | Above what value or for which routes does a transfer need approval? |
