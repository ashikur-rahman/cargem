# Session 2026-12-31 — No email holds up the others or gets lost, refused changes are audited, newer libraries

> **Goal:** the last three findings of the morning's code review and the library update, as the user chose on 31 December at 14:48: *"7 to 9 and
> the library update"*. On a branch of its own, on 8089 first, pushed only at their yes.
> **Status:** built and tested on the branch `review-7-9-31dec`, on 8089 since 16:10, then moved onto WhatsApp Intake (`e1e0927`) and tested with it.
> The user said at 16:48 that it goes live today.

## 1. Requested

The review is a private report and not in the repository. Its findings 1 to 6 went live at midday (`2026-12-31-review-fixes.md`). This is the
rest of the nine, and the update of the libraries that the review of 23 December had asked for.

## 2. Changed

| | What happens now | Where it is decided |
|---|---|---|
| 7 | Every email is read in one pass and within limits far above any real email, so that none can hold up the others | `ADR-167`, `INT-R-52` |
| 8 | An attempt that the rules for accounts refuse stays in the audit log, with the outcome `DENIED`. The refusal used to undo the row about it too | `ADR-169` |
| 9 | An email that cannot be stored, or that Microsoft cannot hand over, waits and is tried again at every check while the others go on. After three tries that count it is put aside for a person. Email intake says so | `ADR-168`, `INT-R-53` |
| | Spring Boot 3.5.16 instead of 3.5.0, with newer versions of Tomcat, Jackson, the PostgreSQL driver, Log4j, Commons Lang and Bouncy Castle | `ADR-166` |

**Found on the way and closed with them:** an email that Microsoft could not hand over stopped the reader at every check; a download that broke
off halfway had no time limit; the mail library took very long over emails put together unlike any real one.

## 3. Decided while building, for the user to correct

- Three tries before an email is put aside, and a try counts only when the same check stored another email. During a long fault of the database
  nothing is given up.
- Three failures in a row end a check.
- The limits for an email: 256 KB of headers, 500,000 lines, 5,000 lines that begin a part. One beyond them is on Email intake as *Not a readable
  email*, with its original.
- An answer of Microsoft's that breaks off halfway ends after two minutes.
- The sender is not checked before an email is read: a forwarded copy is recognised by what it quotes.

## 4. Tested

- **All 625 server tests, 249 page tests and 55 browser tests pass** on this version together with WhatsApp Intake, with the type check, ESLint, the
  page build and the code style. `main` has 614 and 246 without it; the new ones are in `EmailReadingTimeTest`, `MailboxReaderTest`,
  `GraphMailboxTest`, `EscalationTest`, `RoleDefinitionProtectionTest` and `EmailIntakePage.test.tsx`.
- **Emails are read as before.** The samples in the tests and 100,981 copies of them with random damage were read by the version before and by
  this one. 20 differ, all of them copies in which the damage had cut a link in two.
- **The change of version, there and back, on one database** (`d7890a9`, this one, `d7890a9` again): people who were signed in stay signed in,
  a password set before works in it, one set in it works after going back, and neither log has a warning or an error.
- **Known weaknesses in the libraries**, counted with the public OSV database: 106 with 3.5.0, 37 with 3.5.16 alone, 9 with this branch. The 9 are
  in Spring itself, in functions Cargem does not use, and are corrected only in Spring Boot 4.

Everything ran on private copies with made-up data.

**On the PC, port 8089, since 16:10** (at the user's yes, on top of `cb4931e`): the numbers of leads, customers and payments are the same as before, and
the log has no error. The first check of the real mailbox found two emails: one was stored, the other was there already; none waits. **Not
tried there:** signing in and working with it.

## 5. Open

- **Spring Boot 4.** Free corrections of Spring itself come only there now. It is a change of its own, with new main versions of Spring
  Security, Hibernate and Jackson.
- A request that the permission check at its address refuses at once is answered with `403` and is not in the audit log, as before.
- Emails that the version before passed without storing them cannot be listed: nothing was written down about them except a line in the server's log.

## 6. Next step

On the live server after the update: the log names Spring Boot `v3.5.16`, has no error, and the line of the mailbox reader has nothing after
`waiting`. Way back: `cargemctl rollback`; the database stays as it is.
