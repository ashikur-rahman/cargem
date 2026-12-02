# Session 2026-12-02 — Due-In module, second capture (corrections)

> **Goal:** fold the annotated Due-In capture, the status picker, the funder list, the finance-company
> list and the Veh Data / Notes tabs into the module specification.
> **Status:** complete; documentation only.
> **Important:** this session **corrects** the first Due-In pass in three places.

## 1. Corrections to what I wrote earlier

### 1.1 The status model was wrong

I had modelled `DUE_IN → PAID → IN_STOCK`. The status picker shows the real enum:

**`DUE_IN` · `BOOKED` · `DELAYED` · `COMPLETED` · `CANCELLED`**

`PAID` is **not** a status and neither is "in stock". Payment is an **orthogonal flag** with actor and
timestamp; promotion to stock is an action, not a status. The earlier state machine is retained only as
a superseded section so the correction is auditable.

### 1.2 The colour key is business data, not decoration

I recommended dropping the 1–9 colour key as a layout artefact. The capture shows it is a **nine-colour
tagging system** staff use to mark cars. Reversed: it becomes one configurable label per due-in. The
traffic-light dot remains decorative and stays dropped.

### 1.3 Performance and dimensions are P3 at due-in

The `Veh Data` tab carries the full specification (VED band, tax, CO₂/NOx, performance, dimensions,
MOT history). It is real data, but at due-in it is **lookup output used for listing later** — stored and
displayed, never required, never blocking a purchase.

## 2. New material captured

- **120-day funding rule** (client-stated): a funding authority can hold the vehicle for 120 days; after
  that Cargem must pay them. Modelled as a computed deadline, warnings, and a funding-ageing report.
  Own-cash funders (`Cargem`, `Wallet`) carry no deadline.
- **Funder list**: Awaiting, BCA PF, Infinit, LE Capital, Lombard, Motonovo, Nextgear, Cargem, Wallet.
  This largely answers `OD-DUE-4`: `Wallet` is Cargem's own money.
- **Finance-company list**: 13 named lenders (Carfinance 247, Close Brothers, Evolution, Mann Island,
  MotoNovo, Octane, Oodle, Tandem, Zopa, Admiral, Advance Car Specialist, Advance Finance, ALD). When
  `On Finance` is Yes, the settlement amount and the company are required.
- **Mandatory-field set**: the client marked every field in the yellow panels as required.
- **Cancel requires a reason** — confirmed, now a hard guard.
- **Pay unlocks Add to Stock** — confirmed, now a UI contract with an explanation for the disabled state.
- **Notes** are attributed, timestamped, deletable entries.

## 3. Judgement recorded

The client marked *everything* mandatory. I recorded that as the save gate but flagged that some of it
cannot sensibly block a save — a private seller may have no email, and a funded purchase may have no
sort code on the seller. Proposed: hard-gate the money, buyer, seller identity and tri-states; soft-gate
negotiator, driver and bank details. Raised as `OD-DUE-11` for confirmation rather than silently
softening what the client asked for.

## 4. Files changed

Modified:
- `docs/product/modules/M-DUE_IN.md` — new §5 (status model, 120-day rule, funders, finance companies),
  §11–16 (save gate, cancel, pay/promotion, colour key, Veh Data, notes), `DUE-R-24…39`; sections
  renumbered; superseded state machine retained and marked.
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-DUE-015…020`.
- `docs/product/USER_STORIES.md` — `AC-US-DUE-006-05…07`; story index updated.
- `docs/TRACEABILITY_MATRIX.md` — rows for the new FRs.
- `docs/engineering/TESTING_STRATEGY.md` — `TST-DUE-009`, `TST-DUE-010`.
- `docs/engineering/DECISIONS.md` — `OD-DUE-11…14`.
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`.
- `docs/journal/2026-12-02-due-in-module-2.md` (this file).

## 5. Open questions raised

- **OD-DUE-11** — which mandatory fields genuinely block a save versus warn?
- **OD-DUE-12** — is 120 days per funder or uniform, and does it start at drawdown or collection?
- **OD-DUE-13** — does `COMPLETED` mean collected, or collected *and* paid?
- **OD-DUE-14** — can a `COMPLETED` due-in still be cancelled?

## 6. Next step

Due-In is now specified against two independent captures and is internally consistent. Waiting on the
next module.
