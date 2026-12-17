# 2026-12-17 — Customer documents Phase 2: IDD consent through a customer link, and the finance gate

**Owner:** Claude (project thread "customer documents") · **Spec:** [M-CUSTOMER-DOCUMENTS](../product/modules/M-CUSTOMER-DOCUMENTS.md) §3, §5, §10, §12.1

## Goal

Build Phase 2 of the plan: send the Initial Document Disclosure from a lead (email from the salesperson's address, a
link to copy, or WhatsApp click-to-chat), a public customer page with explicit consent, permanent evidence, the IDD
state on the lead and the profile, the finance application tracker gated by the IDD, and finance messages sent from
templates.

## Decisions recorded this session

- Client 13:20 (relayed with their message): **in-house simple e-signature** (`ADR-123` accepted, `OD-CDOC-6` closed)
  and **yes** to the two customer-file capabilities with the proposed grants (`ADR-124` accepted, `OD-CDOC-4`
  answered). Committed `3f4d9df`. The capabilities are added in Phase 4.
- The finance tracker's **code** lives in the documents module and reaches CRM through a new `crm.api.LeadDocumentsPort`,
  because CRM → documents and documents → CRM would be a module cycle (§12.1). The tables are the ERD's.
- An emailed IDD is sent **through the lead's conversation** (same sender, same `SENT`/`FAILED` record); the stored
  copy shows `[secure link]` instead of the link (`LINK-R-2`).
- An IDD template set to *Customer signs* is **refused** for sending until Phase 3 builds signing.

## Inspected (§1a)

`crm` lead visibility (`LeadService.requireVisibleLead`), `LeadConversationService` and `LeadEmailSender` (email from
the salesperson's address after commit), `lead_messages`, `customers`, `CurrentDealership` / connector principals
(`MailboxReader`), `AuditService` (IP, dealership from the principal), `RateLimitService`, `SecurityConfig`, Caddy
(overwrites `X-Forwarded-For`), the Phase 1 template engine and service, `ErrorCode`, the permission seed (V14).

Classification: IDD sending, customer links, evidence and the finance tracker were **specified, not built**; email
from the salesperson's address, lead visibility, rate limiting and the template engine **existed and were reused**.

## Files changed

- Migration `V22_26__customer_documents.sql`: `generated_documents`, `customer_links`, `document_deliveries`,
  `document_acknowledgements` (append-only), `finance_applications`, `finance_application_history` (append-only).
- CRM: `crm/api/LeadDocumentsPort.java` (new), `crm/internal/service/LeadDocumentsAdapter.java` (new),
  `LeadEmailSender.java` (a second listener for pre-rendered emails; the markup path unchanged).
- Documents: `api/CustomerDocumentDtos.java`, `internal/service/{CustomerLinks, CustomerDocumentService,
  FinanceApplicationService, PublicDocumentService}.java`, `internal/web/{CustomerDocumentController,
  PublicDocumentController}.java`.
- Platform: `SecurityConfig` (`/api/v1/public/**` permitted; CSRF unchanged), `ErrorCode.IDD_NOT_ACKNOWLEDGED`;
  audit: seven `AuditAction`s.
- Tests: `documents/CustomerDocumentTest.java` (8).
- Frontend: `features/documents/{customerDocuments.ts, LeadDocumentsCard.tsx, CustomerDocumentsSection.tsx,
  FieldInput.tsx}` (FieldInput moved out of the template page, now shared), `routes/public/CustomerDocumentPage.tsx`,
  `App.tsx` (`/d/:token` outside the signed-in layout), `LeadPage.tsx`, `CustomerPage.tsx`, `styles/documents.css`,
  `e2e/documents-idd.spec.ts`.
- Docs: M-CUSTOMER-DOCUMENTS (status, §12, §12.1, `OD-CDOC-9`), API_SPECIFICATION (`EP-DOC-027`, 226,
  `IDD_NOT_ACKNOWLEDGED`), ERD §6c as built, SECURITY_DESIGN §7.2, UI_UX (three rows), END_TO_END_FLOW 1.26, demo guide
  `DOCUMENTS-PHASE-2-IDD-GUIDE.md`, this journal, SESSION_JOURNAL, CHANGELOG.
- Local only (not committed): `.env` `APP_BASE_URL` now `http://localhost:8089`, so customer links open the web app;
  dev DB backed up to `C:\cargem-backups\cargem-before-customer-documents-20261217.dump` before `V22_26` was applied.

## Tested

- `./gradlew securityTest --tests "com.cargem.documents.*"` → 15 passed (`CustomerDocumentTest` 8, `DocumentTemplateTest` 7).
- `./gradlew test --tests "com.cargem.platform.arch.*" --tests "com.cargem.documents.*"` → passed (module boundaries).
- `./gradlew integrationTest --tests "com.cargem.crm.*" securityTest --tests "com.cargem.crm.*"` → 92 passed.
- Frontend `tsc --noEmit` and `eslint src --max-warnings 0` clean.
- `node scripts/doc-lint.mjs` → all checks passed.
- Browser (`e2e/documents-idd.spec.ts`, manual Playwright run against the local stack): the lead card and link issue
  worked; the run stopped at the customer page because the dev database's IDD template is at **version 2, set to
  *Customer signs*** (saved by the `admin` login at 13:34), so the page offered no acknowledgement. Asked the user
  which they want. The full backend flow is covered by `CustomerDocumentTest`.

## Open / not done

- Browser demonstration of the acknowledgement, pending the IDD template setting (asked 14:05).
- My Day entry for an acknowledged IDD; the daily expiry job; per-dealership IDD validity (`OD-CDOC-1`).
- `{{dealership.phone}}` has no source (`OD-CDOC-9`); IDD wording still DRAFT (`OD-CDOC-2`).
- Test leads "Iris Demo …" and `IDD-000001` were created in the local dev database by the browser run.

## Next step

When the IDD is set back to *Acknowledge*, rerun `e2e/documents-idd.spec.ts`, then Phase 3: issue any document
template from the lead, in-house signing (typed name, drawn signature, consent; `ADR-123`), the expiry job and the
profile document centre.
