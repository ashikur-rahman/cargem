# 2026-12-28 — Colour schemes, dark mode and white registration plates

**Goal.** The user asked for a colour scheme choice and a light and dark switch at the top of the app (16:05, with a
picture of a Theme pill), and for registrations drawn like a white plate with a blue band (16:10, with a picture).

**Inspected.** `tokens.css`, the pre-paint script in `index.html`, the top bar, the More page, `.reg-plate` and every
place that shows a registration, `ADR-072`, `ADR-141`, `SKILL.md` §0 and §3. Classification: dark values and the script
that restores a stored theme existed; no screen could set them, and only one palette was defined.

**Decisions.** `ADR-147`.

**Changed.** Branch `colour-themes`, from `f2d532f`. Frontend only.

- `lib/theme.ts` holds the choice; `ThemeControl` is in the top bar and on More; `theme.css`.
- `tokens.css`: shared light and dark values, then one short block per scheme. Light Teal's values did not change.
- `.reg-plate` is the white plate. The customer page and the My day list, which had plain text, now use it.
  `.inbox-plate` is gone: the only change to `crm.css`.
- The count on a bell has its own text colour, because dark on red failed contrast in dark mode (noted in `HANDOFF`).

**Tested.** Types, lint, build, doc-lint clean; unit tests 147/147, with the contrast rules on all eight combinations.
`e2e/theme.spec` 2/2. axe on a lead, a customer, Diary, Inbox, My day, the board and Sales performance in all eight
combinations at 1440px: no finding, no sideways scrolling. Existing browser tests on a fresh local database: `crm`, `customers`,
`lead-registrations`, `notification-bell`, `phone` and `reports` pass; `lead-flow` ends on the older accessibility finding in
Previous enquiries (`HANDOFF`, 28 December afternoon). The other specs were not run.

**Not checked.** A real phone, and other browsers than Chromium.

## Next step

On 8089 since 16:46, joined with the deposit correction; results in `2026-12-28-deposit-correction.md`. The user tries it there.
Not pushed.
