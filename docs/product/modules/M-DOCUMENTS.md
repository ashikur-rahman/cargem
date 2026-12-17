# Module: Document Settings, Templates and e-Signature

> **Owner:** Product & Engineering
> **Canonical artefacts:** the template catalogue, trigger rules, signature policy, generation history
> **Status:** Draft for client review — decisions given 2026-12-06
> **Extended 2026-12-17 by** [M-CUSTOMER-DOCUMENTS](./M-CUSTOMER-DOCUMENTS.md): message templates, typed staff fields, customer links,
> online acknowledgement and signature, customer uploads (`ADR-120…124`). Every rule below still holds.
> **Related:** [M-PAYMENT](./M-PAYMENT.md) · [M-BOOKING](./M-BOOKING.md) · [ERD](../../architecture/ERD.md) · [ADR-065](../../engineering/DECISIONS.md)

---

## 1. What the client decided

Two decisions land here:

> *"Every distance sale requires the same cancellation document."*
>
> *"Documents must be centrally configurable, including whether a customer must sign and return them."*

Today documents are ad-hoc: a PDF is produced and filed. **This module makes documents a configured,
versioned, trackable artefact** — which is what a regulated distance sale actually requires.

| ID | Rule |
|---|---|
| DOC-R-1 | Every document the platform issues is produced from a **template held in Document Settings**, never from code or a hard-coded layout. |
| DOC-R-2 | A template declares its **trigger** — the transaction event that causes it to be generated. |
| DOC-R-3 | A template declares whether the document is **informational** or requires **signature or acknowledgement**, and whether it must be **returned**. |
| DOC-R-4 | A generated document **pins the template version used**; editing a template never alters a document already issued. |
| DOC-R-5 | Generation, send, delivery, acknowledgement and return are each recorded with timestamps. |
| DOC-R-6 | A document is **never marked signed without evidence** — an uploaded return, or a provider acknowledgement. |
| DOC-R-7 | Outstanding signature requirements are visible to authorised staff, and block the transitions that require them. |

## 2. Template definition

| Field | Purpose |
|---|---|
| **Name** | Human label, e.g. "Distance Selling Cancellation Notice" |
| **Description** | What it is for, in a sentence |
| **Category** | `CANCELLATION`, `ORDER_FORM`, `INVOICE`, `AGREEMENT`, `FINANCE`, `TERMS`, `INFORMATION` |
| **Template content** | The body with merge fields |
| **Active** | Whether it may be generated at all |
| **Applicable transaction types** | e.g. distance sale, on-site sale, trade sale, deposit |
| **Applicable conditions** | e.g. customer type, finance present, distance |
| **Trigger rules** | Which event generates it |
| **Must be sent** | Yes/no |
| **Signature required** | Yes/no |
| **Return required** | Yes/no |
| **Informational only** | Yes/no — it neither blocks nor awaits anything |
| **Mandatory or optional** | Whether the transaction may proceed without it |
| **Version history** | Every version retained, with the actor and date |
| **Effective date** | From when a version applies |

| ID | Rule |
|---|---|
| DOC-R-8 | A template's **category** determines how it is presented and which permission governs it, so a cancellation notice cannot be confused with an invoice. |
| DOC-R-9 | `informational only`, `signature required` and `return required` are **independent**; an informational document that also requires acknowledgement is a valid combination. |
| DOC-R-10 | A `mandatory` template whose document has not been generated **blocks the transition that requires it**; an `optional` one does not. |
| DOC-R-11 | Conditions are evaluated against the transaction, not the customer's free text, so the same customer can be distance on one deal and on-site on another. |

**Judgement — `DOC-R-9` is not pedantry.** A finance disclosure is informational in the sense that the
customer need not sign to proceed, yet it must still be **sent and recorded**. Collapsing "informational" into
"no tracking needed" would lose the audit trail on exactly the documents a regulator asks about.

## 3. The distance-selling cancellation document

> **Decision:** every distance sale receives the **same** cancellation document.

| ID | Rule |
|---|---|
| DOC-R-12 | A **distance sale** automatically includes the configured distance-selling cancellation document. |
| DOC-R-13 | An **on-site sale** does not receive it unless another configured rule applies. |
| DOC-R-14 | There is **one** distance-sale document; there are **no** per-channel or per-document variants. |
| DOC-R-15 | Every invoice uses the **common invoice layout**; the distance-sale document is a **conditional attachment**, not a separate invoice layout. |

**`DOC-R-15` is the requirement that keeps this maintainable.** The instruction is explicit: do not keep
separate invoice layouts to achieve different document combinations. One layout, one conditional attachment,
configured in one place. Two layouts would drift, and the drift would be invisible until a sale went wrong.

**What "distance" means** is not defined in the brief. It is a legal definition — generally a sale concluded
without a simultaneous physical presence. Recorded as `BD-013` rather than guessed, because whether a phone
sale with a forecourt collection counts changes which documents every deal needs.

## 4. The deposit order form

| ID | Rule |
|---|---|
| DOC-R-16 | Reaching the **confirmed deposit stage** generates the order form, sends it to the customer's email and records the send. |
| DOC-R-17 | The order form requires signature and return by default; whether it *blocks* the deposit status is `BD-011`. |
| DOC-R-18 | The signed return is stored against the document with the customer, the timestamp and the uploader. |
| DOC-R-19 | A deposit whose order form is outstanding is shown to authorised staff on a worklist. |

## 5. Generation and history

```
trigger event
  → select active templates matching type + conditions
  → render with the current version, pin it
  → store the document (immutable artefact)
  → send, if the template says so
  → record delivery status where the provider reports it
  → await signature/return, if required
  → record acknowledgement, and store the signed file
```

| Entity | Purpose |
|---|---|
| `document_templates` | The template and its current version |
| `document_template_versions` | Immutable versions, with actor and effective date |
| `generated_documents` | One row per issued document: template, **version pinned**, subject, generated at, sent at, delivery status |
| `document_acknowledgements` | Signature or acknowledgement: actor, method, timestamp, stored file |

| ID | Rule |
|---|---|
| DOC-R-20 | Documents live in the existing secure file store, with a `RESTRICTED` visibility default — never served statically (`AGENTS.md` §6.4). |
| DOC-R-21 | A generated document records the transaction it belongs to, so a customer's document pack is retrievable from the deal, the vehicle and the customer. |
| DOC-R-22 | Editing a template creates a **new version**; existing documents keep the version they were issued with. |
| DOC-R-23 | A document that failed to send is visible and retryable; it is never silently dropped. |
| DOC-R-24 | Anonymous or unverifiable acknowledgements are refused — an emailed "yes" is not a signature unless the template says acknowledgement is sufficient. |

## 6. Permissions

`documents.read_templates` · `documents.manage_templates` · `documents.generate` · `documents.send` ·
`documents.acknowledge` · `documents.view_all`

| ID | Rule |
|---|---|
| DOC-R-25 | Editing templates is a **configuration** capability; merely issuing a document is not. |
| DOC-R-26 | Marking a document acknowledged requires its own capability, so a salesperson cannot clear a signature block they did not obtain. |
| DOC-R-27 | Every template change and every acknowledgement is audited with actor and reason. |

## 7. What this replaces

| Previously | Now |
|---|---|
| A "PDF produced and filed" | A configured template, versioned and tracked |
| Distance-sale handling described per scenario | One document, one conditional attachment, one layout |
| Signature assumed | Explicitly configured per template, with evidence required |

**No existing capability is removed.** Documents continue to live in the same secure store; this module is
the catalogue, the trigger rules and the signature evidence layer above it.

## 8. Open questions

| ID | Question | Why it matters |
|---|---|---|
| OD-DOC-1 | Is the "common invoice layout" the existing invoice template, or a new one? | Whether this is a change to what exists |
| OD-DOC-2 | Which provider sends e-signature requests — none is named in the brief | Delivery and evidence — now put to the client as `ADR-123` / `OD-CDOC-6` (2026-12-17) |
| OD-DOC-3 | Are signature requirements captured for **existing** documents, or only new ones? | The brief says extract from current process; someone must |
| OD-DOC-4 | Does the order form need a wet signature, or is an electronic acknowledgement acceptable? | `DOC-R-24` |
| OD-DOC-5 | Which documents does Cargem currently issue, and in which order? | The catalogue must start from reality, not a guess |
