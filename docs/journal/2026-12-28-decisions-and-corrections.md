# 2026-12-28 — Decisions recorded, contradictions corrected

**Instruction (user, 10:33):** add the decision answers, do not start any development for them, look for other conflicts,
and correct the contradictions to the way the system works.

## Done

- Answers of 10:08 and 10:33 recorded as `MD-16…MD-23` and in `MD-07`; `Q-004`, `Q-055`, `Q-058`, `Q-068`, `Q-074`,
  `Q-079` and `OD-013` answered.
- Contradictions corrected. The user confirmed three: controllers see the whole dealership (`MD-02`), a new vehicle joins the
  customer's open lead (`ADR-135`), teams exist (`ADR-110`). Also corrected: `Q-075` counted as answered, the story ids in
  `MD-03` and `MD-06`, the permission count.

## Readings taken

- "Clear them for past 7 days" is read as clearing what is older than 7 days (`C-5`).
- The viewing gap "in hours" is read as 48 hours.
- "System admin should have the ability to roaming around all the dealership" is recorded but not turned into a rule,
  because it conflicts with `MD-08` (`C-3`).

## Not done

- No code, migration or test changed. No requirement or story written yet for the new decisions.
- `Q-038` (follow-up nudges), retention periods, IDD wording, the dealership phone number and the chat decisions are
  still unanswered.

## Checks

- `node scripts/doc-lint.mjs`: all checks passed.

## Files changed

`MANAGEMENT_DECISIONS` (`MD-16…MD-23`, corrections to `MD-03`, `MD-06`, `MD-07`, conflicts `C-1…C-6`), `CLARIFICATION_REGISTER`, `DECISIONS`, `PRODUCT_REQUIREMENTS`, `USER_STORIES`, `M-CRM`, `M-CRM-CONFIG`, `M-CRM-ACTIVITIES`, `M-CRM-ENGAGEMENT`, `M-LEAD-LIFECYCLE`, `M-LEAD-INTAKE-API`, `M-INTEGRATION`, `STAKEHOLDER_REQUIREMENTS_2026-12-09`, `ERD`, `MULTI_TENANCY`, `HANDOFF`, `SESSION_JOURNAL`, `CHANGELOG`, this entry.
