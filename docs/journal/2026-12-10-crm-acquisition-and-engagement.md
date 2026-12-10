# Session 2026-12-10 (second) — CRM acquisition and engagement requirements

> **Goal:** understand the current project, verify the baseline, incorporate the 2026-12-10 client meeting
> into the existing CRM documentation, and update the handoff so the next agent can continue without this
> conversation.
> **Status:** complete. Documentation and requirements only — no application code was written.
> **Decisions:** `ADR-088` (provider intelligence distinct), `ADR-089` (lost leads retained and matched).

## 1. Baseline verification

Repository `https://github.com/ashikur-rahman/cargem`, branch `docs/rebaseline`, working tree clean at the
commit named in `git log -1`.

The supplied historical baseline (60 ADRs / 252 requirements / 136 stories / 221 tests / 140 parity rows)
predates nine module walkthroughs. Current, measured:

| | Historical | Measured |
|---|---:|---:|
| ADRs | 60 | **89** |
| Requirements | 252 | **427** |
| Stories | 136 | **233** |
| Acceptance criteria | — | **689** |
| Tests | 221 | **324** |
| Parity rows | 140 | **206** |
| Open decisions | 127 / 9 closed | **64** rows in §5, closures recorded elsewhere |
| Business decisions | 10 awaiting | **19** sections: 7 approved, 6 open, 4 recommended, 1 deferred, 1 partial |

No identifier, register or count was edited to make the two sets agree. The difference is recorded in
`CRM_GAP_ANALYSIS_2026-12-10` §1, because a baseline that is silently "corrected" stops being evidence.

## 2. What the client meeting actually established

Fourteen subjects. The important work was separating **what the client saw** from **what an API will give us**.

The client demonstrated Auto Trader Sales Hub screens: enquiry rows, message bodies, buying-signal badges, an
intent score of 85, advert views and search appearances. That proves the provider holds the data. It does
**not** prove any of it is exposed by an API. `ACQ-R-1` records this rule, and every provider connector stays
disabled until its capability sheet is complete (`FR-INT-022`).

The message body is the requirement most likely to disappoint: a message id is not a message, and the body may
be returned, truncated, reference-only or permissioned. `ACQ-R-4` therefore stores an availability state so a
salesperson knows whether they are reading the whole message.

## 3. Requirements added

Nine requirements, each a capability that did not previously exist even as a sentence:

| Requirement | Story | What it adds |
|---|---|---|
| `FR-CRM-052` | `US-CRM-028` | Provider lead detail incl. message body, with an availability state |
| `FR-CRM-053` | `US-CRM-029` | Provider buying signals stored as provider data, distinct from our score |
| `FR-CRM-054` | `US-CRM-030` | Automatic follow-up nudge when a lead goes quiet |
| `FR-CRM-055` | `US-CRM-031` | Lost leads retain vehicle preferences for a matching window |
| `FR-CRM-056` | `US-CRM-032` | New stock matched to retained preferences; owner notified, customer never contacted |
| `FR-CRM-057` | `US-CRM-033` | Multiple phones/emails; ambiguous matches reviewed; merge audited |
| `FR-CRM-058` | `US-CRM-034` | Caller lookup by number; unknown creates nothing |
| `FR-CRM-059` | `US-CRM-035` | Recording reference only, gated and audited |
| `FR-CRM-060` | `US-CRM-036` | Advert performance per vehicle and period |

27 acceptance criteria, 9 tests (`TST-CRM-028…036`), 9 traceability rows.

**Why new rather than extended:** every one is a capability the specification did not contain. Extending
`US-CRM-001` (provider ingestion) to cover nine unrelated behaviours would have produced one untestable story.

## 4. Documents created

- `M-LEAD-ACQUISITION.md` — provider lead fields, deal-vs-lead, message body, channels, buying signals, advert
  metrics, attribution, the per-provider capability sheet, 23 `ACQ-R` rules.
- `M-CRM-ENGAGEMENT.md` — identity and duplicate prevention, ownership, follow-up nudges, lost-lead retention
  and stock matching, caller identification and recordings, the unified timeline, 57 `ENG-R` rules.
- `CRM_GAP_ANALYSIS_2026-12-10.md` — the requirement-by-requirement matrix, API assessment, data-model impact,
  priority mapping, readiness.

Cross-references were added to `M-INTEGRATION`, `M-CRM`, `M-CRM-ACTIVITIES` and `M-LEAD-LIFECYCLE` so each fact
keeps one home: acquisition *content* lives in the acquisition module, the gateway in M-INTEGRATION, the lead
record and screens in M-CRM.

## 5. Two decisions recorded

**`ADR-088` — provider intelligence is provider data.** Auto Trader's score and CARGEM's AI score measure
different things. Blending them produces a number with no owner and no accountability, and when the provider
changes its algorithm every historical comparison shifts. Kept apart, a disagreement between them is
information.

**`ADR-089` — lost leads are retained and matched, never auto-contacted.** A lost lead is an opportunity in
hibernation. Preferences survive for a configurable window; new stock is matched; the *salesperson* is
notified. Contacting the customer automatically would be a marketing contact with its own consent basis.

## 6. Handoff

`docs/engineering/HANDOFF.md` updated in place, not appended to: §0.1 records the new CRM status, §0.2 records
the repository, the build order and the next session, §1 corrects "no code is being written", §2 lists the new
modules with measured rule counts, and §8 now carries `Q-026…043` with what each blocks.

The milestone discrepancy was resolved from `IMPLEMENTATION_ROADMAP` §1a and `ADR-061`, not guessed:
`MS-R0 → R1 → R2 → R4 → R3 → R5 → R6 → R7`, with `ADR-087` moving CRM ahead of inventory for this slice while
keeping every identifier.

## 7. Validation

```
node scripts/doc-lint.mjs         All checks passed
  427 requirements · 233 stories · 689 ACs · 324 tests
  156 endpoints · 44 permissions · 17 statuses · 38 diagrams
node scripts/verify-vat-examples.mjs   14 passed, 0 failed
git status                        documentation only
```

No backend or frontend source changed, so the application test suites were not re-run; their last recorded
result stands (`88` backend tests passing at `76e7f3c`).

## 8. What is ready to build, and what is not

**Ready now (no provider dependency):** `FR-CRM-057` multi-contact identity, `FR-CRM-054` nudges,
`FR-CRM-055` lost retention, `FR-CRM-056` stock matching behind configuration, `FR-CRM-058` caller-lookup
surface.

**Blocked:** message body (`Q-028`), provider field set (`Q-027`), history window (`Q-032`), buying signals
(`Q-030`), advert metrics (`Q-031`), telephony (`Q-035`), recordings (`Q-036`/`Q-037`).

**Next action:** build the CRM UI against the API that already exists (`/crm/pipeline`, `/crm/leads/:id`),
then the provider-independent engagement tables (`V18`–`V20`). Do not write a provider adapter before its
capability sheet is complete.

## 9. Two answers received after the meeting

**`Q-024` — the signature belongs to the user.** Held on their profile, following the sender address. A shared
block would put one rep's name on another's mail. `CRM-R-115`.

**`Q-025` — the Invoices tab shows the car and the customer, with typed amounts and a PDF.** VRM and customer
details come from the lead; vehicle price, total deposit and total due are **typed**, stored and attributed; a
**Generate PDF** action renders them from a template. Recorded as `ADR-090` and `CRM-R-117…120`.

The reconciliation that mattered: `ADR-077` requires the **statutory** invoice to be issued only at zero
balance, and the payment module does not exist. Rather than ignore that or refuse the request, the tab is a
**provisional payment summary**, visibly labelled, that never presents itself as a tax invoice and never
satisfies the zero-balance gate. Typed amounts are an explicit, attributed exception to "prices come from
inventory" — and they must become read-only when the statutory invoice lands (`Q-044`), so two different
figures for the same sale can never coexist.

## 10. Nine more answers (same day)

| Question | Answer | Effect |
|---|---|---|
| `Q-028` message body | **Yes, via the API** | The body is now an **ingest**, not a reference; `UNAVAILABLE` becomes an error to investigate rather than an expected state (`ACQ-R-4`) |
| `Q-029` telephone leads | **Retrieve both** where the API allows | Tracking number *and* caller details; missing one is absent, never inferred (`ACQ-R-6`) |
| `Q-034` duplicate customers | Match on **phone or email**; profile is **unique** | A known customer gets the new vehicle interest; no second profile (`ENG-R-1/3`) |
| `Q-040` re-engagement | **A new lead**, previous details visible in the timeline | Replaces the earlier "reactivate the lost lead" wording (`ENG-R-32`, `ADR-089`) |
| `Q-041` match override | **Manager and admin** | Salesperson refused (`ENG-R-40`) |
| `Q-042` leaver's leads | **Admin or sales manager transfers from settings** | Ownership is transferable configuration (`ENG-R-18`) |
| `Q-043` escalation | **Sales manager, sales controller, admin** — all, every time | `ENG-R-24` |
| `Q-044` invoice fields | Lock when **mandatory fields are complete** | Customer name, address, phone, price, due date; then read-only, later change is a new version (`CRM-R-121`) |
| `Q-026` deal vs lead | **Wait for Auto Trader's reply** | Deferred, not assumed (`ACQ-R-2` still stands) |

**The one that changed a decision rather than a detail** is `Q-040`: yesterday's model let a lost lead be
"reactivated" and start a new matching window. The client's answer is cleaner — re-engagement is a **new lead**
over the same customer, and the lost record stays as history. `ENG-R-32` and `ADR-089` were both updated so the
code is never written against the old shape.

**`Q-028` also changes tone.** The message body moved from "most likely to disappoint" to "confirmed available";
the requirement is now to ingest it and only record why a *particular* message has none.
