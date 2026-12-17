# Demo guide: customer documents, Phases 3 and 4

> **Status:** Implemented and tested (automated) 2026-12-17. Browser flow passes in `frontend/e2e/documents-uploads.spec.ts`.
> Not yet demonstrated to the client. Specification: [M-CUSTOMER-DOCUMENTS](../product/modules/M-CUSTOMER-DOCUMENTS.md) §6, §7, §9, §12.2.

What this shows: a reservation confirmation issued from a lead and signed by the customer on their phone; the
document centre on the customer's profile; a driving licence asked for, uploaded by the customer through a link,
and accepted by a manager; and who may see uploaded ID.

## Before you start

- The local app: `http://localhost:8089` (Docker) or `http://localhost:5173` (Vite dev server).
- Mailpit for emails: `http://localhost:8025`.
- Logins (local test users only; create them with `node frontend/e2e/support/seed-e2e-user.mjs` and
  `node frontend/e2e/support/seed-e2e-exec.mjs`):
  - **Sales Manager** `e2e.sales`, password `e2e-crm-password-2026`, authenticator secret
    `ZFAOTWMFDBWZSBY3WIBJXSWGXGNYUVI5`. Has both new permissions (views and verifies uploads).
  - **Sales Executive** `e2e.exec`, same password and secret. Sees uploads only for customers on their own leads;
    cannot accept or reject.
  - Your own administrator login also works and holds everything.
- The same user cannot sign in twice within 30 seconds (the authenticator code is single-use).

## 1. Issue a reservation confirmation (Phase 3)

1. Sign in as the Sales Manager. Open **Leads** and a lead that has an email address.
2. In **Customer documents and finance**, find **Issue a document**. The list shows *Deposit Receipt*, *Vehicle
   Collection Confirmation* and *Vehicle Reservation Confirmation*. Below it: *Final Invoice: Invoices can be issued
   once the invoicing decision (OD-002) is made.*
3. Choose **Vehicle Reservation Confirmation**. Expected: *The customer signs it online (typed name and drawn
   signature)* and two fields, *Reservation fee (£)* and *Reserved until*, with *2 fields still to complete*.
4. Enter `250` and a date. Expected: *Required fields completed*.
5. Press **Get a link to copy**. Expected: *Vehicle reservation confirmation RES-000001 was issued* and the link,
   shown once, ending `/d/` and 43 characters.
   (Or press **Email it**: it goes from your address and appears in Mailpit, with the link.)

## 2. The customer signs it

1. Open the link in a private window or on a phone. Expected: the document with *Reservation fee paid: £250.00* and
   your date, then *Sign this document*.
2. Type a name, draw a signature, tick both boxes, press **Sign and Authorise**. Expected: *Signed* with the
   signature, name, time, reference and fingerprint.
3. Back on the lead, reload. **Documents issued to this customer** shows *Signed*. Press **Open**. Expected: a dialog
   with the text as the customer saw it and *Signed by the customer* with the evidence and the drawn signature.
4. On a document that is still outstanding, **Email it again** or **New link** send a fresh link; the old one then
   shows *This link is no longer valid*.

## 3. The document centre on the profile

1. From the lead, open the customer. The **Documents and consent** section has tabs: *Finance and consent*,
   *Issued documents (n)*, *Signed receipts*, *Uploaded documents*, *Communication history*.
2. **Issued documents**: filter by *Type* and *Status*; **Open** shows the same copy as on the lead.
3. **Signed receipts**: only signed or acknowledged documents.
4. **Communication history**: every email, link and WhatsApp hand-off, newest first, with who sent it.
5. *Finance and consent* notes that reservations and deposits arrive with the reservation screens.

## 4. Ask for a driving licence (Phase 4)

1. On the lead, **Ask the customer for documents**: tick **Driving licence (front)** (and any others), add a note
   if you like, press **Get a link to copy** (or **Email the upload link**). Expected: a link ending `/u/…`, valid
   14 days. **Documents requested** shows *Driving licence (front): Waiting for the customer*.

## 5. The customer uploads it

1. Open the `/u/…` link on a phone or a private window. Expected: *Send your documents*, a greeting with the first
   name, and *Driving licence (front) — Needed* with **Take a photo or choose a file**.
2. Choose a JPEG, PNG or PDF. Expected: *Received, thank you*. A Word file or a renamed web page is refused with
   *Only photos (JPEG or PNG) and PDF files can be uploaded*; a file over 20 MB is refused before it is sent.
3. On the lead's conversation: *The customer uploaded Driving licence (front). It is waiting to be checked.*

## 6. A manager checks it

1. As the Sales Manager, open the customer → **Uploaded documents**. Expected: the file with *Waiting to be
   checked*.
2. Press **Open**. The file downloads (never opens inline). Expected after a moment: *Being checked*, and the
   **Accept** and **Reject** buttons appear.
3. **Accept**. Expected: *Accepted* and *Accepted by … on …*; the request reads *Complete*; the customer's page
   reads *We have everything we asked for*.
4. Or **Reject**: choose a reason (the customer sees it) and an optional note (they do not). The customer's page then
   shows *Please send it again* with the reason, and they can upload a replacement on the same link.
5. Photos are stored without their EXIF or GPS data (proved by `CustomerUploadTest`).

## 7. Who may see uploaded ID

| Who | Sees uploads | Opens a file | Accepts or rejects |
|---|---|---|---|
| System Admin, Sales Manager, Sales Controller, Finance Officer | Yes | Yes | Yes |
| Sales Executive | Only customers on their own leads | Same | No |
| Receptionist and others | The tab says they have no permission | No (403) | No |

Every opening is recorded in the audit trail as `CUSTOMER_FILE_VIEWED`.

## Verify script

The key outcomes are asserted by:

```bash
cd backend && ./gradlew securityTest --tests "com.cargem.documents.*"   # IssuedDocumentTest, CustomerUploadTest
cd frontend && npx playwright test e2e/documents-uploads.spec.ts        # the browser flow above
```

## Known limits

- Nothing is deleted automatically: the retention period for ID documents is open (`OD-CDOC-5`).
- `{{dealership.phone}}` is empty until a dealership phone is stored (`OD-CDOC-9`).
- No My Day entry yet for an upload or a signature; the lead's conversation carries the note.
- Files are on the server's own disk; S3-compatible storage waits for hosting (`OD-009`).
- *By vehicle* on the profile waits until issued documents carry their vehicle.
