# Demo guide — Customer documents, Phase 2: IDD consent and the finance gate

**URL:** http://localhost:8089 · **Spec:** [M-CUSTOMER-DOCUMENTS §3, §5, §10, §12.1](../product/modules/M-CUSTOMER-DOCUMENTS.md) ·
**Decisions:** `ADR-120`, `ADR-122` · **Automated checks:** `CustomerDocumentTest` (8),
`e2e/documents-idd.spec.ts` and `e2e/documents-sign.spec.ts` (browser, with accessibility checks) · **Mail:** Mailpit at http://localhost:8025

**Acknowledge or sign:** the IDD follows its template (Administration → Document templates → Initial Document
Disclosure). Steps 4–5 are for **Customer acknowledges**; step 5a is for **Customer signs**. Either one unlocks finance.

| Who | Sees |
|---|---|
| Sales Executive | The **Customer documents and finance** card on their own leads; sends the IDD and messages, moves the finance application. Another salesperson's lead: not found |
| Sales Manager | The same on every lead |
| Anyone with the link | The one document, no login |
| Receptionist | Cannot send (403) |

## Steps and expected outcomes

1. Sign in as a salesperson and open a lead whose customer has an email address. The **Customer documents and
   finance** card shows *Initial Document Disclosure — Not sent* and *Finance application — Not started*,
   "Waiting for the customer to acknowledge the Initial Document Disclosure".
2. Press **Email the IDD**. A note says the link is being emailed from your address; **Sent to the customer**
   lists it. In Mailpit the email comes **from your address** and holds only a link, no attachment. On the lead's
   conversation the same email shows `[secure link]` where the link was: the link itself is never stored.
   (Your profile needs an email address to send.)
3. Or press **Get a link to copy**: the link is shown once, with its expiry. Pressing it again issues a new link and
   the old one stops working. **Open in WhatsApp** opens WhatsApp on your device with the message ready; it is
   recorded as opened in WhatsApp, never as delivered.
4. Open the link in a private window (no login). The page shows the dealership, the reference (`IDD-000…`), the
   disclosure, and the consent sentence with an **unticked** box. **I Acknowledge and Authorise** stays disabled
   until the box is ticked. Back on the lead the IDD now reads *Opened, not acknowledged*.
5. Tick the box and press the button. The page shows **Acknowledged** with the date and time, reference, version
   and the document's fingerprint; **Print or save as PDF** prints it with that block.
5a. If the IDD is set to **Customer signs**: the page asks for *Your full name*, a box to draw the signature in
   (finger, pen or mouse; *Clear the signature*), the consent box and *I agree to sign this document
   electronically*. **Sign and Authorise** stays disabled until all four are done. After signing the page shows
   **Signed** with the signature, name, time, reference, version and fingerprint; the lead shows **Signed** and
   *Show the evidence* includes the typed name and the signature.
6. Back on the lead: **Acknowledged**, valid until 90 days later, "This is not an approval of finance";
   **Show the evidence** lists the time, IP address, device, template version, fingerprint and the consent wording
   shown. The lead's conversation has the note "The customer acknowledged the Initial Document Disclosure…".
7. **Start application** is now available. Press it (optionally with a note such as the lender): *In progress*.
   Press **Lender approved**: *Approved by the lender*, and **Send a message from a template** switches to
   *Finance Approved* with Monthly payment (£), Finance term (months) and APR (%). Fill `122`, `48`, `0.9`:
   **Required fields completed**; **Email it to the customer** sends it.
8. Try the finance buttons on a new lead without an acknowledged IDD: there is no *Start application*; through the
   API the move is refused with `IDD_NOT_ACKNOWLEDGED`.
9. Open the customer's profile: **Documents and consent** shows the IDD state, the document and the finance
   application.
10. Open an old or made-up link: *This link is no longer valid — please contact the dealership*, with no name or
    document shown. **Cancel the IDD** (with a reason) on an outstanding IDD makes its link invalid the same way.

## Not in this phase

Issuing the other documents (reservation, deposit, collection) for signature is Phase 3; document requests and
uploads are Phase 4. The IDD's wording is still marked **DRAFT** (`OD-CDOC-2`), and `{{dealership.phone}}` is
empty until a dealership phone number is stored (`OD-CDOC-9`).
