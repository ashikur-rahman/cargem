# Milestone M1: CRM foundation (demo gate)

> `AGENTS` §8b, task `M1-13`. **Verified:** 2026-12-16 by `node scripts/verify-m1.mjs` (13/13, below).
> Scope and tasks: `PRE_MERGE_VERIFICATION_2026-12-15` §F. Branch `CRM`.

**Where.** http://localhost:8089 after `docker compose --env-file .env -f docker/compose.yml up -d`.
**Logins.** `admin` (System Admin, your own password and authenticator); `e2e.sales` (Sales Manager, local test account
made by `node frontend/e2e/support/seed-e2e-user.mjs`; its test password and authenticator secret are in that file);
`sales.jordan`, `sales.priya`, `sales.tom` (Sales Executives, temporary passwords in the git-ignored
`.tools/sales-test-accounts.txt`).

## What M1 delivers, and the guide for each part

| Part | Tasks | Step-by-step guide |
|---|---|---|
| CI, invitations, account set-up screens | M1-0, M1-1 | `M1-PHASE-1-GUIDE.md` |
| Role protection, pending membership, lead audit | M1-2, M1-3, M1-3a | `M1-PHASE-2-GUIDE.md` |
| Lead and customer model, matching, customer view, source report view | M1-4 … M1-8 | `M1-PHASE-3-GUIDE.md` |
| Email lead intake (nine formats), detail and retry | M1-9, M1-10 | `M1-PHASE-4-GUIDE.md` |
| Lead board, lead actions, customer page, generated client, accessibility | M1-11, M1-12 | `M1-PHASE-5-GUIDE.md` |
| Corrections after the client's test: filters, communication, editor, My profile, Sales Controller | — | `M1-PHASE-5-CORRECTIONS-GUIDE.md` |
| Microsoft 365 mailbox reader (added after M1 was scoped, `ADR-102`) | — | `docs/engineering/M365_MAILBOX_SETUP.md` |

## Key outcomes, asserted by the verify script

1. The server is up; the lead board refuses a visitor who is not signed in.
2. A wrong authenticator code is refused exactly like a wrong password (`INVALID_CREDENTIALS`).
3. A Sales Manager signs in with password and authenticator.
4. A lead is captured in **New Lead**, linked to a customer, with no cost or margin field in the response.
5. It appears on the board, moves to **Qualified** with the move in its history, and takes a comment.
6. The customer page lists the enquiry. Marking it lost takes it out of the open leads (the script cleans up this way).
7. A Sales Manager cannot see the mailbox status (`integrations.view` only).

```
node scripts/verify-m1.mjs
```

Result 2026-12-16 (morning): **13 passed, 0 failed.** Automated browser evidence: `frontend/e2e/crm.spec.ts` (happy
path with axe on every CRM screen). Backend suites: 245/245 on 2026-12-15 (`--rerun-tasks`).

## Not demonstrated in M1

- Live Microsoft 365 reading: waits on the Exchange permission (setup guide §3).
- Automatic assignment, viewings, reservations, deals: later milestones.
