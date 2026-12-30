# Module: Customer Documents — IDD Consent, Templates, e-Signature, Uploads and the Profile Repository

> **Owner:** Product & Engineering
> **Status:** Specified 2026-12-17 from the client brief of 2026-12-16 (IDD-01..13, DOC-01..10,
> CUS-DOC-01..12, profile repository). **Phase 1 (templates) is built and tested; Phase 2 (IDD and finance gate, acknowledged or signed) is built, tested and demonstrated in the browser; Phases 3–4 are not**; §12 is the delivery plan and
> each phase records its status in the session journal.
> **Decisions:** `ADR-120` (customer links are tokenised pages, not a portal) · `ADR-121` (one template catalogue
> for documents and messages, typed fields, in-house renderer) · `ADR-122` (IDD is credit-check consent; it gates
> the finance application) · `ADR-123` (electronic signature — **in-house, accepted 2026-12-17**) · `ADR-124`
> (customer uploads in the ADR-031 file store)
> **Extends:** [M-DOCUMENTS](./M-DOCUMENTS.md) (template catalogue, versioning, evidence rules `DOC-R-1..27`) —
> this module does **not** replace it; every `DOC-R-` rule still holds.
> **Related:** [M-CRM](./M-CRM.md) · [M-CRM-ENGAGEMENT](./M-CRM-ENGAGEMENT.md) · [M-BOOKING](./M-BOOKING.md) ·
> [M-PAYMENT](./M-PAYMENT.md) · [ERD §6c](../../architecture/ERD.md) · [API §2.7a](../../architecture/API_SPECIFICATION.md) (`EP-DOC-013…026`)

---

## 1. What the client asked for, in one paragraph

Customer paperwork today travels as email attachments and WhatsApp photos, and staff search their own inboxes to
find it. The client wants three things: (1) the **Initial Document Disclosure (IDD)** held on the CARGEM server,
opened by the customer from a link, and **acknowledged online** — an acknowledgement that authorises a credit
check and must exist **before** a finance application is started; (2) **every customer document generated from a
configurable template**, delivered by link, signed online where required and filed centrally; (3) **customer
uploads** (driving licence, proof of address) requested, uploaded, reviewed and verified from the customer's
profile — which becomes the one place every document about that person is found.

**The rule the client stressed:** *the IDD is an authorisation for the dealership to carry out a credit check. It
is not an approval of finance.* The system must never present an acknowledged IDD as finance approval.

### 1.1 What already exists (the §1a inspection, 2026-12-17)

| Area | Finding | Classification |
|---|---|---|
| Template catalogue, versions, generated documents, acknowledgements | [M-DOCUMENTS](./M-DOCUMENTS.md), `FR-DOC-001..009`, `US-DOC-001..005`, `EP-DOC-001..012`, ERD §6b | **Specified, not built** — no table, no code |
| Permissions `documents.read_templates/manage_templates/generate/acknowledge` | In the catalogue and granted (`SALES_EXECUTIVE` has `documents.generate`) | **Implemented** (catalogue only; no endpoint uses them yet) |
| `stored_files` table | `V11__files.sql` with random keys, detected MIME, size and checksum constraints | **Implemented** (schema only; no `FileStorage` code, no upload or download endpoint) |
| `FileStorage` abstraction | `ADR-031` — local volume in development, S3-compatible by environment in production | **Designed, not built** |
| Outbound email | `EmailPort.sendAs` sends from the salesperson's own address (`ADR-085`); local stack delivers to Mailpit | **Implemented and in use** (`LeadEmailSender`) |
| Microsoft 365 mailbox | Read-only lead intake through Graph (`ADR-102`, `Mail.Read`) | **Implemented** — not a sending path, and not needed as one |
| WhatsApp Cloud API | No credentials, no adapter | **Absent** — shown as *Not connected*, never faked |
| Legacy "Email IDD" button | [M-BOOKING](./M-BOOKING.md) booking-screen action; `OD-BOOK-8` asked what it sends | **Exists in legacy** — answered here: it sends the Initial Disclosure Document (§3) |
| Finance application | No entity, no status. Invoicing/finance is blocked on `OD-002` | **Absent** — a light tracker is specified here (§5) |
| Vehicles, reservations, deposits, invoices | Inventory not built; reservations/deposits specified in M-BOOKING / M-PAYMENT | **Specified, not built** — linked through the hooks of §8 |
| Customer profile page | `/crm/customers/:publicId` with details, leads and history | **Implemented** — gains the Documents area (§9) |

---

## 2. Vocabulary

| Term | Meaning |
|---|---|
| **Template** | An admin-maintained definition in Document Settings: a fixed body, typed fields, behaviour flags. Versioned. |
| **Document template** | A template whose output is a **page the customer opens** (IDD, receipts, invoice, agreements). |
| **Message template** | A template whose output is an **email or WhatsApp text** (Finance Approved, Document Request, follow-up). |
| **System field** | A field the platform fills (customer name, dealership name, link, salesperson). The salesperson cannot edit it. |
| **Staff field** | A field the salesperson **must complete** before sending (monthly payment, term, APR). Typed and validated. |
| **Issued document** | One rendered, immutable instance sent to one customer: pinned template version, frozen text, hash. |
| **Customer link** | A single-purpose, unguessable, expiring URL that opens one issued document or one upload request. |
| **Acknowledgement** | The customer's recorded confirmation (IDD: *I acknowledge and authorise a credit check*). |
| **Signature** | The customer's recorded signature on a document that requires one (§6, `ADR-123`). |
| **Document request** | Staff asking the customer to upload specific documents (driving licence, proof of address). |

---

## 3. Initial Document Disclosure (IDD-01 … IDD-13)

### 3.1 The workflow

```mermaid
sequenceDiagram
    actor S as Salesperson
    participant P as CARGEM
    actor C as Customer
    S->>P: Lead page, Send Initial Document Disclosure
    P->>P: Issue IDD from the current template version, freeze text and hash
    P->>P: Create customer link (random token, hash stored, expiry)
    P-->>C: Email from the salesperson's address, or a link the salesperson copies or opens in WhatsApp
    C->>P: Opens the link (no login)
    P->>P: Record first view (VIEWED)
    C->>P: Ticks the consent box, clicks I Acknowledge and Authorise
    P->>P: Record acknowledgement with IP, user agent, time, version, document hash, consent wording
    P-->>C: Confirmation page, print or download a copy
    P-->>S: Lead and customer show IDD Acknowledged, timeline entry, notification
    S->>P: Start finance application (now allowed)
```

### 3.2 Features mapped to rules

| Client ID | Feature | Rule(s) | Requirement |
|---|---|---|---|
| IDD-01 | Centralised IDD document | IDD-R-1, IDD-R-2 | FR-DOC-010 |
| IDD-02 | Public document link | IDD-R-3, LINK-R-1..8 | FR-DOC-011 |
| IDD-03 | Customer document access (email or WhatsApp) | IDD-R-4 | FR-DOC-011 |
| IDD-04 | Print or download | IDD-R-5 | FR-DOC-011 |
| IDD-05 | Acknowledgement button | IDD-R-6 | FR-DOC-012 |
| IDD-06 | Explicit consent to a credit check | IDD-R-6, IDD-R-7 | FR-DOC-012 |
| IDD-07 | Consent tracking | IDD-R-9 | FR-DOC-012 |
| IDD-08 | IP address | IDD-R-8 | FR-DOC-012 |
| IDD-09 | Timestamp | IDD-R-8 | FR-DOC-012 |
| IDD-10 | Permanent audit record | IDD-R-8, IDD-R-10 | FR-DOC-012 |
| IDD-11 | Finance application restriction | IDD-R-11, FIN-R-1 | FR-DOC-013 |
| IDD-12 | Salesperson notification | IDD-R-12 | FR-DOC-014 |
| IDD-13 | Stored on the customer profile | IDD-R-13 | FR-DOC-014 |

| ID | Rule |
|---|---|
| IDD-R-1 | The IDD is a **document template** (`code = IDD`) in Document Settings. Its wording is maintained by an administrator, never in code; each edit is a new immutable version (`DOC-R-22`). |
| IDD-R-2 | The IDD is **never sent as an email attachment**. The email or WhatsApp message carries only the customer link. |
| IDD-R-3 | **Send Initial Document Disclosure** issues one document from the *current* version and creates one customer link. Re-sending while one is outstanding re-uses the same issued document and issues a fresh link; the old link is revoked. |
| IDD-R-4 | Delivery is by **email** (from the salesperson's address, `ADR-085`) or **copy link** / **open in WhatsApp** (click-to-chat on the salesperson's own phone). The WhatsApp Cloud API is shown as *Not connected* until credentials exist; nothing claims a WhatsApp message was delivered. |
| IDD-R-5 | The customer page is print-friendly and offers **Print / Save as PDF**; after acknowledgement it shows the acknowledgement block (date, time, reference) so the printed copy carries it. |
| IDD-R-6 | Acknowledgement needs an **explicit, unticked-by-default** consent box with the consent wording of the version, then **I Acknowledge and Authorise**. Nothing is pre-ticked; scrolling or opening is not consent. |
| IDD-R-7 | The consent wording says, in plain words, that the customer authorises a **credit check** and that **this is not an approval of finance**. The page, the confirmation and the staff screens never use the word *approved* for an IDD. |
| IDD-R-8 | An acknowledgement records: issued document, customer, template **version number**, **SHA-256 of the frozen text**, the exact consent wording shown, the customer's **IP address** (from the trusted proxy header only), **user agent**, **server timestamp (UTC)**, and the link it came through. |
| IDD-R-9 | IDD status per customer is derived from issued IDDs: `NOT_SENT` → `SENT` → `VIEWED` → `ACKNOWLEDGED`, or `EXPIRED` / `CANCELLED`. The status shown is the most advanced live one. |
| IDD-R-10 | Acknowledgement records are **append-only**: the application role has no `UPDATE`/`DELETE` on them, they are never edited, and an audit event `DOCUMENT_ACKNOWLEDGED` is written in the same transaction. |
| IDD-R-11 | A finance application **cannot be started** for a customer without an `ACKNOWLEDGED` IDD (§5). The refusal is enforced by the API, not by hiding a button. |
| IDD-R-12 | On acknowledgement the lead and the customer show **IDD Acknowledged**, a timeline entry is written to the lead, and the assigned salesperson sees it on My Day and the lead page. |
| IDD-R-13 | The IDD, its link history, views and acknowledgement are listed on the **customer profile** and remain there after the lead closes. |
| IDD-R-14 | A link that has expired or been revoked shows a plain *This link is no longer valid — please contact the dealership* page; it never reveals the customer's name or the document. |

**Open:** whether an acknowledged IDD stays valid indefinitely, for a period, or only for one finance application
(`OD-CDOC-1`); default until answered — **valid for 90 days**, configurable per dealership. The legal wording of
the IDD is the client's to supply (`OD-CDOC-2`); the seeded template is marked **DRAFT — replace before use**.

---

## 4. Templates: how documents and emails become configurable (DOC-01, template catalogue)

### 4.1 The idea in one sentence

A template is a **fixed body written by an administrator** plus a **list of typed fields**; the platform fills the
system fields, the salesperson completes the staff fields, and the result is frozen at the moment it is sent.

This is exactly the client's *Finance approval notification* example: the body (*"We are pleased to inform you
that your vehicle finance has been approved…"*) never changes at send time; **Monthly payment (£)**, **Finance
term (months)** and **APR (%)** are staff fields the salesperson must complete, and the preview shows the message
exactly as the customer will receive it, with *Required fields completed* once every required field is valid.

### 4.2 What a template version holds

| Part | Content |
|---|---|
| **Kind** | `DOCUMENT` (a page the customer opens, may need acknowledgement or signature) or `MESSAGE` (email/WhatsApp text) |
| **Code, name, category** | `IDD`, *Initial Document Disclosure*, `DISCLOSURE` — categories extend `DOC-R-8` with `DISCLOSURE`, `RECEIPT`, `NOTIFICATION`, `REQUEST` |
| **Subject** | Email subject line, with fields (`MESSAGE`, and the delivery email of a `DOCUMENT`) |
| **Body** | Text with `{{field}}` placeholders and a small, safe formatting set: paragraphs, `#` headings, `-` bullet lists, `**bold**` |
| **Fields** | Ordered list: key, label, type, required, source (`SYSTEM` or `STAFF`), help text, choices for `CHOICE` |
| **Behaviour** | `acknowledgement_required`, `signature_required`, consent wording, link validity (days), trigger, mandatory/optional (`DOC-R-3`, `DOC-R-9`, `DOC-R-10`) |
| **Delivery message** | For a `DOCUMENT`: which `MESSAGE` template carries its link (e.g. IDD → *Your documents from {{dealership.name}}*) |
| **Version metadata** | Version number, author, created at, effective from, change note |

### 4.3 Field types and validation

| Type | Accepts | Renders as | Example |
|---|---|---|---|
| `TEXT` | 1–500 characters | Escaped text | Collection address |
| `MULTILINE` | 1–2000 characters | Escaped paragraphs | Additional notes |
| `MONEY` | Decimal, 2 places, ≥ 0 (string, never float — AGENTS §6.3) | `£1,234.00` | Monthly payment |
| `INTEGER` | Whole number with min/max | `48` | Finance term (months) |
| `PERCENT` | Decimal 0–100, up to 2 places | `0.9%` | APR |
| `DATE` | ISO date | `17 December 2026` (en-GB) | Collection date |
| `CHOICE` | One of the configured options | The option label | Finance company |

**System fields** available to every template (the catalogue is code, the use is configuration):
`customer.firstName`, `customer.fullName`, `customer.email`, `dealership.name`, `dealership.phone`,
`site.name`, `salesperson.name`, `salesperson.email`, `document.link`, `document.reference`, `today`,
`vehicle.description` and `vehicle.registration` (from the lead's vehicle of interest; empty until inventory
exists, §8). An administrator cannot invent a system field; a placeholder that matches no field is a
**validation error when the template is saved**, not a blank in a customer's email.

### 4.4 Rules

| ID | Rule |
|---|---|
| TPL-R-1 | Templates are edited in **Settings → Document templates** by holders of `documents.manage_templates`. Saving creates a new version; earlier versions are read-only (`DOC-R-22`). |
| TPL-R-2 | The renderer is **logic-less**: placeholder substitution and the four formatting marks of §4.2 only. No conditions, loops, expressions, scripts or raw HTML — an administrator cannot inject markup into a customer page. |
| TPL-R-3 | **Every value is escaped** for the output it lands in (HTML for pages and HTML email, plain for text email). |
| TPL-R-4 | A template cannot be saved with an unknown placeholder, a duplicate field key, or a required staff field that the body never uses. |
| TPL-R-5 | Sending is refused until every required staff field is present and valid for its type; the error names the field. The preview endpoint returns the same validation, so the screen shows *Required fields completed* only when the send would succeed. |
| TPL-R-6 | An issued document or sent message stores the **frozen rendered text**, the **field values used**, the **pinned version** and a **SHA-256** of the frozen text. Editing the template afterwards changes nothing already sent (`DOC-R-4`). |
| TPL-R-7 | A template may be **deactivated**, never deleted while anything was issued from it. A deactivated template cannot be sent; its history stays readable. |
| TPL-R-8 | Each dealership has its own catalogue (tenant-scoped, `ADR-045`); the ten starter templates of §4.5 are seeded per dealership and are then the dealership's to edit. |
| TPL-R-9 | Staff field values that are personal data are stored on the issued document (they are its content) but **never in audit rows** — the audit records `{"fields": ["monthlyPayment","term","apr"]}`, not the values (`AGENTS.md` §6.5). |

### 4.5 The starter catalogue (client brief)

| Code | Template | Kind | Trigger (today) | Trigger (when the owning module exists) | Ack / sign |
|---|---|---|---|---|---|
| `IDD` | Initial Document Disclosure | DOCUMENT | Salesperson: *Send IDD* | Salesperson requests finance | Acknowledge + consent |
| `RESERVATION_CONFIRMATION` | Vehicle Reservation Confirmation | DOCUMENT | Manual, from the lead | Vehicle reserved (M-BOOKING) | Sign (per `ADR-123`) |
| `DEPOSIT_RECEIPT` | Deposit Receipt | DOCUMENT | Manual, from the lead | Deposit received (M-PAYMENT) | Sign |
| `FINANCE_UPDATE` | Finance Application Update | MESSAGE | Finance status changes (§5) | same | — |
| `FINANCE_APPROVED` | Finance Approved | MESSAGE | Finance status → Approved | same | — |
| `FINANCE_DECLINED` | Finance Declined | MESSAGE | Finance status → Declined | same | — |
| `FINAL_INVOICE` | Final Invoice | DOCUMENT | **Not available** until invoicing (`OD-002`) | Invoice generated | Sign |
| `COLLECTION_CONFIRMATION` | Vehicle Collection Confirmation | DOCUMENT | Manual, from the lead | Collection arranged (M-LOGISTICS) | Sign |
| `DOCUMENT_REQUEST` | Document Request | MESSAGE | Staff creates a document request (§7) | same | — |
| `FOLLOW_UP` | General Customer Follow-up | MESSAGE | Salesperson initiates | same | — |

| ID | Rule |
|---|---|
| TPL-R-10 | A status-change trigger (e.g. finance → Approved) **proposes** the message; the salesperson completes the staff fields and presses Send. Nothing is sent to a customer automatically with salesperson-supplied figures they have not seen (consistent with `ADR-089`'s no-automatic-contact stance). |
| TPL-R-11 | `FINAL_INVOICE` is listed but **cannot be issued** until the invoicing boundary (`OD-002`) is decided; the screen says so instead of hiding it. |
| TPL-R-12 | New templates can be added by an administrator at any time (*"additional templates can be introduced"*); a new **trigger** needs code and is a change request. |

---

## 5. Finance application tracker (IDD-11, screenshot 1)

The client's first screenshot shows a *Customer finance section*: **IDD acknowledgement** and **Finance
application** with a status the salesperson controls. No finance application exists in the platform today, and
the finance module is blocked on `OD-002`. This module specifies only the **tracker** the gate needs — not
lender integration, not affordability, not commission.

| Status | Meaning |
|---|---|
| `NOT_STARTED` | Default. Shown as *Not started*. |
| `IN_PROGRESS` | The salesperson is preparing or has submitted the application to a lender. |
| `APPROVED` | The lender approved it. Proposes the `FINANCE_APPROVED` message. |
| `DECLINED` | The lender declined it. Proposes the `FINANCE_DECLINED` message. |
| `WITHDRAWN` | The customer or dealership withdrew it. |

| ID | Rule |
|---|---|
| FIN-R-1 | Moving out of `NOT_STARTED` requires an **acknowledged, still-valid IDD** for the lead's customer (`IDD-R-11`, `OD-CDOC-1`). The API refuses with `IDD_NOT_ACKNOWLEDGED`. |
| FIN-R-2 | Every status change records actor, time, from, to and an optional note, and writes an audit event. **2026-12-30 (`ADR-158`):** each one is also on the lead's timeline and in its History, a withdrawn application's too. |
| FIN-R-3 | `APPROVED`/`DECLINED` may be followed by `IN_PROGRESS` again (a re-proposal to another lender); `WITHDRAWN` is final for that application, and a new application may be started. |
| FIN-R-4 | One open application per lead. History is kept and shown on the customer profile. |
| FIN-R-5 | The tracker lives in the CRM module on the lead (the transaction proxy until deals exist, §8). When the finance module is built it **adopts** these rows; it does not start a second record. |

**Open:** whether the status list matches Cargem's practice — e.g. a separate *Submitted* or *Referred* state
(`OD-CDOC-3`). Default: the five above.

---

## 6. Electronic signing and receipt management (DOC-01 … DOC-10)

| Client ID | Feature | Rule(s) | Requirement |
|---|---|---|---|
| DOC-01 | Generate from templates | TPL-R-1..12 | FR-DOC-015 |
| DOC-02 | Sign online | SIG-R-1..6 | FR-DOC-016 |
| DOC-03 | Deliver by email or WhatsApp link | IDD-R-4, LINK-R-1..8 | FR-DOC-011 |
| DOC-04 | Confirmation that the customer signed | SIG-R-5 | FR-DOC-016 |
| DOC-05 | Store signed documents against the customer | SIG-R-4, PROF-R-1 | FR-DOC-016 |
| DOC-06 | Document history per customer | PROF-R-1 | FR-DOC-019 |
| DOC-07 | Retrieval by authorised staff | PROF-R-2, UPL-R-8 | FR-DOC-019 |
| DOC-08 | Signature timestamp | SIG-R-3 | FR-DOC-016 |
| DOC-09 | Status: pending, sent, viewed, signed, expired, cancelled | DST-R-1 | FR-DOC-015 |
| DOC-10 | Linked to vehicle and transaction | HOOK-R-1..3 | FR-DOC-015 |

### 6.1 Document status (DOC-09)

```mermaid
stateDiagram-v2
    [*] --> PENDING: issued, not yet sent
    PENDING --> SENT: emailed or link shared
    SENT --> VIEWED: customer opened the link
    VIEWED --> ACKNOWLEDGED: acknowledgement-only document
    VIEWED --> SIGNED: signature-required document
    PENDING --> CANCELLED: staff cancels
    SENT --> CANCELLED
    VIEWED --> CANCELLED
    SENT --> EXPIRED: link validity passed
    VIEWED --> EXPIRED
    EXPIRED --> SENT: staff re-sends, new link
```

| ID | Rule |
|---|---|
| DST-R-1 | Issued-document status is one of `PENDING`, `SENT`, `VIEWED`, `ACKNOWLEDGED`, `SIGNED`, `EXPIRED`, `CANCELLED`; only the transitions in §6.1 exist. `ACKNOWLEDGED` and `SIGNED` are terminal. `FAILED` sends stay visible and retryable (`DOC-R-23`) as a delivery record, not a document status. |
| DST-R-2 | `EXPIRED` is set by the link's expiry, evaluated on read and by a daily job — never by a client call. |
| DST-R-3 | Cancelling needs `documents.generate` and a reason; it revokes every live link of the document. |

### 6.2 Signature (DOC-02, DOC-04, DOC-08) — approach awaiting the client's choice (`ADR-123`)

Two ways to meet DOC-02 were put to the client on 2026-12-17:

| | **A. In-house simple electronic signature** (recommended) | **B. Third-party e-signature provider** (DocuSign, Dropbox Sign, Adobe Sign…) |
|---|---|---|
| What the customer does | Opens the link, reads, types their full name, draws a signature with finger or mouse, ticks *I agree to sign electronically*, presses **Sign** | Receives the provider's email or embedded page, signs there |
| Evidence kept | Frozen text + SHA-256, signature image, typed name, IP, user agent, UTC timestamp, link used, version; an evidence block appended to the stored copy | The provider's sealed PDF and audit certificate |
| Legal standing (UK) | A simple electronic signature, admissible under the Electronic Communications Act 2000 and UK eIDAS, appropriate for receipts, reservations and acknowledgements | Same class for standard envelopes; advanced signatures available at higher tiers |
| Cost | No subscription; development time only | Per-user or per-envelope subscription; a contract and a data-processing agreement (§11.2 approval) |
| Dependencies | None new | API credentials, webhook endpoint, provider outage risk |
| Regulated finance agreements | **Not used for them** — the lender's own signing platform signs the credit agreement | Same |

| ID | Rule (apply to either option) |
|---|---|
| SIG-R-1 | Only a template with `signature_required` can be signed; a signature can never be recorded by staff on the customer's behalf through the link flow. |
| SIG-R-2 | Signing requires the consent tick *I agree to sign this document electronically* plus the signature; nothing is pre-filled. |
| SIG-R-3 | The signature record holds the evidence of `IDD-R-8` plus the signature artefact (image or provider reference). As built (in-house, `ADR-123`): the typed name and the drawn signature as pen strokes with their fingerprint (`V22_27`). |
| SIG-R-4 | The signed copy is stored immutably against the issued document and the customer (`DOC-R-5`, `DOC-R-20`). |
| SIG-R-5 | The salesperson sees **Signed** on the lead and profile, with time, and a timeline entry, as for `IDD-R-12`. |
| SIG-R-6 | A **wet-signed** paper return may still be uploaded by staff with `documents.acknowledge` (`DOC-R-6`, method `UPLOAD`); the record says which method was used. |

---

## 7. Customer document requests and uploads (CUS-DOC-01 … 12)

| Client ID | Feature | Rule(s) | Requirement |
|---|---|---|---|
| CUS-DOC-01 | Staff request documents | UPL-R-1 | FR-DOC-017 |
| CUS-DOC-02 | Secure upload page | UPL-R-2, LINK-R-1..8 | FR-DOC-017 |
| CUS-DOC-03 | Driving licence | UPL-R-3 | FR-DOC-017 |
| CUS-DOC-04 | Proof of address | UPL-R-3 | FR-DOC-017 |
| CUS-DOC-05 | Classification | UPL-R-4 | FR-DOC-017 |
| CUS-DOC-06 | Staff review | UPL-R-5 | FR-DOC-018 |
| CUS-DOC-07 | Accept / verify | UPL-R-5 | FR-DOC-018 |
| CUS-DOC-08 | Reject and request replacement | UPL-R-6 | FR-DOC-018 |
| CUS-DOC-09 | Status tracking | UPL-R-7 | FR-DOC-018 |
| CUS-DOC-10 | Linked to the right customer | UPL-R-1, LINK-R-3 | FR-DOC-017 |
| CUS-DOC-11 | Access control | UPL-R-8 | FR-DOC-019 |
| CUS-DOC-12 | Audit history | UPL-R-9 | FR-DOC-018 |

```mermaid
stateDiagram-v2
    [*] --> REQUESTED: staff asks, link sent
    REQUESTED --> UPLOADED: customer uploads
    UPLOADED --> UNDER_REVIEW: staff opens it
    UNDER_REVIEW --> ACCEPTED: verified
    UNDER_REVIEW --> REJECTED: wrong or unreadable, reason given
    REJECTED --> REQUESTED: replacement requested automatically
    REQUESTED --> CANCELLED: staff withdraws the request
```

| ID | Rule |
|---|---|
| UPL-R-1 | A **document request** belongs to one customer (optionally one lead) and lists one or more **document types** (configurable list; seeded: *Driving licence (front)*, *Driving licence (back)*, *Proof of address*, *Other*). It is sent with the `DOCUMENT_REQUEST` message template and a customer link. |
| UPL-R-2 | The upload page shows the dealership name, what is requested and nothing else about the customer. It accepts **JPEG, PNG and PDF**, up to **20 MB** per file and **10 files** per request, checked by **magic bytes**, never by extension (`AGENTS.md` §6.4). |
| UPL-R-3 | Each file is uploaded **against a requested type**, so classification starts from the customer's own choice. |
| UPL-R-4 | Staff can **re-classify** a file; automatic classification (OCR or AI) is not built and would need its own decision (`AGENTS.md` §1 — AI never commits a change). |
| UPL-R-5 | Opening an uploaded file moves it to `UNDER_REVIEW`; **Accept** (verified) or **Reject** needs `documents.verify` (`ADR-124`, proposed) and is recorded with actor and time. |
| UPL-R-6 | Rejecting needs a reason chosen from a list (*Unreadable*, *Expired*, *Wrong document*, *Name does not match*, *Address does not match*, *Other* + note); the item returns to `REQUESTED` and the customer may be sent the same link again with the reason. |
| UPL-R-7 | Status per requested item is `REQUESTED`, `UPLOADED`, `UNDER_REVIEW`, `ACCEPTED`, `REJECTED` or `CANCELLED`; the request's status is the least advanced of its items. |
| UPL-R-8 | Uploaded identity documents are **restricted**: listing and viewing needs `documents.view_customer_files` (`ADR-124`, proposed); they are never served statically, always through `GET /files/{publicId}` with `Content-Disposition: attachment`, `nosniff`, `no-store`. |
| UPL-R-9 | **Every view and download is audited** (`FILE_VIEWED`), as are upload, classification, acceptance and rejection — with actor, customer and file, never the file contents. |
| UPL-R-10 | Images are **re-encoded** on upload to strip EXIF and GPS data; PDFs are stored as received after the magic-byte and size checks. |
| UPL-R-11 | Retention of identity documents is a policy decision (`OD-CDOC-5`); until decided nothing is deleted automatically. |

---

## 8. Hooks for modules that do not exist yet (DOC-10)

| ID | Rule |
|---|---|
| HOOK-R-1 | Every issued document and request records `customer_id` (required) and, when known, `lead_id`. The lead is the **transaction proxy** until deals and reservations are built. |
| HOOK-R-2 | Two nullable references, `subject_type` + `subject_public_id` (`RESERVATION`, `PAYMENT`, `INVOICE`, `VEHICLE`, `DEAL`), are reserved so the owning module can attach its documents later **without a schema change**; until then they are empty. |
| HOOK-R-3 | The vehicle shown on a document comes from the lead's vehicle of interest (`lead_vehicles`), copied into the frozen text at issue time; when inventory exists the reference becomes the vehicle's `publicId`. |

---

## 9. The customer profile as the document repository (section 6 of the brief)

The profile gains a **Documents** area with these sections, each with its own empty and 403 state:

| Section | Shows | Source | Available |
|---|---|---|---|
| Finance & consent | IDD status, acknowledgement evidence, finance applications and their history | §3, §5 | Phase 2 |
| Issued documents | Every issued document: template, version, status, sent/viewed/signed times, reference, open | §6 | Phase 2–3 |
| Signed receipts and invoices | Issued documents in categories `RECEIPT`/`INVOICE` with status `SIGNED` | §6 | Phase 3 |
| Uploaded documents | Driving licence, proof of address, others — with verification status | §7 | Phase 4 |
| Document requests | Outstanding and past requests | §7 | Phase 4 |
| Communication history | Emails and messages already on the lead timeline, plus template sends | existing CRM | Phase 2 |
| Reservations and deposits | Records from M-BOOKING / M-PAYMENT | Not built | Shown as *Arrives with reservations* |
| By vehicle | Documents grouped by the vehicle they mention | §8 | Phase 3 |

| ID | Rule |
|---|---|
| PROF-R-1 | The profile lists **every** issued document, acknowledgement, signature, request and upload for the customer, across all their leads, newest first, filterable by type and status. |
| PROF-R-2 | Opening anything from the profile goes through the same permission and audit path as everywhere else; the profile is a view, not a second store. |
| PROF-R-3 | A section the user may not see (e.g. uploaded ID without `documents.view_customer_files`) shows a 403 state, not an empty list. |

---

## 10. Customer links (security)

| ID | Rule |
|---|---|
| LINK-R-1 | A link token is **32 random bytes** (256 bits) from `SecureRandom`, base64url-encoded; it is not derived from any id. |
| LINK-R-2 | Only the **SHA-256 hash** of the token is stored. A database leak does not yield working links. The token is shown to staff once (to copy) and placed in the email; it is never logged or audited. |
| LINK-R-3 | A link opens **exactly one** issued document or one document request, in one dealership. It grants nothing else and creates no session or account (`ADR-120`). |
| LINK-R-4 | A link **expires** (template setting; default 14 days, IDD default 14 days) and is **revoked** when re-sent, cancelled or used up (an upload request link stays usable until every item is accepted or the request is cancelled). |
| LINK-R-5 | Public endpoints live under `/api/v1/public/**`, are **rate-limited per IP and per token**, return the same *not valid* response for unknown, expired and revoked tokens, and keep CSRF on (`AGENTS.md` §6.7). |
| LINK-R-6 | Public pages send `Referrer-Policy: no-referrer`, `Cache-Control: no-store`, `X-Robots-Tag: noindex` and are excluded from analytics. |
| LINK-R-7 | The customer's IP is taken from the reverse proxy's forwarded header (`server.forward-headers-strategy: framework`, Caddy in front); a client-supplied header past the proxy is ignored. |
| LINK-R-8 | Each open, acknowledgement, signature and upload through a link writes an audit event with the link id (never the token) and the IP. |

---

## 11. Permissions

| Capability | Exists? | Used for |
|---|---|---|
| `documents.read_templates` | Yes | See templates and issued documents |
| `documents.manage_templates` | Yes | Edit templates (Settings) |
| `documents.generate` | Yes (Sales Executive has it) | Send IDD, issue documents, send template messages, create document requests, cancel |
| `documents.acknowledge` | Yes | Record a wet-signed upload (`SIG-R-6`) |
| `crm.move_lead` | Yes | Change finance application status on a lead the user may work |
| `documents.view_customer_files` | **Yes**, added 2026-12-17 (`V22_28`, `ADR-124` approved by the client) | List and open uploaded identity documents |
| `documents.verify` | **Yes**, added 2026-12-17 (`V22_28`, `ADR-124`) | Accept, reject or re-classify uploaded documents |

Grants as built (`SECURITY_DESIGN` §4.3): `SYSTEM_ADMIN`, `SALES_MANAGER`, `SALES_CONTROLLER`, `FINANCE_OFFICER` both;
`SALES_EXECUTIVE` `documents.view_customer_files` only, and only for customers on leads assigned to them (`OD-CDOC-4`
default, enforced in the service; another customer's file is a 404). A Receptionist holds neither: the profile shows
the uploads section with a "no permission" notice, not an empty list (`PROF-R-3`).

---

## 12. Delivery plan

Each phase ends with a browser demonstration and a guide in `docs/demos/` (`AGENTS.md` §8b).

| Phase | Delivers | Depends on | Demonstrable as |
|---|---|---|---|
| **0 — Specification** | This file; FR/US/AC/TST; ERD §6c; API §2.7a; ADR-120..124 | — | Documents (this commit) |
| **1 — Template catalogue** — **Tested and demonstrated 2026-12-17** (`V22_25`; `DocumentTemplateTest` 7, `TemplateEngineTest` 6, `StarterCatalogueTest` 1; `e2e/documents.spec.ts`; [guide](../../demos/DOCUMENTS-PHASE-1-TEMPLATES-GUIDE.md)) | Tables, renderer, typed fields, versioning; Settings → Document templates (list, edit, version history, live preview with staff fields and *Required fields completed*); the ten brief templates plus the *Document link email* that carries a document link | — | Admin edits *Finance Approved*, sees the preview change, sees version 2 |
| **2 — IDD and finance gate** — **Implemented and tested (automated) 2026-12-17** (`V22_26`, `V22_27`; `CustomerDocumentTest` 8; `e2e/documents-idd.spec.ts` and `documents-sign.spec.ts` pass; [guide](../../demos/DOCUMENTS-PHASE-2-IDD-GUIDE.md); as-built notes §12.1) | Send IDD from the lead (email / copy link / WhatsApp click-to-chat), public IDD page, print, acknowledge with consent, evidence, status on lead and profile, finance application tracker with the gate, finance messages from templates | Phase 1 | Salesperson sends IDD to a Mailpit address, opens it as the customer, acknowledges; finance status unlocks |
| **3 — Issued documents and signing** — **Implemented and tested (automated) 2026-12-17** (`IssuedDocumentTest` 4; `e2e/documents-uploads.spec.ts`; [guide](../../demos/DOCUMENTS-PHASE-3-4-GUIDE.md); §12.2) | Issue any `DOCUMENT` template, status lifecycle, expiry job, profile Documents area (signing itself is built, §12.1) | Phase 2 (`ADR-123` chosen: in-house) | Reservation confirmation sent, signed on a phone, Signed on the profile |
| **4 — Requests and uploads** — **Implemented and tested (automated) 2026-12-17** (`V22_28`, `V22_29`; `CustomerUploadTest` 5, `PermissionMatrixTest`; `e2e/documents-uploads.spec.ts`; §12.2) | `FileStorage` (local volume; S3-compatible by env), document requests, public upload page, review/accept/reject, audited viewing | Phase 2 (`ADR-124` approved) | Customer uploads a licence photo; staff accept; profile shows Verified |

### 12.1 Phase 2 as built (2026-12-17)

| Area | As built | Differs from the specification because |
|---|---|---|
| Code home of the finance tracker | The tables are those of ERD §6c; the code lives in the **documents** module (`FinanceApplicationService`), reached from CRM through `crm.api.LeadDocumentsPort` | `FIN-R-5` places it in CRM, but CRM would then need `documents.api` while documents already needs `crm.api` — a module cycle (`AGENTS.md` §5.4). The finance module still **adopts** the rows. |
| CRM hook | `LeadDocumentsPort`: lead and customer as the member may see them (a salesperson only their own, 404 otherwise), an email queued on the **lead's conversation** (sent from the salesperson's address after commit, `ADR-085`), a customer-activity note | The lead's conversation already records delivery `SENT`/`FAILED`; a second sender would split the record. |
| Link in stored copies | The lead conversation and `document_deliveries` keep the email with **`[secure link]`** in place of the URL | `LINK-R-2`: the token is a credential and is never stored. |
| Lead card endpoint | `EP-DOC-027 GET /crm/leads/{publicId}/documents` | One read for the card; `EP-DOC-018` stays for the finance part alone. |
| IDD validity | 90 days, a constant (`OD-CDOC-1` default) | Per-dealership configuration waits for the answer to `OD-CDOC-1`. |
| Expiry | Evaluated on read (`SENT`/`VIEWED` past the link's expiry read as `EXPIRED`; an expired link is refused) | The daily job of `DST-R-2` comes with Phase 3. |
| Notification | The salesperson sees **IDD Acknowledged** on the lead card and a note in the lead's conversation | A My Day entry (`IDD-R-12`) is not built yet. |
| Acknowledge or sign | The IDD follows its template: *Customer acknowledges* shows the consent box and **I Acknowledge and Authorise**; *Customer signs* shows typed name, a signature box, the consent box and *I agree to sign this document electronically*, then **Sign and Authorise**. Either counts as the credit-check consent and opens the finance gate; the lead shows *Acknowledged* or *Signed* | Client 2026-12-17: "enable both … whichever admin sets for IDD system will work accordingly". Signing (`EP-DOC-022`, `SIG-R-1..5`) was brought forward from Phase 3 for this; issuing the other documents stays in Phase 3. |
| `{{dealership.phone}}` | Empty: no dealership phone is stored anywhere yet | `OD-CDOC-9`. |
| WhatsApp | *Open in WhatsApp* opens click-to-chat on the salesperson's device with the message and link; recorded as `WHATSAPP_CLICK`, never as delivered | `IDD-R-4`: no WhatsApp API is connected. |
| Rate limits | Per address 120 and per link 60 views (10 acknowledgements) in 10 minutes, through the existing `RateLimitService` | `LINK-R-5`. |

### 12.2 Phases 3 and 4 as built (2026-12-17)

| Area | As built | Differs from the specification because |
|---|---|---|
| Issuing | *Issue a document* on the lead card lists every usable `DOCUMENT` template (not the IDD, which has its own panel); a template with an unavailable reason is listed with it (the final invoice: `OD-002`). Fields are completed as for messages; *Email it*, *Get a link to copy*, *Open in WhatsApp*. `EP-DOC-017` | — |
| References | `RES-`, `DEP-`, `COL-`, `INV-` and six digits; any other template uses its code cut to 20 characters | `generated_documents.reference` is 30 characters. |
| Vehicle fields | `{{vehicle.description}}` is the lead's first vehicle (year, make, model, variant); `{{vehicle.registration}}` its registration | Empty when the lead has no stock vehicle attached. |
| Send again | *Email it again* and *New link* on an outstanding document (sent, opened, expired) issue a new link and revoke the old one; a completed or cancelled document is refused | `DST-R-3`. |
| Staff copy | *Open* shows the frozen text exactly as the customer saw it, with the evidence and the drawn signature (`EP-DOC-028`) | New endpoint; the repository list alone did not carry the text. |
| Expiry | `DocumentExpiryJob` runs daily at 02:10 London time (`cargem.documents.expiry-cron`) and marks overdue `SENT`/`VIEWED` documents `EXPIRED`; reads still evaluate it too | `DST-R-2`. |
| Profile document centre | Tabs: *Finance and consent*, *Issued documents* (type and status filters, *Open*), *Signed receipts*, *Uploaded documents* (requests, files, review), *Communication history*. Reservations and deposits show a placeholder | §9. *By vehicle* waits for issued documents to carry their vehicle (they carry the lead); reservations wait for the reservation screens. |
| File store | `platform.api.FileStorage`, local volume under `UPLOAD_ROOT` (two folder levels from a random 48-hex key); type by magic bytes (JPEG, PNG, PDF); images decoded and written again so EXIF and GPS are dropped; images over 60 million pixels refused; a rolled-back upload deletes its file | `ADR-031`: the S3-compatible implementation waits for hosting (`OD-009`). |
| Upload page | `/u/:token`, one button per requested item that opens the phone's camera or files; the customer sees *Needed*, *Received, thank you*, *Accepted* or *Please send it again* with the reason, never the internal note or review steps. Link valid 14 days | `/d/` is the document page; a separate path keeps the two links apart. |
| Review | Opening a file by someone with `documents.verify` moves it to `UNDER_REVIEW`; *Accept* and *Reject* are refused before that. Rejection reopens the item on the same link. A request completes when every item is accepted or cancelled | `UPL-R-5..7`. A salesperson's opening is audited but does not start the review. |
| Lead note | Each upload adds *The customer uploaded Driving licence (front). It is waiting to be checked.* to the lead's conversation | No My Day entry yet. |
| Retention | Nothing is deleted automatically | `OD-CDOC-5` is open. |
| Signed PDF and sender (added 2026-12-18, client 13:47) | When the customer signs or acknowledges, a PDF of the document with the evidence (typed name, signature, who sent it and when, opened, IP, device, fingerprint, consent) is made and kept with the customer (`ADR-130`). *Download signed PDF* on the lead's IDD card, the document copy and the customer's Issued documents and Signed receipts tabs (`EP-DOC-032`). The evidence on screen also shows *Sent by* and *Sent* | The client asked for the sender and a downloadable signed copy kept on the customer profile. A failed email is not counted as the send. |
| Board markers (added 2026-12-18, client 12:38) | Each lead board card shows a small *IDD* marker once the IDD is sent and a *Finance* marker once an application has started: green when signed, acknowledged or approved; amber while sent, opened or in progress; red when expired or declined. Hovering shows the state and date. One request for the whole board (`EP-DOC-031`) | The client asked for status at a glance on the board. Not sent / not started shows nothing, to keep cards small. |

---

## 13. Open questions

| ID | Question | Default until answered | Owner |
|---|---|---|---|
| OD-CDOC-1 | How long is an acknowledged IDD valid for a finance application? | 90 days, configurable | Client |
| OD-CDOC-2 | The legal wording of the IDD and its consent sentence | Seeded DRAFT, marked *replace before use* | Client (compliance) |
| OD-CDOC-3 | Finance application statuses — is *Submitted* or *Referred* needed? | Five statuses of §5 | Client |
| OD-CDOC-4 | May a Sales Executive open a customer's uploaded ID, or only managers? | **Answered 2026-12-17: yes, view only, for leads they can see** | Client |
| OD-CDOC-5 | Retention period for identity documents and signed records | Keep; no automatic deletion | Client + accountant |
| OD-CDOC-6 | In-house simple e-signature or a third-party provider (`ADR-123`) | **Answered 2026-12-17: in-house** | Client |
| OD-CDOC-7 | Production file store: disk on the VPS (backed up) or S3-compatible object storage (`ADR-031`) | Local volume until hosting (`OD-009`) | Client |
| OD-CDOC-8 | Should a customer receive the IDD again automatically when its wording changes? | No — only new sends use the new version | Client |
| OD-CDOC-9 | Which telephone number should documents and emails show as the dealership's (`{{dealership.phone}}`)? None is stored today | Add one per dealership (or per site) in settings; until then the placeholder is empty | Client |

---

## 14. What this replaces

| Previously | Now |
|---|---|
| IDD emailed as an attachment from the legacy *Email IDD* button | A link to a server-held, versioned IDD with recorded consent |
| Finance started on the salesperson's word that the customer agreed | Refused by the API until the IDD is acknowledged |
| Receipts and licences scattered in inboxes and WhatsApp | Filed on the customer profile with status and audit |
| Email wording fixed in code | Templates edited by an administrator, versioned, previewed |

**No existing capability is removed.** The legacy *Email IDD* action is replaced by *Send Initial Document
Disclosure*, which does more; the record of what changed is in `PARITY_MATRIX`.
