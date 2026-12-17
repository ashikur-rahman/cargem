# 2026-12-17 — Customer documents, IDD consent, templates and uploads: specification (Phase 0)

**Owner:** thread "Customer documents, IDD consent and templates".
**Client request (13:02):** the brief discussed with the client on 2026-12-16 — Initial Document Disclosure and
consent (IDD-01…13), the initial template catalogue, electronic signing and receipts (DOC-01…10), customer document
management and verification (CUS-DOC-01…12), and the customer profile as the document repository. "Make proper
planning and documentation… show me how to achieve this", with document and email templates configurable from the
back end. Three screenshots supplied as illustrative UI only (finance section, finance approval template, document
centre).

## Inspected (§1a)

- `M-DOCUMENTS`, `FR-DOC-001…009`, `US-DOC-001…005`, `EP-DOC-001…012`, ERD §6b: template catalogue, versions,
  generated documents, acknowledgements — **specified, not built** (no table, no code).
- `documents.*` capabilities: in the catalogue and granted (`SALES_EXECUTIVE` has `documents.generate`,
  `documents.read_templates`) — **implemented as catalogue only**.
- `stored_files` (`V11`) — **schema implemented**, no `FileStorage`, no upload/download endpoint. `ADR-031` designs the
  abstraction (local volume now, S3-compatible by environment).
- `EmailPort.sendAs` / `LeadEmailSender` — **implemented**: mail from the salesperson's address (`ADR-085`), Mailpit
  locally. The Microsoft 365 connection is read-only lead intake (`ADR-102`) and is not needed for sending.
- WhatsApp Cloud API — **absent** (no credentials). Finance application — **absent**; finance module blocked on
  `OD-002`. Inventory, reservations, deposits — **specified, not built**.
- Legacy *Email IDD* (M-BOOKING, `OD-BOOK-8`) — the legacy equivalent of IDD-01; `OD-BOOK-8` answered.

## Decisions

- `ADR-120` accepted: customer links are tokenised single-purpose pages, not the portal non-goal.
- `ADR-121` accepted: one template catalogue for documents and messages, typed system/staff fields, in-house
  logic-less renderer, frozen snapshot and hash per send, no new dependency.
- `ADR-122` accepted: IDD is credit-check consent; a light finance-application tracker on the lead is gated on it.
- `ADR-123` **proposed, awaiting the client**: in-house simple e-signature (recommended) or a provider.
- `ADR-124` **proposed**: uploads in the `ADR-031` file store; two new capabilities (view customer files, verify)
  await approval as a security change (§11.2).

## Files changed

- New: `docs/product/modules/M-CUSTOMER-DOCUMENTS.md`, this entry.
- Amended: `PRODUCT_REQUIREMENTS` (`FR-DOC-010…019`), `USER_STORIES` (`US-DOC-006…012` with acceptance criteria),
  `TESTING_STRATEGY` (`TST-DOC-006…012`), `TRACEABILITY_MATRIX`, `API_SPECIFICATION` (`EP-DOC-013…026`, count
  211 → 225), `ERD` §6c, `DECISIONS` (`ADR-120…124`), `END_TO_END_FLOW` 1.25 (stage 27), `M-DOCUMENTS` (pointer,
  `OD-DOC-2`), `M-BOOKING` (`OD-BOOK-8` answered), `SESSION_JOURNAL`, `CHANGELOG`.
- No code, no migration.

## Tested

- `node scripts/doc-lint.mjs` — All checks passed (225 endpoints).

## Open questions

`OD-CDOC-1` IDD validity (default 90 days) · `OD-CDOC-2` legal IDD wording (seeded as DRAFT) · `OD-CDOC-3` finance
statuses · `OD-CDOC-4` may a Sales Executive open uploaded ID · `OD-CDOC-5` retention · `OD-CDOC-6` e-signature
approach · `OD-CDOC-7` production file store · `OD-CDOC-8` re-send on wording change.

## Next step

Phase 1 — template catalogue: migration for the §6c template columns, renderer and field validation, template
endpoints `EP-DOC-001…005`, Settings → Document templates screen with live preview, ten seeded templates.

## Status (§9.1)

**Specified** (documents above). Nothing is implemented.
