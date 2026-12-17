# 2026-12-17 — Customer documents, Phase 1: the template catalogue

**Owner:** thread "Customer documents, IDD consent and templates". Follows
[2026-12-17-customer-documents-plan](./2026-12-17-customer-documents-plan.md).
**Goal:** document and email templates configurable from the back end (ADR-121): admin-edited, versioned, typed
fields the salesperson completes, live preview.

## Inspected (§1a)

`TeamService` / `TeamController` (JdbcTemplate services with explicit dealership scoping, `hasAuthority` checks),
`V22_6` (append-only trigger pattern), `SecondDealership` test cleanup (it truncates `users` with CASCADE, which also
empties template versions through `created_by`; the template test therefore truncates the catalogue first), V14
grants (`documents.manage_templates` is System Admin only; read for Sales Manager, Sales Executive, Finance).

## Decisions

- The renderer returns **blocks** (heading, paragraph, bullets; spans with bold/missing) as well as HTML and text,
  so screens draw the document as elements — `AGENTS.md` §6.7 forbids `dangerouslySetInnerHTML`. The HTML form is for
  email bodies only.
- No `current_version_id`: the current version is the highest `version_no` (no pointer to keep in step). Recorded in
  ERD §6c.
- The starter catalogue lives in code (`StarterCatalogue`) and is seeded per dealership on first use, so a dealership
  created later receives it too. An eleventh template, *Document link email*, carries a document's link (IDD-R-2).
- Sidebar: *Document templates* under Administration for template managers and for managers who read templates.
  Showing that section to a Sales Manager exposed an existing axe contrast failure on the section label; the label
  now uses `--color-text-muted` (app.css).

## Files changed

- Backend: `documents/api/TemplateDtos`, `documents/internal/service/{TemplateEngine, StarterCatalogue,
  DocumentTemplateService}`, `documents/internal/web/DocumentTemplateController`, `audit/api/AuditAction`
  (`DOCUMENT_TEMPLATE_CREATED/CHANGED`), migration `V22_25__document_templates.sql`.
- Tests: `TemplateEngineTest`, `DocumentTemplateTest`, `StarterCatalogueTest`, `frontend/e2e/documents.spec.ts`.
- Frontend: `features/documents/{api.ts, DocumentBlocks.tsx}`, `routes/settings/{DocumentTemplatesPage,
  DocumentTemplatePage}.tsx`, `styles/documents.css`, `app/App.tsx` (two routes), `components/layout/AppShell.tsx`
  (menu item), `components/ui/Icon.tsx` (`file-text`), `lib/permissions.ts`, `styles/app.css` (section label colour).
- Docs: `M-CUSTOMER-DOCUMENTS` §12, ERD §6c (as built), SECURITY_DESIGN §7.2, UI_UX_SPECIFICATION, demo guide
  `docs/demos/DOCUMENTS-PHASE-1-TEMPLATES-GUIDE.md`, SESSION_JOURNAL, CHANGELOG.

## Tested

- `./gradlew test --tests "com.cargem.documents.*"` — 7 passed (TemplateEngineTest 6, StarterCatalogueTest 1).
- `./gradlew securityTest --tests "com.cargem.documents.*"` — DocumentTemplateTest 7 passed (seeding, versioning and
  DB immutability, unknown placeholder refused, preview completeness, permissions for five roles and anonymous,
  dealership isolation).
- `tsc --noEmit`, `eslint src --max-warnings 0` — clean. `vitest run src/components/layout` — 3 passed.
- `playwright test e2e/documents.spec.ts` (Sales Manager, axe on both pages) — 1 passed.
- Local stack rebuilt; `V22_25` applied to the dev database (backup `C:\cargem-backups\cargem-before-doc-templates-20261217.dump`).
- Not run: the full backend and e2e suites.

## Next step

Phase 2 — IDD send from the lead, public IDD page, acknowledgement with evidence, finance tracker gate.

## Status (§9.1)

Phase 1 **Demonstrated** (browser test above). Editing as System Admin is covered by the integration tests; it was
not clicked through in a browser because the local admin account's password and authenticator belong to the user.
