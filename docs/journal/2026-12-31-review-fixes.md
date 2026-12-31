# Session 2026-12-31 — Six fixes after a code review, and the phone search on the board

> **Goal:** put right what the user chose from the morning's code review: *"Fix 1 to 6 and the phone search"* (31 December, 10:26).
> **Status:** on `CRM` and `main` of both remotes since 14:14 (`3cbc679`), at the user's yes. Built on the branch `review-fixes-31dec`, from `main`
> `45739b3` (WhatsApp chats and the faster Leads page); on 8089 since 14:10.

## 1. Requested

The review of the changes since 23 December is a private report and not in the repository. From its nine findings the user chose the first
six, and the phone search on the Leads board. The other findings and the library upgrade were not chosen and are untouched.

## 2. Changed

| | What happens now | Where it is decided |
|---|---|---|
| 1 | Only wrong sign-ins count: 10 in five minutes for one name, 30 a minute from one address. Password resets: 3 an hour for one name, 20 from one address. Five wrong in a row still lock an account for 15 minutes. Behind the tunnel the visitor's address is the one Cloudflare gives. `cargemctl` starts the web server afresh after an update, `rollback` and `apply` | `ADR-164` |
| 2 | An open lead that a manager hid is back on the board when anything new arrives from its customer, a WhatsApp message included; its salesperson has a task in the bell | `ADR-163` |
| 3 | A reservation email about a payment that is on the lead already adds nothing. A Sales Manager or System Admin takes a deposit off with a reason. The pop-up of a stage says when the lead could not be read, and records nothing | `ADR-162` |
| 4 | Closing a message box clears what was typed in it, whichever kind of message it was | `UI_UX_SPECIFICATION` 11.2 |
| 5 | A customer found from a number or email is dropped as soon as that changes; the button waits, *Checking…*, until the new one has been looked up | `UI_UX_SPECIFICATION` 11 |
| 6 | A long reason for hot, warm or cold scrolls in its box without closing the panel | `UI_UX_SPECIFICATION` 11 |
| 7 | On the board `07700 900` finds `+447700900…`, as the Inbox and the Diary already did | `UI_UX_SPECIFICATION` 11 |

## 3. Decided while building, for the user to correct

- Taking a deposit off leaves the lead in its stage, a won one too.
- The emails that reported the same payment go with it. If the customer pays the same amount again afterwards, that email counts as new.
- Two £99 that are on a lead from before are both kept: Cargem cannot tell whether they are one payment.
- What a customer sends through a link brings a hidden lead back when they sign, acknowledge or upload, not when they only open it.
- The task in the bell is due within the hour.

## 4. Tested

- **Server:** all 589 tests pass. New: `SignInLimitsTest`, `HiddenLeadReturnTest`, `DepositRemovalTest`, and cases in `LeadReservationTest` and
  `WhatsAppChatTest`.
- **Page:** all 235 tests, types, code style and the build.
- **Browser:** all 53 tests in the 34 files of `frontend/e2e`, on three fresh databases behind a web server with the tunnel's settings. New: a
  hidden lead that comes back (`assignment-notice`), and more steps in `deposit-correction`, `stage-details`, `schedule`, `lead-workspace` and
  `lead-temperature`.
- **The web server's settings:** on private copies, with and without the tunnel's settings, the audit log shows the address of the visitor.
- **`cargemctl`:** its new step on a small stand-in for Cargem: after an update, `rollback` and `apply` the web server has the new settings. Not
  run on the server itself.
- **An existing database** with made-up data goes from `V22_70` to `V22_73` and keeps every payment.
- **Not tried:** Cloudflare itself, a real reservation email, a real WhatsApp message.

## 5. Open

- `/forgot-password` is linked on the sign-in page, and the emails for a password reset and an invitation link to `/reset-password` and
  `/accept-invitation`, but none of the three pages exists yet: only the server's half does.
- The counts of the sign-in limits are in the server's memory; a restart clears them.
- The older PowerShell scripts for a Windows-only server were not changed; the server uses `cargemctl`.

## 6. Next step

The server has it since about 14:29. Look at its audit log once: it shows each visitor's own address, not the same one for everybody. What the user
did not choose from the review stays open in the private report.
