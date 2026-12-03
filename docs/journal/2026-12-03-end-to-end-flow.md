# Session 2026-12-03 — End-to-end operational flow (living document)

> **Goal:** create a single client-facing picture of how a vehicle moves through the business and the
> system, which will be updated as each module is walked through.
> **Status:** complete. **No existing document was modified** beyond the session record.

## 1. What was created

`docs/product/END_TO_END_FLOW.md` — version 1.0. It contains:

1. **One whole-flow diagram** — Mermaid flowchart with three stages (Due-In, New In, Stock) plus a
   dotted logistics overlay.
2. **A 20-row stage reference** — module, entry condition, exit condition, records created, status after.
3. **A four-sites diagram and table** — Beckton, Canning Town / Prep Centre, Rainham, Thames.
4. **Five status layers** — due-in status, paid flag, logistics status, vehicle lifecycle, inspection.
5. **A coverage table** — what is specified vs not yet walked through.
6. **An uncertainty table** — the open decisions that could change the diagram's shape.
7. **A maintenance rule** — how the document is updated at the end of every walkthrough.
8. **A change log** and notes on the earlier hand-drawn flow.

## 2. Three deliberate differences from the client's example

| Their example | This document | Reason |
|---|---|---|
| One box `STOCK – NEW IN` | Split into **New In** and **Stock** | The client confirmed they are different: New In means "we own it", Stock means "ready to sell". One box hides the most important distinction in the process. |
| No movement between sites | A dedicated sites diagram | A car can pass through Beckton, Thames, Prep Centre and Rainham, and can go out for MOT |
| A single linear chain | Chain plus dotted logistics links | The physical journey and the system stages are two different lines that interleave |

## 3. Judgements made

- **Stage numbers are stable and additive.** Appending is safe; renumbering would break references the
  client has already seen.
- **Supersede, never delete.** A removed box is marked superseded with a date so the client can see what
  changed and when. A flow that silently loses a step is worse than one that shows a correction.
- **The module docs remain the source of truth.** This document is explicitly a *view*; where it
  disagrees, the module doc wins and this is corrected.
- **The four status layers are called out separately**, because "why is this car Reserved and Viewing?"
  is the question most likely to be asked in a client review.

## 4. Questions raised for version 1.1

Recorded in the document's §6 as flow-shaping uncertainties:

- `OD-NEWIN-1` — does `In Stock` mean available or prepared? Could collapse stages 14–16.
- `OD-NEWIN-10` — MPI and health check in sequence or parallel? Could fork stage 10→11.
- `OD-LOG-5` — is Thames ever worked on? If so it stops being storage.
- `OD-LOG-7` — may a car with open repairs move to rainham?
- `OD-LOG-1` — is geo-fencing in this phase? Decides whether stages 6 and 15 self-update.
- `OD-DUE-5` — may a purchase proceed with outstanding finance?

Also raised in chat but not yet in the doc: whether every car passes the Prep Centre or only those
needing work; whether pricing happens before or after the move to Rainham; whether a part-exchange car
enters as a purchase or a separate intake.

## 5. Files changed

Added:
- `docs/product/END_TO_END_FLOW.md`
- `docs/journal/2026-12-03-end-to-end-flow.md` (this file)

Modified:
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md` (session record only)

**Not modified:** `docs/README.md` and every module, requirement, story, decision and architecture
document — per the client's instruction. The flow document is therefore not yet in the documentation
index; that is a one-line addition whenever it is wanted.

## 6. Next step

Update §1, §2, §3, §5 and §8 at the end of the next module walkthrough.
