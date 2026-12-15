# M1 phase 5 corrections (browser test guide)

**What changed after your test (15 Dec, 14:43).** Won leads stay on the board, managers can hide them, the list has
filters, a board card opens anywhere you click, the lead page has the new layout with a Communication panel, and
every user has **My profile** to add their email. Decision record: `ADR-099`.

**Where.** http://localhost:8089. Emails sent from the app land in **Mailpit** at http://localhost:8025; nothing
leaves this computer.

## As admin (or a Sales Manager)

1. **List filters.** Leads (List view). Above the table: **Source**, **Stage**, **Assigned to** (including
   *Unassigned*). Choose one; the table and the "shown" count change, and the choice stays in the address bar.
   **Clear filters** resets them. The newest lead is at the top; a **Received** column shows when it came in.
2. **Board card.** Board view. Click anywhere on a card (not only the name): the lead opens. Dragging and the
   **Move to** list still work.
3. **Won stays.** Move a lead to **Won / Sold** (drag, Move to, or Move stage on the lead). It stays in the Won
   column with a green **Won** badge; won cards cannot be dragged.
4. **Hide or show.** Open a won lead and click **Hide from board**. It disappears from the board and list. In the
   list tick **Show hidden leads** to find it (marked *Hidden*); open it and click **Show on board** to bring it back.
5. **Lead page layout.** Top: **Actions** (move stage, assign, mark lost). Then **Enquiry**. Then **Sources on this
   lead** and **Other enquiries** side by side. Then **History** (narrow) and **Communication** (wide).

## Communication (any salesperson on their own lead, and managers)

6. **Comment.** Type in the comment box, **Add comment**. It appears in the timeline with your name and the time.
7. **My profile first.** Top right, **My profile**. Under *Email address* enter your email and your current password,
   **Save email**. (Without it, **Send email** tells you to add it here.)
8. **Send email.** On a lead whose customer has an email, **Send email**. *From* shows your name and address, *To*
   the customer's. Write a **Subject** and the **Message**, **Send email**. The timeline shows it with **Sent** (or
   **Not sent** and the reason). Open http://localhost:8025 to see the email exactly as the customer would.
8a. **Formatting (added 15:20).** In the Send email box, the toolbar above Message has **B**, *I*, U, • List,
   1. List, Link and Clear formatting (Ctrl+B / Ctrl+I / Ctrl+U work too). Send it: Communication shows it bold or
   in a list, and in Mailpit the email is formatted (with a plain-text version for old mail programs).
9. **SMS / WhatsApp.** **Send SMS** or **Send WhatsApp message** opens the same kind of box with the customer's
   phone. It says plainly that no provider is connected yet: **Record message** saves it on the lead as
   *Recorded*; it is **not sent** to the customer.
10. A lead marked **do not contact** shows no send buttons.

## As a Sales Executive (sales.jordan, sales.priya, sales.tom)

11. Sign in in a private window. **My profile** is in the top bar: add your email there.
12. Leads shows only your own leads, with no filters and no Actions card; you move leads on the board and use
    Communication on your leads.

## Automated evidence (15 Dec 2026)

| Check | Result |
|---|---|
| `./gradlew test integrationTest securityTest build --rerun-tasks` | 229 passed, 0 failed (`LeadConversationTest` 9 new) |
| `npx playwright test e2e/crm.spec.ts` (capture, board, comment, profile email, send email, unassign, win, hide, show hidden, filter; axe on each screen) | 1 passed |
| Mailpit after the browser test | the email arrived from the salesperson's address |

## Not done yet, and why

- **SMS and WhatsApp are not sent**: a provider is a paid account and needs your decision (`OD-INT-7`).
- The email editor does bold, italic, underline, lists and links. Headings, colours, pictures and tables are not
  included (`ADR-100`).
- **Mark lost** is in the Actions card, which now shows only to managers and the Controller, as you described. If a
  Sales Executive should mark their own leads lost, say so and it gets a place in their layout.
