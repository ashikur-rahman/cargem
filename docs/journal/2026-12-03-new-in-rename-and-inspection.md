# Session 2026-12-03 — Module renamed to New In; inspection detail captured

> **Goal:** correct the module name and fold in the six inspection/task captures.
> **Status:** complete; documentation only.

## 1. The rename the client asked for

> *"this module will be named as New In as vehicle is not prepared for the show in stock or to customer,
> Stock module we will discuss later"*

So **New In** is the module; **Stock is a separate, later module**. That is not just a label change — it
confirms the status semantics I had flagged as `OD-NEWIN-1`: `New In` and "in stock / showroom-ready"
are **different states**, not synonyms.

**Identifier handling.** I renamed the families `FR-STK-* → FR-NEWIN-*`, `US-STK-* → US-NEWIN-*`,
`TST-STK-* → TST-NEWIN-*`, `STK-R-* → NEWIN-R-*`, `OD-STK-* → OD-NEWIN-*`, and the file
`M-STOCK.md → M-NEW_IN.md`. This is a deliberate **one-time exception** to the "IDs are permanent" rule,
recorded in the module doc and the traceability matrix. The reason is concrete: a `STK-` prefix would
collide with the future Stock module and silently mean two different things, which is worse than a
rename done today while nothing is built and nothing external references the IDs.

## 2. What the six captures added

### The checklist taxonomy — now complete

Every line item is a **three-state** control (Ok / Attention Required / Not OK or NA), but the item
**types vary** and that matters:

| Section | Items |
|---|---|
| Interior | Radio/USB/AUX, Nav/SD, Bluetooth, Electric Windows, Electric Mirrors, Electric Sunroof, Interior Lights, Electric Seats, Seat Belts, Seat Recline, Heated Seats, Smartphone |
| Interior (2) | Air Con, Heater, Horn, Convertible Roof, Receipts/Invoices, Glove Box, Central Locking, Spare Key/Blade, Floor Mats, 12v Socket |
| Exterior/Boot | Head Light, Fog Light, Indicators, Tail Light, Brake Lights, Reverse Light, No. Plate Light, Parcel Shelf, Locking Nut |
| Exterior/Boot (2) | Wiper Front, Wiper Rear, Windscreen, Parking Sensor, Number Plate, Fuel Cap/Flap |
| Exterior actions | Alloys Refurb Yes/No, Bodywork Yes/No, each with an attachment icon |
| Inspection | Engine Oil, Coolant, Brake Fluid, Washer Fluid, PAS Fluid, Engine Bay, Start/Stop Sys, Diagnostic Scan, Battery Life |
| Inspection (mechanical) | Front Pads (mm), Front Discs, Rear Pads (mm), Rear Discs, Steering, Exhaust, Suspension, Pressure Test, Spare Tyre, Repair Kit, Toolkit, Test Drive |

**Not every item is a colour.** `Front Pads` / `Rear Pads` store **millimetres**; `Battery Life`,
`Smartphone` and `Spare Key/Blade` are **free text**. A model that makes everything a boolean would not
fit, so `NEWIN-R-40` requires each item to declare its type.

### The tyre map

A spatial car diagram: four corners, each with **Outer / Centre / Inner** tread in millimetres to one
decimal, plus an independent **RFT** flag per corner. Front and rear tyre sizes recorded separately,
with spare tyre, repair kit and wheel-bolt check.

**Judgement:** this is genuinely good design and should be reproduced, not flattened. It mirrors how a
technician walks the car — a missed corner is visually obvious. And it is the only section producing a
legal-grade measurement, so it stores numbers, not colours (`NEWIN-R-43…46`).

### Service history

Twelve chronological rows of **Mileage / Date / Carried out by** (`Dealer`, `Independent`, `Cargem`),
10,054 miles in 2011 through 104,507 in 2023. Added a monotonic-mileage rule (`NEWIN-R-48`) because an
out-of-order entry is either a typo or clocking, and both matter.

### Tasks

Two surfaces — a task list per vehicle and a creation sheet with **four image slots**. The category
vocabulary is confirmed and broad (Service, Repairs, Tyres, Parts, Battery, Bodywork, Upholstery,
Alloys, Windscreen, Dents Major, Polish, Wash, Valet, Warranty, Recall, Parcel Shelf, Floormats,
Owners Manual, Wipers, Air Con, Checklist Jobs, Other), with **department** values (Workshop, Valet Bay,
Bodyshop) and status filters (All Pending, Completed).

**Judgement:** the capture mixes three different concepts in one dropdown — the work type, the
department and the status. I modelled them separately (`NEWIN-R-50`) so tasks route to the right team
and can be filtered independently. Raised `OD-NEWIN-13` on whether an amber item should auto-create a
task, because the screens show both separately.

## 3. New open questions raised

- **OD-NEWIN-11** — offline tablet support. Workshop dead spots and auction sites make this a real
  question; if yes, sync and conflict handling become a build item, not a detail.
- **OD-NEWIN-12** — are tyre-tread and brake-pad thresholds fixed or workshop-set?
- **OD-NEWIN-13** — does an amber inspection item auto-create a task?
- **OD-NEWIN-14** — are the mm readings mandatory, or can a technician mark only the colour?

## 4. Files changed

Renamed:
- `docs/product/modules/M-STOCK.md` → `docs/product/modules/M-NEW_IN.md`

Modified:
- `docs/product/modules/M-NEW_IN.md` — retitled to New In, naming note, §10 rewritten with the full
  checklist taxonomy, tyre map, service history and tasks; `NEWIN-R-34…53`; `OD-NEWIN-11…14`;
  `newin.*` capabilities.
- `docs/product/PRODUCT_REQUIREMENTS.md` — §6.15 retitled; `FR-NEWIN-001…020`.
- `docs/product/USER_STORIES.md` — `EP-NEWIN`, `US-NEWIN-001…007`, acceptance criteria.
- `docs/TRACEABILITY_MATRIX.md` — §13c retitled with the rename record.
- `docs/engineering/TESTING_STRATEGY.md` — `TST-NEWIN-011…013`.
- `docs/engineering/PARITY_MATRIX.md` — module table and §8a retitled.
- `docs/engineering/DECISIONS.md` — `OD-NEWIN-1…10` (renamed).
- `docs/legacy/LEGACY_TO_NEW_MAPPING.md` — §3b retitled.
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`.

## 5. Next step

Awaiting the next batch of New In screens. Still unspecified: the MOT tab of the tablet layout, the
`Docs Log` tab, and the Marketing/Admin metric sets.
