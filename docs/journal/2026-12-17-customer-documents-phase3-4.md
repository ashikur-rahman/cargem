# 2026-12-17 — Customer documents Phases 3 and 4: other documents, expiry, the profile document centre, customer uploads

**Owner:** Claude (project thread "customer documents") · **Spec:** [M-CUSTOMER-DOCUMENTS](../product/modules/M-CUSTOMER-DOCUMENTS.md) §6, §7, §9, §11, §12.2

## Goal

Client 15:55: "Build phase 3: other documents, expiry job, profile document centre. Build phase 4: customer upload
portal, review, the two new ID permissions." The permissions were approved by the client at 13:15 ("Access to
uploaded ID … yes add that"), which is the `AGENTS.md` §11.2 approval for `ADR-124`.

## Inspected first (§1a)

`CustomerDocumentService`, `PublicDocumentService`, `StarterCatalogue` (the reservation, deposit, collection, final
invoice and document-request templates already existed from Phase 1), `V11` `stored_files` (no Java code used it),
`application.yml` `cargem.storage`, the compose `uploads` volume, `RateLimitService`, the Phase 2 lead card and profile
section, and the permission precedent `V22_13`. Classification: issuing other documents **specified, not built**;
expiry **partially built** (on read only); file storage **absent in code** (table and config existed); uploads and
review **specified, not built**; the two capabilities **specified, approved, not built**.

## Decisions

- Uploaded files are filed through `platform.api.FileStorage` (local volume, `ADR-031`); `stored_files` gains
  `uploaded_via` and an optional uploader; `customer_files.file_id` references `(id, dealership_id)`.
- A Sales Executive sees uploads only for customers on leads assigned to them (`OD-CDOC-4` default), enforced in the
  service with a 404 for anyone else's file; opening by a salesperson is audited but does not start the review.
- The upload page is `/u/:token`, separate from `/d/:token`.
- The staff copy of a document (`EP-DOC-028`), the uploads list (`EP-DOC-029`) and cancelling a request
  (`EP-DOC-030`) were added; the specification had no endpoint for them.
- The public document page drops a body heading that repeats its title regardless of letter case.

## Files changed

- Backend: `V22_28__customer_file_permissions.sql`, `V22_29__customer_uploads.sql`; `platform.api.FileStorage`,
  `platform.internal.service.LocalFileStorage`; `documents.api.CustomerUploadDtos`, `CustomerDocumentDtos`
  (issue, options, copy); `CustomerDocumentService` (issue, send again, copy, field errors by label, references),
  `CustomerUploadService`, `DocumentExpiryJob`, `FinanceApplicationService`, `StarterCatalogue`;
  `CustomerDocumentController`, `CustomerUploadController`, `PublicUploadController`; `crm.api.LeadDocumentsPort`
  and `LeadDocumentsAdapter` (vehicle description, customer visibility); `identity.api.Permissions`;
  `audit.api.AuditAction` (four actions).
- Tests: `IssuedDocumentTest` (4), `CustomerUploadTest` (5), `PermissionMatrixTest`, `PermissionsCatalogTest`,
  `HttpSession` (multipart and byte downloads), `application-test.yml` (test uploads under `build/`).
- Frontend: `IssueDocumentPanel`, `CustomerUploadsPanel`, `DocumentCopyDialog`, `EvidenceDetails`, `LinkBox`,
  `LeadDocumentsCard`, `CustomerDocumentsSection` (tabs), `customerDocuments.ts`, `routes/public/CustomerUploadPage`,
  `CustomerDocumentPage`, `App.tsx` (one route), `lib/api-client.ts` (FormData), `lib/permissions.ts`,
  `styles/documents.css`, `generated/openapi.ts`; `e2e/documents-uploads.spec.ts`, `e2e/documents-idd.spec.ts`
  (scoped to the IDD block).
- Docs: API_SPECIFICATION (227 → 230), ERD §6c, SECURITY_DESIGN §4.2/§4.3/§7.2, UI_UX, M-CUSTOMER-DOCUMENTS §11,
  §12, §12.2, END_TO_END_FLOW 1.27, demo guide `DOCUMENTS-PHASE-3-4-GUIDE.md`, this entry, SESSION_JOURNAL,
  CHANGELOG, HANDOFF.

## Tested

- `./gradlew securityTest --tests "com.cargem.documents.*" --tests "com.cargem.identity.PermissionMatrixTest"`:
  38 tests, 0 failures (`CustomerUploadTest` proves magic-byte refusal, EXIF stripped, attachment / nosniff /
  no-store headers, audit of every view, review rules, rejection shown to the customer without the note, and that a
  receptionist (403), another salesperson (404) and another dealership (404) cannot reach a file).
- `./gradlew test securityTest` (whole backend): exit 0.
- Frontend: `tsc`, `eslint`, `vitest` 30/30.
- Playwright against the rebuilt local stack: `documents-uploads.spec.ts` (issue, sign, open the copy, request,
  upload from a phone-sized page, open, accept, signed receipts) 1/1; `documents-idd.spec.ts`, `documents-sign.spec.ts`,
  `documents.spec.ts` 1/1 each.

## Local database

Backed up to `C:\cargem-backups\cargem-before-v22-29-repair-20261217.dump`. Another thread rebuilt the backend while
`V22_29` was still being written, so the local database had the earlier draft; the one changed constraint was applied
by hand and the history checksum set to the final file's (the migration has never left this machine). Local DB at
**V22.29**.

## Open

- `OD-CDOC-5` retention of ID documents (nothing deleted automatically); `OD-CDOC-9` dealership phone; `OD-CDOC-2`
  IDD wording still draft.
- No My Day entry for signatures or uploads yet; *By vehicle* on the profile waits for documents to carry a vehicle.
- S3-compatible storage waits for hosting (`OD-009`).

## Next step

The client tries Phases 3 and 4 with the guide; then the reservation and deposit screens can attach their receipts to
the profile's *Finance and consent* tab.

## Completion report (§9.2)

1. **Requested:** Phases 3 and 4 as above. 2. **Inspected:** listed above. 3. **Changed:** listed above (commit named
"customer documents phases 3 and 4"). 4. **Tested:** listed above, all passing. 5. **Incomplete:** My Day entries,
By vehicle, retention. 6. **Risks:** files on local disk until hosting is decided; the `uploads` volume holds customer ID and
must be included in server backups once hosting is set up (`OD-009`). 7. **Approval:** none outstanding for this work (`ADR-124` approved 13:15).
8. **Status:** Implemented and tested (automated); browser flow passes; not yet demonstrated to the client.
