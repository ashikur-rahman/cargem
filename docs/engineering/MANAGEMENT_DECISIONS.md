# Management Decisions — 2026-12-11

> **Status:** authoritative register for the written management answers supplied on 2026-12-11.
> **Owner:** Product / Programme.
> **ID convention:** `MD-01…MD-15` (`MD-08`–`MD-10` added 2026-12-14, `MD-11`–`MD-14` 2026-12-15, `MD-15` 2026-12-17). The brief labelled these `BD-01…BD-07`; the repository already uses
> `BD-001…BD-010` for reservation decisions, so the `MD-` prefix prevents two different `BD-01`/`BD-001`
> meanings. Every row carries its brief reference.
>
> Nothing here changes an earlier decision silently. Supersessions are named. Where the brief did not approve a
> rule, the status is **Open** and it is not implemented.

---

## MD-01 — Multi-dealership tenancy and isolation

| | |
|---|---|
| **Brief ref** | `BD-01` |
| **Status** | **APPROVED 2026-12-11** |
| **Management decision** | A dealership is a **separate business tenant**. One dealership may have **multiple sites**. Customer profiles are visible across the sites of the same dealership and **never** across dealerships. Cross-dealership visibility requires an explicit system-administrator grant. |
| **Rationale** | Written management answer; replaces the earlier "universal customer across branches" discussion for this scope. |
| **Impacted modules** | `platform`, `identity`, `crm`, `inventory`, `sales`, `procurement`, `audit`, every tenant-scoped module |
| **Impacted requirements** | `FR-TEN-001`, `FR-TEN-002`; `FR-CRM-057` extended |
| **Impacted stories** | `US-TEN-001`, `US-TEN-002` |
| **Impacted ADRs** | `ADR-045` (tenant + RLS), `ADR-046` (platform → tenant → site), `ADR-051` (support access) |
| **Implementation implications** | `dealerships` and `sites` tables; `dealership_id` on every business table; `site_id` on operational records only; RLS keyed on `dealership_id`; principal carries dealership and sites; cross-dealership grants are explicit and audited. |
| **Dependencies** | Tenancy migration series `V20–V23`; Docker/PostgreSQL available to verify; `OD-TEN-1` closed. |
| **Acceptance criteria** | Tenant A cannot read or write tenant B's rows through any endpoint; a customer in site 1 is visible in site 2 of the same tenant; RLS refuses a query without a dealership context; cross-dealership access only with an active grant and an audit event. |
| **Open questions** | None on the model. The migration rollback plan is reviewed before `V20` runs on a real database. |
| **Supersedes** | The earlier "one universal customer profile across branches" proposal, for cross-dealership scope. Same-dealership sharing stands (`MD-05`). |

## MD-02 — Controller role

| | |
|---|---|
| **Brief ref** | `BD-02` |
| **Status** | **APPROVED 2026-12-11** |
| **Management decision** | Controller and Sales Manager remain **separate** roles. A Controller may: view all sales teams; assign and reassign leads; manage salespeople (team membership and profile fields only); view cross-team performance; access customer records outside their own team **within the dealership**. A Controller **cannot** enter cash payments. |
| **Rationale** | Written management answer; supersedes the earlier statement that only Sales Managers reassign leads, and supersedes `Q-072` (performance-only cross-team visibility). |
| **Impacted modules** | `identity`, `crm`, `reporting` |
| **Impacted requirements** | `FR-UAM-001`, `FR-CRM-006/007` extended, `FR-CRM-064` superseded |
| **Impacted stories** | `US-UAM-001`, `US-CRM-004` extended, `US-CRM-038` revised |
| **Impacted ADRs** | `ADR-042` (runtime grants), `ADR-078` (role-derived teams) |
| **Implementation implications** | Seed role `CONTROLLER`; grants listed in `SECURITY_DESIGN`; new capability `users.manage_salespeople` (team membership/profile only); assignment and reassignment audited; no cash capability. |
| **Dependencies** | Permission-catalogue change (security approval); `Q-072` closed by this decision. |
| **Acceptance criteria** | Controller can view all teams in the dealership, read customers outside their team, assign/reassign, manage team membership; cannot create users, change roles, or enter cash; every privileged action is audited. |
| **Open questions** | Exact profile fields a Controller may edit (name, phone, email, team) — default to contact and team fields only. |
| **Supersedes** | `Q-072`; the earlier transcript statement that only Sales Managers reassign. |

## MD-03 — Receptionist role

| | |
|---|---|
| **Brief ref** | `BD-03` |
| **Status** | **APPROVED 2026-12-11** |
| **Management decision** | A Receptionist may create **walk-in customer profiles**, schedule and reschedule **viewing appointments**, and view authorised **customer contact history**. They may **not** create or assign leads, and gain no deal, invoice, payment or deletion rights. |
| **Rationale** | Written management answer; matches `Q-071`'s proposed scope, now approved. |
| **Impacted modules** | `identity`, `crm`, booking, `audit` |
| **Impacted requirements** | `FR-CRM-061/062` (walk-in), new `FR-CRM-073` (appointment scheduling) |
| **Impacted stories** | `US-CRM-037` extended, new `US-CRM-049` (id corrected 2026-12-28; this entry first said `US-CRM-047`) |
| **Impacted ADRs** | `ADR-042`, `ADR-052` (viewing vs reservation) |
| **Implementation implications** | Seed role `RECEPTIONIST`; grants `customers.view`, `customers.manage`, `crm.book_appointment`, `dashboard.view`; appointment changes audited; customer history scoped to the dealership. |
| **Dependencies** | Booking module (`M-BOOKING`, `MS-R3`) for scheduling; until then the appointment permission is seeded and the screen is blocked, not faked. |
| **Acceptance criteria** | Receptionist creates a walk-in with source `WALK_IN`; cannot create/assign a lead (403); can schedule/reschedule a viewing; each change is audited; cannot see another dealership. |
| **Open questions** | Does "customer contact history" include communication bodies, or only contact details and dates? Default: contact details and event dates, not message contents. |
| **Supersedes** | `Q-071` open status. |

## MD-04 — Sales Assistant Manager is the Controller

| | |
|---|---|
| **Brief ref** | `BD-04` |
| **Status** | **APPROVED 2026-12-11** |
| **Management decision** | Sales Assistant Manager is **not** a separate business role. `CONTROLLER` is canonical. |
| **Rationale** | Written management answer; the legacy FileMaker set exists but the new system has no such role row. |
| **Impacted modules** | `identity`, documentation |
| **Impacted requirements** | `FR-UAM-001` |
| **Impacted stories** | `US-UAM-001` |
| **Impacted ADRs** | `ADR-042` |
| **Implementation implications** | No role row to rename and no data migration. Update the legacy mapping, permission matrix and import mapping so future data lands on `CONTROLLER`. Historical audit and user records are never rewritten. |
| **Dependencies** | None. |
| **Acceptance criteria** | *(2026-12-15: renamed `SALES_CONTROLLER`, Sales Controller, `ADR-101`.)* `CONTROLLER` exists; no `SALES_ASSISTANT_MANAGER` role is seeded; legacy references map to Controller. |
| **Open questions** | None. |
| **Supersedes** | Any earlier mapping that treated Sales Assistant Manager as distinct. |

## MD-05 — Customer sharing within a dealership

| | |
|---|---|
| **Brief ref** | `BD-05` |
| **Status** | **APPROVED 2026-12-11** |
| **Management decision** | Customer profiles are **shared across salespeople within the same dealership**, across its sites. Sharing a customer does **not** share lead ownership. A salesperson cannot take or reassign another's lead; Sales Manager and Controller can. Customer editing, conversation access and financial actions have their own permissions. |
| **Rationale** | Written management answer; closes the earlier customer-visibility question. |
| **Impacted modules** | `crm`, `identity`, `audit` |
| **Impacted requirements** | `FR-CRM-057` extended, `FR-CRM-006/007`, `FR-CRM-074` |
| **Impacted stories** | `US-CRM-033`, `US-CRM-004`, new `US-CRM-048` |
| **Impacted ADRs** | `ADR-045`, `ADR-056` (customer identity) |
| **Implementation implications** | `customers.view` already granted to sales; lead visibility stays ownership-scoped by `crm.assign_lead`; add tests for "read customer, cannot touch lead"; assignment writes actor, previous/new owner, reason. |
| **Dependencies** | Tenancy (`MD-01`) for the dealership boundary. |
| **Acceptance criteria** | A can read B's customer in the same dealership; A cannot reassign B's lead (403); Manager/Controller can; cross-dealership read is refused; assignment history is complete. |
| **Open questions** | None. |
| **Supersedes** | The unresolved customer-visibility question. |

## MD-06 — Manual and automatic lead assignment

| | |
|---|---|
| **Brief ref** | `BD-06` |
| **Status** | **APPROVED 2026-12-11** (manual + setting); algorithm **answered 2026-12-14 16:33** (`Q-077`), details answered 16:41 (`Q-081`) |
| **Management decision** | Both modes are supported. An administrator enables or disables automatic routing in system settings. When disabled, authorised managers assign manually. Sales Manager **and** Controller keep assignment authority. Automatic routing must respect dealership and user eligibility, and be auditable. |
| **Rationale** | Written management answer; `ADR-053` and `Q-077` cover the algorithm, which is not approved. |
| **Impacted modules** | `crm`, `platform` (settings) |
| **Impacted requirements** | New `FR-CRM-074` (mode), existing `FR-CRM-005` (routing) |
| **Impacted stories** | New `US-CRM-050` (id corrected 2026-12-28; this entry first said `US-CRM-049`), existing `US-CRM-003/045` |
| **Impacted ADRs** | `ADR-053` (weighted routing), `ADR-042` |
| **Implementation implications** | **Built 2026-12-16 (`ADR-103`)**, per dealership in `crm_assignment_settings` rather than the global `system_settings` (a global switch would affect every tenant). Originally: `lead_assignment_mode` in `system_settings` (MANUAL default). Manual path is independent of the algorithm. Automatic dispatcher is written only after `Q-077` is answered. |
| **Dependencies** | None remaining for the rule. Eligibility reads role, rota (working today) and holidays, so the dispatcher depends on HR rota and holiday data, **which do not exist in the new system yet** (checked 2026-12-14: no rota or holiday table or code). Automatic assignment cannot honour "working today, not on holiday" until they do. **Interim, user 2026-12-15 09:12:** no rota or HR work now; a placeholder "eligible for leads" flag, **true by default for everyone**, stands in for "working today and not on holiday" until HR exists. The sales-role and open-lead cap checks still apply. |
| **Acceptance criteria** | Admin toggles the mode; manual assignment works with the mode off; auto mode refuses to run without an approved algorithm and logs why; no assignment crosses a dealership. |
| **Open questions** | `Q-077` answered 16:33: weight orders the queue (not frequency); equal weights round-robin across the sales team; when nobody is eligible the leads wait and the dispatcher re-checks every 10 minutes until a manager stops automatic assignment. `Q-081` answered 16:41: eligible = sales role, working today, not on holiday, under a configurable open-lead cap (default 15); exactly equal weights; stopped by the existing on/off setting. |
| **Supersedes** | The reading that only Sales Managers assign manually. |

## MD-07 — 48-hour lead review

| | |
|---|---|
| **Brief ref** | `BD-07` |
| **Status** | **APPROVED 2026-12-17** (management meeting brief §9.3) and **built** as `ADR-118`. Until then: OPEN — not approved, not built |
| **Management decision** | No written approval was supplied. The discussed rule: no reservation or deposit within 48 hours → management notified, no automatic reassignment. |
| **Rationale** | The brief says not to implement it without approval. `FR-CRM-054` and `ADR-084` already provide configurable follow-up nudges and stage SLAs, which are the approved mechanisms. |
| **Impacted modules** | `crm`, `notification` |
| **Impacted requirements** | None until approved |
| **Impacted stories** | None until approved |
| **Impacted ADRs** | `ADR-084` (SLA), `ADR-066` (reminders) |
| **Implementation implications** | None. If approved, implement as a configurable rule on the existing nudge/SLA engine, not a second timer. |
| **Dependencies** | Management confirmation of interval, inactivity definition and recipients. |
| **Acceptance criteria** | To be written on approval. |
| **Open questions** | **Answered 2026-12-28 10:33:** the 48 hours count **business hours**, and an **email** goes out as well as the in-app notice. Not built: `ADR-118` still counts clock hours and sends no email. Remaining: what a business hour is (`C-6`). **Settled 2026-12-29 09:49:** "No business hours it clock 48 hours". The email is built and off until one server is chosen to send it (`ADR-150`). |
| **Supersedes** | Nothing. |

## MD-08 — Platform authority is separate from dealership authority

| | |
|---|---|
| **Brief ref** | Tenancy design review `TQ-19` (2026-12-14) |
| **Status** | **APPROVED 2026-12-14** (user, 13:13) |
| **Management decision** | Cargem is both the first dealership and the owner of the CARGEM platform; these responsibilities are separated. Platform-level powers are assigned **only to explicitly designated individuals** through **separate platform permissions**, independent of dealership RBAC, and are **never** granted automatically to a dealership Admin or any other dealership role. Each dealership's Admin manages only their own dealership and sites. Support access is explicitly granted by an authorised platform administrator, limited to one dealership and an approved scope, requires a reason and an expiry, is revocable, records who granted it and when and who used it and their actions, is fully audited, and never provides silent or unrestricted impersonation. |
| **Rationale** | Written user approval of the platform-authority recommendation. |
| **Impacted modules** | `identity`, `authz`, `platform`, `audit`, every tenant-scoped module (RLS) |
| **Impacted requirements** | `FR-TEN-001`, `FR-TEN-002` |
| **Impacted stories** | `US-TEN-001`, `US-TEN-002` |
| **Impacted ADRs** | `ADR-051` (support access — issuer becomes a platform permission), `ADR-094` (proposed separate assignment model), `ADR-042` (runtime grants stay dealership-only) |
| **Implementation implications** | Proposed namespace, subject to the final permission review: `platform.dealership.create`, `platform.dealership.manage`, `platform.support_access.grant`, `platform.support_access.revoke`, `platform.settings.manage`, `platform.admin.manage`; plus `platform.support_access.use` and `platform.audit.view`, approved 13:19 (`TQ-22`). First platform administrators (`TQ-20`, 13:19): Gulam Rabbani (System Administrator, username `gulam`) and Ashikur Rahman (System Architect, username `ashikur`), assigned at first start-up from a setting, never in a migration. Design: [TENANCY_DESIGN_REVIEW_2026-12-14](./TENANCY_DESIGN_REVIEW_2026-12-14.md) §11. |
| **Dependencies** | Final approval of the tenancy design (`V20–V23`); the two administrators' usernames (`TQ-20a`) |
| **Acceptance criteria** | A dealership `SYSTEM_ADMIN` is refused every platform endpoint; no dealership role can carry a platform permission; a platform permission gives no access to dealership business data; support access works only through an active, reasoned, expiring, audited grant. |
| **Open questions** | `TQ-20a`, `TQ-21`, `TQ-23…TQ-26` in the design review §9. |
| **Supersedes** | `MD-01`'s "explicit system-administrator grant" wording: the issuer is a holder of `platform.support_access.grant`, not a dealership system administrator. Closes `OD-TEN-2` (Cargem operates the platform). |

## MD-09 — Tenancy design approved; V20 authorised

| | |
|---|---|
| **Brief ref** | Final management approval, 2026-12-14 13:43 |
| **Status** | **APPROVED 2026-12-14** — V20 implemented (`0629271`); the user authorised V21 at 14:22 ("start v21"), read as acceptance of V20; V21 implemented (`80e2b6b`). **V22 approved 15:08** ("And yes I approveV22") as described to the user — dealership fields become required, records are kept within their own dealership, and roles are checked per dealership, which changes how permissions work. V22 and V22_1 implemented (this session; `ADR-096`). V23 (row-level security) needs separate approval |
| **Management decision** | [TENANCY_DESIGN_REVIEW_2026-12-14](./TENANCY_DESIGN_REVIEW_2026-12-14.md) revision 6 is approved: one dealership per user; multiple sites per dealership; dealership-level roles; separate site access; Rainham as Cargem's default site; four initial sites (Rainham, Beckton, Canning Town, Thames); customers shared across a dealership's sites; separate platform permission assignments; Gulam Rabbani and Ashikur Rahman as initial platform administrators; temporary, read-only, audited support access; fresh TOTP for sensitive platform grants; separate database owner and application roles for RLS. The §9.3 recommendations are approved with three mandatory corrections: (1) site access never restricts lead visibility; (2) global role definitions are protected from dealership administrators, and dealership-specific roles need a separate design; (3) support access uses a fixed, explicit endpoint-and-field allow list with no wildcard, excluding cost/profit data, exports and writes. |
| **Rationale** | Written user approval. |
| **Impacted modules** | `identity`, `authz`, `platform`, `audit`, `crm` |
| **Impacted requirements** | `FR-TEN-001`, `FR-TEN-002` |
| **Impacted stories** | `US-TEN-001`, `US-TEN-002` |
| **Impacted ADRs** | `ADR-045`, `ADR-046`, `ADR-051`, `ADR-094` (accepted); `ADR-048` per-site roles superseded in part by `TQ-2` |
| **Implementation implications** | V20 only: the seven tables, seeds and existing-user memberships, plus tests. No change to user roles, authentication, the principal or service authorisation. No yard-area mapping. No platform API or bootstrap in the migration; the bootstrap is a separate one-time mechanism that waits for the two usernames. |
| **Dependencies** | The yard-area mapping (`TQ-5`, answered 15:08) and the administrators' usernames (`TQ-20a`, answered 14:22), both from the user. The platform bootstrap that uses the usernames was **approved and built 16:00** (`BOOTSTRAP_PLATFORM_ADMINS`, `PlatformBootstrapService`) |
| **Acceptance criteria** | The V20 validation list in the approval: clean and V19_1 upgrades, four Cargem sites, Rainham default, membership constraints, site-access relationships, platform/dealership separation, no unintended platform authority, existing data intact, regressions run. |
| **Open questions** | `TQ-5` answered 15:08: Rainham — Forecourt; Beckton — Prep Site B; Canning Town — Prep Site A; Thames — Storage Site (placed by `V22_1`). `TQ-5a` answered 16:00: the four `V12` placeholder areas are retired (`V22_2`, inactive, rows kept). `TQ-20a` answered 14:22: usernames `gulam` and `ashikur` |
| **Supersedes** | Nothing beyond the review's own question rows. |

## MD-10 — User activity is logged, efficiently, for administrators

| | |
|---|---|
| **Brief ref** | User instruction, 2026-12-14 14:22 |
| **Status** | **APPROVED 2026-12-14 — storage only.** Capture points and functionality to be supplied by the user |
| **Management decision** | "All user activity needs to be logged in a very efficient manner, and the admin can see the user activity … it should not make the system slow. I will add the trigger point or the functionality when it needs to be added … for now, just add a table if needed." |
| **Rationale** | Written user instruction. |
| **Impacted modules** | `audit` (or a new `activity` concern within it — to be decided with capture), `identity` |
| **Impacted requirements** | None yet |
| **Impacted stories** | None yet |
| **Impacted ADRs** | `ADR-095` |
| **Implementation implications** | `V21_1` creates `user_activity_log` (partitioned, no FKs, three indexes). No capture code, endpoint or permission yet. |
| **Dependencies** | The user's list of activities to capture; a viewing permission; partition maintenance; a retention period (`client_ip` is personal data) |
| **Acceptance criteria** | To be written when capture is specified. Storage: table exists, partitioned, empty, cheap to insert into. |
| **Open questions** | Which activities; who may view them; retention period. |
| **Supersedes** | Nothing. |

---

## MD-11 — Accepting an invitation does not activate dealership access

| | |
|---|---|
| **Brief ref** | User answer to pre-merge question F1, 2026-12-15 10:06 |
| **Status** | **APPROVED 2026-12-15. Implemented and tested 2026-12-15** (`V22_4`, `PendingMembershipTest`); activation is the existing status command, shown as "Activate access" |
| **Management decision** | "Accepting an invitation does not automatically activate dealership access. It should move the account to a pending state until an authorised Admin activates it." |
| **Rationale** | Explicit administrator control over dealership membership. |
| **Impacted modules** | `identity` (`PasswordService` invitation acceptance, membership administration) |
| **Impacted ADRs** | Supersedes the V22 interim rule in `ADR-096` / tenancy review §0.7 that a membership follows its account |
| **Implementation implications** | New membership state `PENDING`, added to `ck_dm_status` by a new additive migration. Accepting an invitation leaves the membership `PENDING`. An authorised administrator activates it (audited). A `PENDING` member cannot sign in to the dealership: they get the same `NO_ACTIVE_MEMBERSHIP` refusal path, recorded in audit only. |
| **Acceptance criteria** | An invited user who accepts cannot reach any dealership endpoint until activated. Activation is audited with the actor. Only an administrator of the same dealership can activate. Covered by a security test and an isolation test. |
| **Open questions** | Which capability authorises activation (proposed: the existing `users.manage`). |
| **Supersedes** | The V22 interim "membership follows its account" rule, for invitations only. |

---

## MD-12 — Shared role definitions are protected now, including for Cargem

| | |
|---|---|
| **Brief ref** | User answer to F3, 2026-12-15 10:06; completes `TQ-8` |
| **Status** | **APPROVED 2026-12-15. Implemented and tested 2026-12-15** with its amendment (`V22_3`, `RoleDefinitionProtectionTest`) |
| **Management decision** | "Protect shared/global role definitions immediately, including for Cargem. Do not give every holder of `platform.admin.manage` unrestricted role-editing powers. If platform-level role editing is required, define a separate permission and audit it." |
| **Implementation implications** | All roles are global today: `roles` has no `dealership_id`. Creating, editing the permissions of, or deleting a role through the application is therefore **refused for everyone**, with no exception for `platform.admin.manage`. `roles.manage` keeps assigning roles to users within one's own dealership. Role definitions change only through a reviewed migration until a separate, audited platform permission is approved. **No new permission code is seeded** without that approval. |
| **Consequence to note** | Cargem administrators can no longer create custom roles in the app. |
| **Acceptance criteria** | Role create, edit and delete return 403 for every user, including a `SYSTEM_ADMIN` holding `platform.admin.manage`. Role assignment is unchanged. Permission matrix regenerated. |
| **Open questions** | Whether a dealership-owned custom role, or a platform role-editing permission, is wanted later. |
| **Supersedes** | Nothing. Enforces `TQ-8`. |
| **Amendment 2026-12-15 10:13** | User: "Allow these two user to edit or delete a role in the app" (`ashikur`, `rabbani`). Per the user's own condition, this is a **separate, audited platform permission**, `platform.roles.manage`: edit a shared role's permissions or delete it, never the frozen `SYSTEM_ADMIN` role. It is **not** implied by `platform.admin.manage`. Held by `ashikur` and `rabbani` only, assigned by the audited bootstrap. Everyone else, Cargem administrators included, stays refused. **Creating** a role was not asked for and stays refused. Requires: an additive migration seeding the code; the session loading platform permissions; a role-change audit event. |

---

## MD-13 — Initial administrators: accounts confirmed separately from platform authority

| | |
|---|---|
| **Brief ref** | User answer to F2, 2026-12-15 10:06; `MD-08` |
| **Status** | **APPROVED 2026-12-15 10:13.** Accounts not created yet (milestone task M1-1) |
| **Accounts** | `ashikur`, ashikur.rahman@cargem.co.uk, dealership roles System Admin and Sales Manager. `rabbani` (Gulam Rabbani), gulam.rabbani@cargem.co.uk, dealership roles System Admin and Sales Manager. Both in the Cargem dealership. |
| **Management decision** | Gulam Rabbani (System Administrator) and Ashikur Rahman (System Architect) both receive `platform.admin.manage` through the audited bootstrap (TQ-20). Their **dealership roles are not inferred** from those titles. Exact usernames, email addresses and dealership roles are confirmed before the accounts are created. |
| **Implementation implications** | `BOOTSTRAP_PLATFORM_ADMINS=ashikur,rabbani` (the username is `rabbani`, not `gulam` as earlier examples assumed). The bootstrap assigns `platform.admin.manage` and, after the `MD-12` amendment, `platform.roles.manage`. |
| **Supersedes** | Nothing. |

---

## MD-14 — CRM lead data model for milestone M1

| | |
|---|---|
| **Brief ref** | User answer to F4, 2026-12-15 10:06; user instruction 09:36 |
| **Status** | **APPROVED 2026-12-15. Implemented and tested 2026-12-15** (`V22_5`, `V22_6`, `V22_7`, `LeadCaptureService`, `LeadCaptureTest`). "Goes to review": an ambiguous lead is created with no customer and `customerMatch = AMBIGUOUS`, shown on the lead screen; a dedicated review queue is not built yet |
| **Management decision** | A lead may exist without a customer record. The lead stores the initial first name and vehicle registration as intake information. A separate source-history table records each lead source and its history. Safeguards: a lead remains an independent enquiry even when linked to an existing customer; source history is never overwritten when a lead is updated; a registration is a captured value, not proof that the vehicle exists in inventory; customer matching never merges uncertain matches automatically; the original lead information is preserved for audit and troubleshooting. |
| **Impacted rules** | `INT-R-44…48`, `LEAD-R-26…30`; existing `LEAD-R-11` (new lead per enquiry), `LEAD-R-12` (no merge on ambiguity), `INT-R-21` (original message preserved), `INT-R-31` (first source kept) |
| **Impacted tables** | `leads` (nullable `customer_id`, intake first name and registration), `lead_source_touches` (append-only), `lead_vehicles` (confirmed link only) |
| **Acceptance criteria** | Tests prove each safeguard: a contact-less lead is created; a matched lead is a new lead; an ambiguous match goes to review; updating a lead leaves its source rows and intake values unchanged; an unknown registration creates no vehicle and no `lead_vehicles` row. |
| **Supersedes** | Amends `LEAD-R-9` (every lead has a customer). |

---

## MD-15 — Management meeting 2026-12-17: invoicing by customer, vehicle-based site routing

| | |
|---|---|
| **Brief ref** | Management meeting brief 2026-12-17 §9.6 and §9.8 |
| **Status** | **RECORDED — not built.** Both depend on modules that do not exist yet |
| **Management decision** | (§9.6) Invoices belong to the **customer profile**, not only to a vehicle record, preserving the customer → vehicle → deal → invoice → payment chain; **cash payment entry is limited to Sales Managers** (Controllers already may not enter cash, `MD-02`). (§9.8) The **vehicle's inventory site decides which site handles an enquiry** about it; when a vehicle is advertised or made live without a final destination, the user must choose its site. |
| **Impacted modules** | `finance`, `sales` (invoices, payments); `inventory` (publication), `crm` (lead site at capture) |
| **Dependencies** | Invoicing waits on `OD-002` (VAT/invoicing boundary) and the finance module; routing waits on the inventory module and publication (`OD-004`). Prepared: `leads.site_id` exists and is set at capture in one place (`LeadCaptureService`, `Enquiry.siteId`), and `vehicles.current_site_id` exists (`V21`), so routing is a change to how that one value is chosen once a lead links to stock. |
| **Acceptance criteria** | To be written with the finance and inventory milestones. |
| **Open questions** | Which site an enquiry goes to when the vehicle is in transit between sites; whether an existing lead moves site when its vehicle is transferred. |

---

## MD-16 — A lead needs a recorded deposit before Won

| | |
|---|---|
| **Brief ref** | User, 2026-12-28 10:08 |
| **Status** | **RECORDED 2026-12-28; settled and built 2026-12-29** (`ADR-148`) |
| **Management decision** | "No without deposit sales person can not move the lead to won. he need to add deposit amount before moving the lead to won stage." |
| **Today** | `LeadService.moveStage` accepts any lead into `WON`; there is no deposit amount on a lead, only the £99 reservation read from a reservation email (`ADR-136`). **Since 2026-12-28 (`ADR-145`)** a move into Reserved / Deposit records an amount and how it was paid; Won still asks for nothing. |
| **Impacted modules** | `crm` (stage move, board, lead page), later payments |
| **Acceptance criteria** | A move to `WON` by any route (drag, arrow, lead page, API) is refused with a clear message while no deposit amount is recorded; the amount, who recorded it and when are kept and audited. |
| **Open questions** | None. `C-1` and `C-2` were answered 2026-12-29 09:49. |
| **Supersedes** | The code review question "may a lead go straight to Won". |

---

## MD-17 — Finance approval is marked by the salesperson

| | |
|---|---|
| **Brief ref** | User, 2026-12-28 10:08 |
| **Status** | **CONFIRMED 2026-12-28. Matches what is built** (`EP-DOC-019`, `crm.move_lead`) |
| **Management decision** | "Sales person talk with the finance companies and when they got approval they mark the lead for finance approved manually." |
| **Implementation implications** | None. The status records the finance company's answer; Cargem does not approve finance itself. No separate approver. Every change stays attributed (`FIN-R-2`). |
| **Supersedes** | The code review question "who may approve finance". |

---

## MD-18 — Lead temperature: worked out from activity, with manual marking kept

| | |
|---|---|
| **Brief ref** | User, 2026-12-28 10:08; answers `Q-055` |
| **Status** | **RECORDED 2026-12-28; thresholds approved ("Yes thats good") and built 2026-12-29** (`ADR-149`) |
| **Management decision** | The system should work out hot, warm and cold from the lead's activity if it can, and a person can still mark it by hand. The user asked for suggested parameters. |
| **Proposed: Hot** | Any one of: a live reservation or deposit; a viewing, test drive or handover booked in the next 7 days; the customer arrived in the last 3 days; a finance application in progress or approved; two or more enquiries from the customer in the last 7 days. |
| **Proposed: Cold** | Not Hot, nothing booked, and either no contact from the customer for 14 days or three outgoing attempts in a row with no answer. |
| **Proposed: Warm** | Everything else. Every new lead starts Warm. |
| **Proposed: manual marking** | A manual mark wins for 7 days or until the person chooses *Back to automatic*. Actor and time are kept, and Hot to Cold by hand needs a reason (`CRM-R-99`). The card says why, for example "Hot: test drive tomorrow". All numbers are settings. |
| **Limits** | Never set from the AI score or a provider's intent score (`CRM-R-41`, `ADR-088` stand). "No contact from the customer" and "no answer" need customer replies and calls to be recorded on the lead, which is not built. |
| **Open questions** | None. Customers' replies by email are still not seen, so emails without a reply are not counted as attempts; unanswered calls are. |
| **Supersedes** | `CRM-R-41` and `FR-CRM-031` where they say only a person sets temperature. |

---

## MD-19 — Lead emails held for review: who clears them, and automatic clearing

| | |
|---|---|
| **Brief ref** | User, 2026-12-28 10:33; answers `Q-068` |
| **Status** | **RECORDED 2026-12-28; confirmed and built 2026-12-29** (`ADR-150`) |
| **Management decision** | Sales Manager, Sales Controller or System Admin can clear them. "if they are not cleared, the system must have the ability to clear them for past 7 days on review emails from the system." |
| **Reading taken** | An email still waiting **7 days after it arrived** is cleared by the system. `C-5` below asks the user to confirm this. |
| **Implementation implications** | Clearing moves the email out of the review list as deleting does today (`IGNORED`); the stored original stays (`INT-R-21`). An automatic clear is marked as done by the system. |
| **Acceptance criteria** | A person's clear and the system's clear are told apart; nothing younger than 7 days is cleared automatically; a cleared email can still be found. |
| **Open questions** | How long the stored originals are kept (`Q-067`). |

---

## MD-20 — Viewings: their own record and report, and a gap counted in hours

| | |
|---|---|
| **Brief ref** | User, 2026-12-28 10:33; answers `Q-058` and `Q-074` |
| **Status** | **RECORDED 2026-12-28. The 48-hour gap is built 2026-12-29** as a warning (`ADR-150`); the viewing report is not built |
| **Management decision** | A viewing needs its own record and report. The two-day viewing gap is counted in hours: 48 hours, configurable (`FR-CRM-065`). |
| **Today** | The Schedule books meetings, test drives, follow-up calls, handovers and tasks (`ADR-137`). There is no viewing type and no viewing report. **Since 2026-12-28 (`ADR-145`)** a viewing is booked as **Test Drive / Viewing** when a lead moves into Viewing; still no report. The same car booked at an overlapping time gives a warning (`ACT-R-18`). |
| **Implementation implications** | Extend the existing Schedule and Diary with a viewing; do not start a second diary (`AGENTS.md` §1a). |
| **Open questions** | None. `C-4` was answered 2026-12-29 09:49. |

---

## MD-21 — Stripe is the source of truth for payment and refund status

| | |
|---|---|
| **Brief ref** | User, 2026-12-28 10:33; answers `Q-004` |
| **Status** | **RECORDED 2026-12-28 — not built.** The user asked for the decision only, no development |
| **Management decision** | "Stripe should be the source of truth for payment and refund status. CARGEM should update its local status using Stripe responses/webhooks. A refund must only be marked Succeeded/Refunded when Stripe confirms success; pending and failed refunds must remain distinguishable." |
| **Eligibility, unchanged** | Only the £99 is refundable; the £401 is not (`BD-004`, answered 2026-12-11). `Q-004` asked which status was current: the 2026-12-11 answer is. |
| **Impacted requirements** | Confirms `FR-CRM-037`, `FR-PAY-016`; `FR-CRM-040` stands: a payment not taken through Stripe is never refunded through Stripe |
| **Acceptance criteria** | Pending, succeeded and failed refunds are separate statuses; no person can mark a Stripe refund succeeded; a repeated webhook changes nothing twice. |
| **Open questions** | `C-2` below: cash, card machine and bank transfer never reach Stripe. |

---

## MD-22 — V23 row-level security approved; System Admin across dealerships

| | |
|---|---|
| **Brief ref** | User, 2026-12-28 10:33 |
| **Status** | **V23 APPROVED 2026-12-28 — not started** (no development asked for). The cross-dealership part is **RECORDED and conflicts with `MD-08`**; see `C-3` |
| **Management decision** | "Yes i approved Database-level separation between dealerships (V23), but System admin should have the ability to roaming around all the dealership." |
| **Why it cannot be built as written yet** | System Administrator is a dealership role: each dealership has its own. `MD-08` (13:13 on 2026-12-14), `MD-01` and `ADR-051` say no dealership role ever reaches another dealership: only named platform administrators do, through a grant with a reason and an expiry. Read literally, the new sentence would let another dealer's administrator open Cargem's customers. |
| **Recommended reading** | The two named platform administrators (`ashikur`, `rabbani`) may move between dealerships; every other System Administrator stays in their own. Each move is audited. |
| **Dependencies** | The separate database owner and application roles (`TQ-7`, `TENANCY_DESIGN_REVIEW` §6.1), and `C-3`. The V23 policies must know who may cross before they are written. |
| **Open questions** | `C-3` was answered 2026-12-29 09:49: only the two named platform administrators, every move logged. Whether a reason is asked each time is settled when it is built. |

---

## MD-23 — Screen decisions: forms, CARGUR, New Lead cards, and alerts in the bell

| | |
|---|---|
| **Brief ref** | User, 2026-12-28 10:33; closes HANDOFF 2026-12-24 item 6 |
| **Status** | **RECORDED 2026-12-28.** CARGUR and the closed New Lead cards are as built; the form width and the bell are **not built** |
| **Forms** | Yes: long form pages (Invite user and others) get a limited width. Other pages keep the full width. |
| **Board** | Yes: CARGURUS stays **CARGUR** on board cards, and New Lead cards start collapsed. |
| **Bell** | Yes: customer-arrived, lead-assigned and quiet-source alerts move into the bell. |
| **Consequence to note** | An arrival shows today as a banner on every page (`ACT-R-17`, `ACT-R-20`). In the bell it is easier to miss while a customer is waiting, so the bell should count it at once and list it first. |
| **Supersedes** | `OD-ACT-6` and `ADR-138` where they say the arrival is a banner, once built. |

---

## Conflicts found on 2026-12-28

These came out of checking the 2026-12-28 answers against earlier decisions. Nothing is built on them until answered.

| # | Conflict | Recommendation | Status |
|---|---|---|---|
| `C-1` | `MD-16` asks for a deposit before Won. `ADR-081` has two amounts: £99 to reserve and a further £401 as the deposit. | The £99 alone is not enough; the £401 (or any larger amount) counts. | **ANSWERED 2026-12-29 09:49** (user): "no, it needs the further £401 or more" (`ADR-148`) |
| `C-2` | `MD-16` has the salesperson type the deposit. `MD-21` makes Stripe the truth, and `MD-15` lets only Sales Managers enter cash. | Stripe payments fill in by themselves. The salesperson may type a bank or card-machine deposit with its reference. Cash stays with the Sales Manager. | **ANSWERED 2026-12-29 09:49** (user): "cash count towards Won but sales manager need to enter it" (`ADR-148`). Bank, card and Stripe-link payments are typed by whoever moves the lead (`ADR-145`). How a typed amount meets a Stripe payment is settled when Stripe is connected (`MD-21`) |
| `C-3` | `MD-22` lets a System Admin move between all dealerships. `MD-08`, `MD-01` and `ADR-051` forbid it for a dealership role. | Only the two named platform administrators, every move logged. | **ANSWERED 2026-12-29 09:49** (user): the two named platform administrators, "with every move logged". Recorded only; it belongs with V23 |
| `C-4` | A viewing never blocks another customer's viewing (`BOOK-R-1`, `ADR-052`), but `FR-CRM-065` wants a minimum gap, now 48 hours. | Warn, do not refuse; measure between the two viewings' start times for the same car. | **ANSWERED 2026-12-29 09:49** (user): "Warn" (`ADR-150`) |
| `C-5` | `MD-19`: "clear them for past 7 days" can mean older than 7 days, or everything from the last 7 days. | Older than 7 days. | **ANSWERED 2026-12-29 09:49** (user): "Yes" (`ADR-150`) |
| `C-6` | `MD-07` now counts business hours, but no opening hours are stored. 48 business hours is about 5 to 6 working days if only opening hours count, or 2 working days if whole days count. | 2 working days, skipping the days the dealership is closed. | **ANSWERED 2026-12-29 09:49** (user): "No business hours it clock 48 hours" (`ADR-150`) |

## Conflict register

| Conflict | Resolution |
|---|---|
| Universal customer profile vs dealership-level data | **Resolved:** separate per dealership; shared across sites within one dealership (`MD-01`, `MD-05`). |
| Controller vs Sales Manager reassignment | **Resolved:** both may assign/reassign; roles remain distinct (`MD-02`, `MD-06`). |
| `Q-072` performance-only cross-team visibility | **Superseded** by `MD-02`: customer records outside the team, inside the dealership. |
| Sales Assistant Manager as a role | **Resolved:** `CONTROLLER` is canonical; no separate role (`MD-04`). |
| 48-hour rule | **Resolved 2026-12-17:** approved in the management meeting brief; flag and notify, never reassign (`MD-07`, `ADR-118`). The 48 hours are clock hours (2026-12-29, `C-6`); the email is built (`ADR-150`). |
| Cross-dealership support access | **Resolved:** explicit, time-boxed, audited grant by a designated **platform** administrator; never a default (`MD-01`, refined by `MD-08`). |
| Cargem as dealership vs platform owner | **Resolved:** separate platform permissions for designated individuals; no dealership role implies them (`MD-08`). |
| Missing permission codes | **Open engineering defect:** `crm.customer.manage`, `crm.view_lead_all`, `invoice.create` are referenced but absent; fix the requirements and seed together. |
