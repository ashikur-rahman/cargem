# Session 2026-12-06 (fifth) — Client decisions integrated, and four real gaps found

> **Goal:** fold the latest client decisions into the existing specification without duplicating anything.
> **Status:** complete. Documentation only. No source code, schema or data changed.

## 1. What the discovery phase found — and it changed the shape of the work

The brief said *"do not assume the existing implementation is absent."* I checked each area first, and two of
the six decisions turned out to be **already satisfied**, which is exactly why the instruction was right:

| Decision | Discovery result |
|---|---|
| **Global VAT setting** | **Already built** — `VAT_AND_MARGIN_MODEL` §2.1 reads the rate from `system_settings` with a `20.00` default, and `VAT-3` already forbids a rate literal in code. This decision **confirms** existing behaviour; no new mechanism |
| **Dealer margin setting** | **New** as a global setting, and its formula is **undefined** — see §3 |
| **Distance-sale document** | Described nowhere; **NEW** |
| **Document settings + signatures** | Documents existed as uploaded files; the **catalogue, versions and signature evidence are NEW** |
| **CRM reminders** | **NEW** — activities did not exist |
| **Drag-and-drop pipeline** | **NEW** — no stage model existed |

**No duplicate module, requirement or story was created for VAT.** That is the one place where a careless
answer would have added a second rate configuration.

## 2. The most consequential gap: there was no `DEPOSIT` status

The captures had shown a `Deposit` pill on the diary, and `WORKFLOWS` had **16 statuses with no `DEPOSIT`**.
The entire three-stage commercial progression the client described had nowhere to live.

Added: status **12a `DEPOSIT`**, and three transitions — `RESERVED → DEPOSIT` (`TR-014a`),
`DEPOSIT → RESERVED` on withdrawal (`TR-014b`), `DEPOSIT → SOLD` (`TR-014c`). The existing `RESERVED → SOLD`
path is untouched, so a customer who pays in full without a deposit still works.

## 3. The one thing I refused to build: the dealer-margin formula

The client confirmed **20% globally** but not **what the 20% applies to**. The brief was explicit, and correct:

> *"Do not assume whether the 20% is calculated on … profit before VAT, profit after VAT … create a business
> clarification request before changing financial calculations."*

So `FR-SET-006` and `SET-R-9` say the rate is **stored and displayed but consumed by nothing** until `BD-012`.
This matters more than it sounds: **20% of a £12,000 cost is £2,400; 20% of a £600 net profit is £120.** Both
display as "20% margin". Picking either produces plausible, confident, wrong money — the kind of error that
survives review because the number looks reasonable.

`BD-012` records all four candidate bases and recommends **none**.

## 4. The non-refundability has to live on the transaction

The £401 is non-refundable; the £99 follows its own booking terms. A single "deposit refundable?" flag on the
reservation is wrong the moment the customer reaches stage 2, because **the two payments have different
terms**. So `PAY-R-26` puts refundability on the **payment transaction row**, and `PAY-R-32` refuses a £401
refund without an authorised override.

## 5. Documents: one layout, conditional attachments

`DOC-R-14/15` encode the client's explicit instruction — one distance-sale document, **one invoice layout**,
the cancellation notice as a **conditional attachment**. Two layouts would drift, and the drift would be
invisible until a sale went wrong.

`DOC-R-9` keeps `informational`, `signature required` and `return required` **independent**, because a finance
disclosure is informational yet must still be sent and recorded. Collapsing them would lose the audit trail on
exactly the documents a regulator asks about.

## 6. Drag-and-drop is a transition command, not a visual trick

`PIPE-R-4/5/6/9` and `ADR-066`: the board sends the intended stage, the server validates the stage, the board
and the capability, persists, writes history and audit, and returns the state. A refused move reverts the
card and writes **no** audit entry.

Two rules I added because they are easy to forget and expensive to retrofit:

- **`PIPE-R-11`** — every transition needs a keyboard-accessible control. A drag-only pipeline excludes
  keyboard and screen-reader users from the sales process.
- **`PIPE-R-1`** — dragging a lead never creates a deal. The client asked for this explicitly, and it matters:
  a lead becoming a deal is a real business event, not a mouse gesture.

## 7. What the linter caught that I would otherwise have shipped broken

Adding eight capabilities broke `doc-lint` in four ways, and each was a real defect rather than noise:

1. **`perm-ungranted`** — a capability in the catalogue granted to no role. Fixed by granting to the right
   roles (and it caught that I had replaced `SYSTEM_ADMIN`'s explicit list with prose, so its grant count was 39
   against 0).
2. **`perm-unused`** — a capability named by no endpoint. Fixed by adding `EP-PIPE-006/007` and `EP-DOC-*`.
3. **`perm-unknown-api`** — I had used **three-segment** capability names (`documents.template.view`), which
   the linter's `module.action` grammar rejects. Renamed to the established two-segment form
   (`documents.read_templates`). That is a convention I broke, not a linter limitation.
4. **`endpoint-count`** — the API declared 100 endpoints against 124 rows. Corrected by **measuring** the
   tables, not by arithmetic.

## 8. Business decisions added

| ID | Question | Status |
|---|---|---|
| `BD-011` | Does `DEPOSIT` happen on payment or on the signed order form? | **OPEN** — blocks `TR-014a` |
| `BD-012` | What base and formula does the dealer margin use? | **OPEN** — blocks any margin calculation |
| `BD-013` | What exactly counts as a "distance sale"? | **OPEN** — blocks `DOC-R-12` |
| `BD-014` | Default signature requirement per existing document | **OPEN** — must be extracted, not assumed |
| `BD-015` | Courtesy-car cards | **DEFERRED** — no card management authorised |

`BD-011` is the one the brief itself flagged, and it is genuinely ambiguous: the sequence lists the order form
*before* the Deposit status, but says payment triggers both. Recorded rather than resolved.

## 9. Files created

- `docs/product/modules/M-DOCUMENTS.md` — 27 rules, template catalogue, triggers, signature evidence
- `docs/product/modules/M-CRM-ACTIVITIES.md` — 14 rules, activities, reminders, both boards
- `docs/product/modules/M-SETTINGS.md` — 11 rules, including why the margin formula is withheld

## 10. Files amended

- `docs/product/WORKFLOWS.md` — `DEPOSIT` status and `TR-014a/b/c`
- `docs/product/modules/M-PAYMENT.md` — §8 the three-stage lifecycle, `PAY-R-24…32`
- `docs/engineering/DECISIONS.md` — `ADR-065` documents, `ADR-066` reminders and boards, `ADR-067` global settings
- `docs/architecture/SECURITY_DESIGN.md` — 8 new capabilities, role grants, counts corrected
- `docs/architecture/API_SPECIFICATION.md` — 24 new endpoints, total measured at 124
- `docs/architecture/UI_UX_SPECIFICATION.md` — capability matrix and 7 new routes
- `docs/architecture/ERD.md` — §6b document, activity and pipeline tables
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-PAY-014…020`, `FR-DOC-001…009`, `FR-SET-001…006`,
  `FR-ACT-001…005`, `FR-PIPE-001…008`
- `docs/product/USER_STORIES.md` — `US-PAY-006…009`, `US-DOC-001…005`, `US-SET-001…003`, `US-ACT-001…002`,
  `US-PIPE-001…006`, 41 acceptance criteria
- `docs/engineering/TESTING_STRATEGY.md` — `TST-PAY-006…009`, `TST-DOC-001…005`, `TST-SET-001…003`,
  `TST-ACT-001…002`, `TST-PIPE-001…006`
- `docs/TRACEABILITY_MATRIX.md` — 35 rows
- `docs/product/crm-reservation/09-BUSINESS-DECISIONS.md` — `BD-011…015`
- `docs/product/END_TO_END_FLOW.md` v1.12 — stage 20c, the deposit step
- `docs/engineering/PARITY_MATRIX.md` — `PAR-250…260`; **179 rows, measured**
- `docs/README.md`, `docs/CHANGELOG.md`

## 11. Verified

`doc-lint` passes: **335 FRs, 181 stories, 540 acceptance criteria, 266 tests, 124 endpoints, 39 permissions.**
Parity re-counted by script: **179 unique rows** (177 NEW, 1 GREEN, 1 DEFERRED).

## 12. Implementation readiness

The brief asks for a proposed sequence before implementation, and it is unchanged in principle — the build
starts at **MS-R2 inventory**, then **MS-R4 CRM**, then **MS-R3 deal** (`ADR-061`).

**Where these decisions land:**

| Milestone | Additions |
|---|---|
| `MS-R2` | Global settings (`FR-SET-*`) — VAT already works; the margin rate is inert until `BD-012` |
| `MS-R4` | CRM activities, reminders and both pipeline boards (`FR-ACT-*`, `FR-PIPE-*`) |
| `MS-R3` | The deposit stage, payment split, document templates and signature evidence (`FR-PAY-*`, `FR-DOC-*`) |

**Four questions block parts of that, and none blocks all of it:**

- `BD-011` blocks only the exact transition order in `TR-014a`; the payments and documents can be built first.
- `BD-012` blocks **only** the margin calculation — everything else in settings is buildable now.
- `BD-013` blocks the distance-sale **condition**, not the document engine.
- `BD-014` blocks **defaults**, not the template mechanism.

So implementation can begin on the mechanism of every item while the four answers are obtained. That is the
practical position: **nothing is fully blocked**, but four rules cannot be completed without the client.
