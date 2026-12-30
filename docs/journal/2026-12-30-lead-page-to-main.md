# 2026-12-30 — The new lead page, the handover deposit and the Cazoo clean-up to `main`

> **Asked (user, 13:24):** *"Great Now merge this branch and we will carry forward with this UI. so 8089 and 8091 looks same. and push all
> the changes to main so my server get the updates and close this as this UI is ok for now."*

## Decisions

- "All the changes" is read as the two branches the user has been trying: `lead-rules-29dec` (8089) and `lead-page-with-deposit-30dec`
  (8091). `vehicle-identity-29dec` stays on its branch (user, 29 December, 16:48).
- No new behaviour. After the join the front end is the one of 8091 (`5e2b237`) and the server the one of 8089 (`f307b65`), file for file.

## Files changed

- Joined by hand, both sides kept: `DECISIONS`, `HANDOFF`, `frontend/e2e/stage-details.spec.ts`. Everything else joined by itself.
- `CHANGELOG`: three entries that the join had doubled are there once. `HANDOFF` section 0: rewritten for one branch.

## Checked

- Server: 159 unit, 253 integration and 118 security tests. Front end: type check, lint, 200 screen tests. `doc-lint`.
- 8089, looked at without changing a lead, 13:33: the tabs, the timeline, the car's lines, **Log a call** and the Handover pop-up.
  8089 and 8091 serve the same files. The server and the database were not restarted. No server errors.
- The browser tests of the joined version ran in the lead page's own session.

## Next step

- The server's one-time clean-up of Cazoo emails already saved (`LEAD_EMAIL_CLEANUP_ENABLED`, see `HANDOFF` section 0).
- What waits for the user is listed in `HANDOFF` section 0.
