---
name: Feature request
about: A new feature or enhancement, traceable to an approved requirement
title: ""
labels: feature
assignees: ""
---

## Business objective

<!-- What business problem does this solve, in one or two sentences? -->

## Requirement traceability

| Field | Value |
|---|---|
| Requirement ID | `FR-___-___` |
| ADR / business decision | `ADR-___` / `BD-___` |
| Module | |
| Milestone | |

<!-- No requirement ID means this is not ready to build. Create or amend the requirement first. -->

## Expected behaviour

<!-- What should happen. Describe observable behaviour, not implementation. -->

## Acceptance criteria

<!-- Copy the AC-US-… lines, or write Given/When/Then here. These become the test cases. -->

- [ ] 
- [ ] 

## Scope

**In scope:**

**Out of scope:**

## Permission and security

| Question | Answer |
|---|---|
| Capabilities required | `module.action` |
| Field gating affected? | |
| Tenant / site scope | |
| Audit event emitted | |

## Impact

| Area | Detail |
|---|---|
| Database | New tables / columns / migration? |
| API | New or changed endpoints |
| Frontend | New or changed screens |
| Tests | Which test IDs |

## Dependencies and blockers

<!-- Open decisions that must be answered first, e.g. BD-012, OD-PAY-1. -->

## Design reference

- [ ] `DESIGN_REFERENCE.md` read
- [ ] `DESIGN_CONFLICTS.md` checked — no unresolved conflict affects this screen
- [ ] Accessibility requirements noted (loading / empty / error / 403 states, keyboard, colour-not-alone)

## Definition of Done

- [ ] Backend authorisation on every protected endpoint
- [ ] Frontend reflects backend permissions; hiding is not the only control
- [ ] Audit event for any sensitive action
- [ ] Migration added, never edited
- [ ] Unit, integration and permission-matrix tests pass
- [ ] Acceptance criteria satisfied and evidenced
- [ ] Documentation updated; `doc-lint` passes
- [ ] No disabled security control, no commented-out code

## Priority

<!-- Critical / High / Medium / Low, with the reason. -->
