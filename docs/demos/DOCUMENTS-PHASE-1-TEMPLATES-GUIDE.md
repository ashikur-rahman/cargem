# Demo guide — Customer documents, Phase 1: document templates

**URL:** http://localhost:8089 · **Spec:** [M-CUSTOMER-DOCUMENTS §4](../product/modules/M-CUSTOMER-DOCUMENTS.md) ·
**Decision:** `ADR-121` · **Automated checks:** `DocumentTemplateTest` (7), `TemplateEngineTest` (6),
`StarterCatalogueTest` (1).

| Who | Sees |
|---|---|
| System Admin | Administration → **Document templates**; can edit, save new versions, deactivate |
| Sales Manager | The same menu item; everything read-only, preview works |
| Sales Executive | No menu item; the page opens read-only by URL (`documents.read_templates`) |
| Receptionist | 403 |

## Steps and expected outcomes

1. Sign in as a System Admin, open **Document templates**. Two cards: *Customer documents* (IDD, Reservation
   Confirmation, Deposit Receipt, Final Invoice, Collection Confirmation) and *Emails and messages* (Document link
   email, Finance Update, Finance Approved, Finance Declined, Document Request, Follow-up). Final Invoice shows
   **Not available yet** (invoicing waits on `OD-002`).
2. Open **Finance Approved**. The preview shows *Dynamic fields: the salesperson must complete* with Monthly payment
   (£), Finance term (months) and APR (%); the text shows the gaps highlighted and a "3 fields still to complete"
   badge.
3. Type `122`, `48`, `0.9`. The preview reads *Monthly payment: £122.00 · Finance term: 48 months · APR: 0.9%* and
   the badge turns to **Required fields completed**. Type `500` in the term: the field is refused ("The largest
   allowed is 120").
4. Change a sentence of the body, add a change note, press **Save as version 2**. The header now says Version 2;
   **Version history → Show** lists versions 2 and 1, with version 1's original wording intact.
5. Type `{{madeUp}}` into the body and save: refused, naming `{{madeUp}}`.
6. Open **Initial Document Disclosure**: it is a document the customer **acknowledges**, with the consent sentence
   "…I authorise Cargem to carry out a credit check. I understand that this is not an approval of finance." and a
   14-day link. Its wording is marked **DRAFT** until the client supplies the approved text (`OD-CDOC-2`).
7. Sign in as a Sales Manager: the same pages, no edit controls, preview still works.
