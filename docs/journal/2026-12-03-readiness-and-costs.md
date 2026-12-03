# Session 2026-12-03 — Answers to OD-NEWIN-15/17/18, and Notes vs Tasks

> **Goal:** apply the client's answers to three open decisions and correct one of my own judgements.
> **Status:** complete. Flow document at v1.2.

## 1. I was wrong about Notes and Tasks

I had flagged the captured screen as showing **duplication** — the same fault typed in the notes area and
again as a task description — and recommended recording it once with the task derived from it.

The client corrected me: *"Notes will be written by service man who checked the car and found serious
faults to be resolved, and Task will be created by the workshop manager who will decided what need to be
done as tasks."*

That is not duplication; it is **separation of duties**. The person who finds the fault is not the person
who commits the company to paying for it. Corrected in `NEWIN-R-62…64` and `FR-NEWIN-024`.

What still needs to hold, and is now specified: the task should **reference** the note rather than restate
it. Otherwise the two records drift and nobody can tell whether the workshop did what the inspection found.

| Record | Author | Nature |
|---|---|---|
| **Note** | Service man who inspected | Observation — free text, attributed |
| **Task** | Workshop manager | Decision to act — categorised, costed, assigned |

## 2. OD-NEWIN-15 — readiness is a hard gate with an authorised override

The client's answer, verbatim in substance: readiness is a **hard gate** before a vehicle enters In Stock,
**with an authorised override** for exceptional circumstances — their example being *making a vehicle live
on AutoTrader before all preparation is complete*.

Specified as `NEWIN-R-81…81d` and `FR-NEWIN-030a/030b`:

- Entering In Stock is refused unless readiness is true.
- An override requires an approving manager and a written reason.
- The overridden vehicle is **visibly marked** as live-before-ready in the worklist and reports.
- Overrides are reported with who granted them and why; a reasonless override is refused.

**The principle I recorded:** *the pipeline can be bypassed, the record cannot be disguised.* An override
that looks identical to normal readiness destroys the meaning of the gate. If override counts climb, the
gate is wrong and should be fixed — not quietly tolerated.

## 3. OD-NEWIN-17 — either manager may sign off

Both the **Service Manager** and the **Workshop Manager** may approve, subject to their permissions, and
the **individual** is recorded — so the audit trail names a person, not a role (`NEWIN-R-66a`).

I added one refinement (`NEWIN-R-68a`): a manager may sign off a car they themselves inspected, but the
record shows both inspector and signer, so a self-approval is visible rather than impossible. That is
usually the right trade in a small workshop — blocking it outright would create a queue behind one person.

## 4. OD-NEWIN-18 — cancelled tasks never erase cost

The client's answer is a proper costing policy, recorded as `NEWIN-R-71a…71f`:

| Situation | Treatment |
|---|---|
| Parts ordered | Tracked against vehicle **and** task |
| Parts returnable | Return and supplier credit recorded on the same line; credit reduces cost, does not delete the line |
| Non-returnable, or restocking charge | **Unrecovered cost stays against the vehicle** |
| Task cancelled | **Cost is never deleted, zeroed or written off** |
| Reporting | `ORDERED`, `RECEIVED`, `RETURNED`, `CONSUMED` reported separately; unrecovered cost appears in a wasted-spend report |

**Worked example pinned for the test suite:** order £120 → receive → cancel with return and credit = £0 net;
cancel non-returnable = £120 unrecovered; cancel with 20% restocking = £24 unrecovered, £96 credited.

**Why this matters:** if cancelling a task made its parts cost vanish, every abandoned repair would look
free and the workshop could burn money by ordering optimistically. Keeping the cost turns a hidden loss
into a measured one.

## 5. The dates, re-confirmed

The client restated both definitions, which match what is already specified:

- `arrived_on_forecourt` — automatic on physical arrival at Beckton; starts the MPI 48-hour deadline.
- `on_site_date` — automatic when preparation completes after MPI, health check and all tasks.

`OD-NEWIN-16` on the **label** remains open: "on site" suggests arrival but means prepared. The two fields
are correct and distinct.

## 6. Flow document at v1.2

Updated in the same session per `AGENTS.md` §8.1:

- The readiness box became a **decision** with a visible override path.
- Fault notes and task creation are now one stage with **two named authors**.
- Both managers named in the sign-off box.
- Change log records v1.2 with the reason.

## 7. Files changed

Modified:
- `docs/product/modules/M-NEW_IN.md` — §8b.2 rewritten (notes vs tasks), §8b.3 sign-off authority,
  §8b.4a parts cost policy, §8b.6 readiness gate and override; `NEWIN-R-62…64`, `66a`, `68a`,
  `71a…71f`, `81…81d`; `OD-NEWIN-15/17/18` closed, `OD-NEWIN-20/21` added
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-NEWIN-024` corrected, `FR-NEWIN-025`, `026/026a/026b`,
  `030a/030b`
- `docs/product/USER_STORIES.md` — `AC-US-NEWIN-008-01/02` corrected, `-07/-08` added,
  `AC-US-NEWIN-009-06…08` added
- `docs/TRACEABILITY_MATRIX.md`, `docs/engineering/TESTING_STRATEGY.md` — `TST-NEWIN-020/021`
- `docs/product/END_TO_END_FLOW.md` — **v1.2**
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`

## 8. Next step

Two new questions arise from the override:

- `OD-NEWIN-20` — who may grant the readiness override: director only, or any manager with the permission?
- `OD-NEWIN-21` — should an overridden vehicle be **visible to customers** while preparation is incomplete,
  and does it need a disclaimer? Publishing early is exactly the AutoTrader case, so this is a real
  customer-facing question with legal weight.
