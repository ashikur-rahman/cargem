# 2026-12-24 — The Cargem look and the phone layout

**Owner:** Claude (UI thread), on the user's request of 12:26 and approval of 12:41. **Branch:** `ui-redesign`, on top of
`crm-fixes-24dec` (`da5ea2c`). Not pushed or merged: that waits for the user's word.

## Goal

A cleaner look after the user's Apple design file, and a phone version that feels like an app, with every existing
function kept (*"i want all the functionality works but i like your proposed design, for both mobile and desktop"*).

## Decisions

`ADR-141`. Only the front end changes. Where the preview left something out, the existing function stays: the show and
hide arrow on board cards (New Lead cards still start closed), **Opens as** on the Leads page, the **Customer arrived**
alert, the Diary's Day and Week views and filters, the collapsible menu, dark mode, and every card on the lead page.

## What differs for a user

- On a phone, cards move with **Move stage**, not by dragging; dragging stays on a computer.
- On a phone the menu is five tabs. **More** lists the rest, from the same permission-filtered list as the sidebar
  (`navigation.ts`), so no page can be in one and missing in the other.
- The Diary opens on the day on a phone; Week is one tap away.
- A board card whose stage is late or nearly late says "Stage overdue" or "Stage due soon" in words, not only in colour.

## Checks

- Types, lint, build and `doc-lint` clean; unit tests 54/54.
- Browser tests, old and new version side by side on separate databases: the same 31 of 37 passed on both. Of the other 6:
  three needed test data or the right address (`crm`, `documents-uploads`, `board-order`) and pass on the new version once
  they have it; two (`auth`, `meeting-review`) look for wording removed on 22 Dec, and every other step in them passes;
  one (`lead-flow`) ends on an accessibility finding in Previous enquiries that the old version has too.
- New `phone.spec.ts` 2/2 at 390 px: add, move and lose a lead; every menu page fits the screen with no axe finding.
- axe on every menu page, a lead and a customer page at 390 px and 1440 px, light and dark: no finding.
- Not checked: a real iPhone or Android phone, and Apple's system font. The tests ran in Chromium on Linux, which uses Inter.

## Client feedback, 14:32: the lead board

Square, narrow cards and Mark lost only on the lead (ADR-141, amended). Decided here: the picture's round icon stands for
the next follow-up, as it does in the product the picture comes from, and doubles as the show and hide button; the phone
board keeps its round cards, because the user called the phone view good, but loses Mark lost too. Checked again: every
browser test that opens the board or marks a lead lost (`crm`, `reservation`, `lead-dates`, `board-order`,
`assignment-notice`, `sales-exec`, `phone`) passes; axe on the board, both sizes, no finding.

## Left for later

- Adding Cargem to a home screen needs the https address (dmsonline.co.uk); on the office network's plain http address a
  phone can add only a bookmark.
- Administration tables scroll sideways inside their card on a phone.
