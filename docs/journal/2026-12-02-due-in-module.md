# Session 2026-12-02 — Due-In module (first module walkthrough)

> **Goal:** turn the client's walkthrough of the Due-In module, plus five screens, into a reviewed
> requirement specification.
> **Status:** complete; documentation only.

## 1. What the client explained

Due-In is the **entry point** of the system. The buying team records auctions and private purchases
here; a car reaches stock only by passing through it. Key mechanics:

- A purchase may be **funded by a third party**.
- The buyer enters a **VRM**; **VRM Lookup** calls a paid API (**20p per call**) that populates vehicle
  data. The data must be **reused**, not re-fetched.
- **OCR on the buying invoice** should populate Buyers Fee, VAT, Transport Fee, Assured Fee and Total —
  explicitly because manual entry **creates mistakes**.
- Seller details include address (API-populated) and phone; a map icon shows distance from Cargem; SMS
  goes via Twilio.
- A **second collection address** and **Invoice To** block exist for collection elsewhere; both should
  be OCR-populatable.
- Options: **on-site drop-off**, **seller bank details**.
- **Pay** marks it paid; **Add to Stock & Create Purchase Invoice** promotes it atomically.

## 2. What I judged to matter

Priority was assigned by business consequence, not by what appears on screen:

- **P1:** fee/VAT arithmetic, the lookup cache, the HPI/on-finance gate, seller bank details,
  collection scheduling, balance-due totals, atomic promotion.
- **Simplified:** bid-win/reserve analysis, map distance, the 44-logo make picker (→ search).
- **Dropped:** colour key 1–9, traffic-light dot, GB plate badge (layout artefacts).
- **Moved out:** the post-promotion action row (Cash Income, MPI/PDI reset, Assign Key No.) belongs to
  stock, workshop and finance.

## 3. The money rule, verified against a real record

BCA Blackbushe Toyota: price £14,050.00; buyers fee £492.00 (no VAT); transport £91.33 (VAT);
assured £49.80 (no VAT) → **Total VAT £18.27, Grand Total £14,701.40**. The arithmetic reconciles
exactly, and confirms fee VAT is not reclaimed and therefore enters landed cost.

## 4. The 20p lookup decision

Recorded as requirements, not as caching: persist the full payload, reuse it, make refresh an explicit
permissioned action that shows the cost, and surface month-to-date spend. Without this the integration
spends money every time a screen is opened.

## 5. Files changed

Added:
- `docs/product/modules/M-DUE_IN.md` — the module specification
- `docs/journal/2026-12-02-due-in-module.md`

Modified:
- `docs/product/PRODUCT_REQUIREMENTS.md` — `FR-DUE-001…014` (§6.14)
- `docs/product/USER_STORIES.md` — `EP-DUE`, `US-DUE-001…006`, `AC-US-DUE-*`
- `docs/TRACEABILITY_MATRIX.md` — §13b
- `docs/engineering/TESTING_STRATEGY.md` — `TST-DUE-001…008`
- `docs/engineering/PARITY_MATRIX.md` — `PAR-130…137`
- `docs/engineering/DECISIONS.md` — `OD-DUE-1…10`
- `docs/legacy/LEGACY_TO_NEW_MAPPING.md` — §3a Due-In disposition
- `docs/engineering/SESSION_JOURNAL.md`, `docs/CHANGELOG.md`

## 6. Open questions raised

Ten, recorded as `OD-DUE-1…10`. The three that matter most:

- **OD-DUE-1** — is the provider UKVD, and does one 20p call return MOT and spec data too?
- **OD-DUE-2** — is fee VAT always 20% or per fee type?
- **OD-DUE-5** — when `On Finance` is Yes, may the purchase proceed, and who settles it?

## 7. Next step

Await the next module walkthrough. Due-In is specified far enough to build at MS-R3; nothing in it
blocks MS-R0 or MS-R1.
