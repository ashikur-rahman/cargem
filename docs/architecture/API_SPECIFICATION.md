# Cargem Inventory — API Specification

> **Owner:** API Design
> **Canonical artefacts:** endpoint catalogue (`EP-*`), request/response shapes, error codes, pagination conventions
> **Status:** Approved for build
> **Last updated:** 2026-11-30
> **Related:** [SYSTEM_ARCHITECTURE.md](./SYSTEM_ARCHITECTURE.md) · [ERD.md](./ERD.md) · [SECURITY_DESIGN.md](./SECURITY_DESIGN.md) · [WORKFLOWS.md](../product/WORKFLOWS.md) · [UI_UX_SPECIFICATION.md](./UI_UX_SPECIFICATION.md)

---

## 1. Conventions

| Aspect | Rule |
|---|---|
| Base path | `/api/v1` |
| Media type | Requests and responses `application/json`; errors `application/problem+json`; uploads `multipart/form-data`; downloads stream the stored type |
| Authentication | Session cookie `__Host-cargem-session`; no `Authorization` header |
| CSRF | Every `POST`, `PUT`, `PATCH`, `DELETE` requires header `X-XSRF-TOKEN` matching the `XSRF-TOKEN` cookie |
| Identifiers in URLs | `public_id` UUID for vehicles, suppliers, purchases, customers, reservations, sales, files; numeric id for users, roles, notifications |
| Money | Decimal string with two places, e.g. `"15995.00"`. Never a JSON number |
| Dates | `YYYY-MM-DD`; timestamps ISO-8601 UTC with `Z` |
| Enums | Upper snake case strings, exactly as in ERD and WORKFLOWS |
| Pagination | `?page=0&size=25&sort=createdAt,desc`; `page` 0-based; `size` max 100 (reports use their own cap) |
| Paginated response | `{ "data": [...], "page": 0, "size": 25, "total": 137, "totalPages": 6 }` |
| Sorting | Whitelisted fields per endpoint; `id` appended as a tiebreaker; invalid field → `422 INVALID_SORT_FIELD` |
| Filtering | Query parameters; repeated params for multi-value (`status=PUBLISHED&status=RESERVED`) |
| Idempotency | Natural keys for reference data; `Idempotency-Key` header supported on `POST /sales` and `POST /reservations` |
| Concurrency | `version` in body for `PATCH` and transition commands; mismatch → `412 VERSION_CONFLICT` |
| Validation | Jakarta Validation on request records; field errors returned in `fieldErrors[]` |
| Documentation | springdoc generates OpenAPI 3.1 at `/v3/api-docs` (non-production); the TypeScript client is generated from it in CI |
| Deprecation | `Deprecation` and `Sunset` headers; a deprecated endpoint stays a minimum of one minor release |
| Timeouts | Client default 30 s; exports 120 s |

### 1.1 Problem+json envelope

```json
{
  "type": "https://cargem.local/problems/vehicle-already-sold",
  "title": "Vehicle already sold",
  "status": 409,
  "code": "VEHICLE_ALREADY_SOLD",
  "detail": "Vehicle CGM-2026-000123 has a live sale.",
  "instance": "/api/v1/sales",
  "requestId": "3f9a1e2c-6c1b-4a8f-9f0e-2f4d1c8b7a61",
  "timestamp": "2026-11-30T10:15:30Z",
  "fieldErrors": [{ "field": "salePrice", "message": "must be greater than or equal to 0" }]
}
```

`fieldErrors` is present only on validation failures. `detail` never contains a stack trace, SQL, or another user's data.

### 1.2 Error code registry

| Code | HTTP | Meaning |
|---|---|---|
| `VALIDATION_FAILED` | 422 | One or more fields invalid |
| `MALFORMED_REQUEST` | 400 | Unparseable JSON or wrong media type |
| `UNAUTHENTICATED` | 401 | No session |
| `INVALID_CREDENTIALS` | 401 | Login failed (uniform) |
| `SESSION_EXPIRED` / `SESSION_REVOKED` | 401 | Timeout or authority change |
| `ACCOUNT_LOCKED` | 423 | Too many failures |
| `TOKEN_EXPIRED` / `INVALID_TOKEN` | 400 | Reset/invite token unusable |
| `FORBIDDEN` | 403 | Missing permission |
| `ACCESS_DENIED` | 403 | Action denied by a business security rule (audited) |
| `PRIVILEGE_ESCALATION` | 403 | Grant exceeds actor's own grants |
| `SELF_ROLE_CHANGE_FORBIDDEN` | 403 | Actor editing own roles |
| `SYSTEM_ROLE_IMMUTABLE` | 403 | Editing `SYSTEM_ADMIN` grants |
| `INVALID_CURRENT_PASSWORD` | 403 | Password change with wrong current password |
| `LAST_ADMIN_PROTECTED` | 409 | Would remove the final admin |
| `USER_REQUIRES_ROLE` | 409 | Removing a user's last role |
| `NOT_FOUND` / `VEHICLE_NOT_FOUND` / `FILE_NOT_FOUND` | 404 | Unknown resource |
| `VERSION_CONFLICT` | 412 | Stale `version` |
| `FILE_TOO_LARGE` | 413 | Upload > 20 MB |
| `DUPLICATE_VIN` / `DUPLICATE_REGISTRATION` / `DUPLICATE_INVOICE` / `EMAIL_ALREADY_EXISTS` | 409 | Uniqueness |
| `VEHICLE_ALREADY_SOLD` | 409 | Live sale exists |
| `VEHICLE_ALREADY_RESERVED` | 409 | Active reservation exists |
| `VEHICLE_ALREADY_PURCHASED` | 409 | Purchase line exists |
| `VEHICLE_RESERVED_FOR_OTHER_CUSTOMER` | 409 | Reservation belongs to a different buyer |
| `VEHICLE_NOT_RESERVABLE` / `VEHICLE_NOT_EDITABLE` / `VEHICLE_NOT_PRICED` / `VEHICLE_ARCHIVED` | 409/422 | State restrictions |
| `CANCELLATION_NOT_PERMITTED` / `ARCHIVE_NOT_PERMITTED` / `DELETE_NOT_PERMITTED` | 409 | State restrictions |
| `INVALID_TRANSITION` | 422 | Edge not in the matrix |
| `IDD_NOT_ACKNOWLEDGED` | 422 | A finance application cannot leave *Not started* without an IDD acknowledged or signed inside its validity (`FIN-R-1`, `ADR-122`) |
| `TRANSITION_FORBIDDEN` | 403 | Actor lacks the transition's permission |
| `PUBLICATION_REQUIREMENTS_UNMET` | 422 | Guards P1–P8 failed |
| `PREPARATION_INCOMPLETE` / `INSPECTION_REQUIRED` / `INSPECTION_FAILED` / `ADVISORIES_UNACKNOWLEDGED` | 422 | Lifecycle guards |
| `APPROVAL_REQUIRED` / `SELLING_BELOW_MINIMUM` | 422 | Approval needed |
| `SELF_APPROVAL_FORBIDDEN` | 403 | Creator approving own purchase |
| `UNSUPPORTED_FILE_TYPE` | 400 | Magic bytes not allowed |
| `IMAGE_LIMIT_EXCEEDED` / `DOCUMENT_LIMIT_EXCEEDED` | 422 | Count limits |
| `INVALID_RANGE` / `INVALID_SORT_FIELD` / `MAX_PAGE_SIZE_EXCEEDED` | 422 | Query parameters |
| `PASSWORD_REUSED` / `WEAK_PASSWORD` | 422 | Password policy |
| `RATE_LIMITED` / `EXPORT_CONCURRENCY_LIMIT` | 429 | Throttling |
| `UNKNOWN_PERMISSION` | 422 | Role grant contains an unknown code |
| `INVALID_DELIVERY_DATE` | 422 | Delivery before sale |
| `CHAT_NOT_A_MEMBER` | 403 | A former participant tried to post in a conversation (`EP-CHAT-007`, 2026-12-18) |
| `CHAT_PERSON_UNAVAILABLE` | 422 | The colleague is not an active member holding `chat.use` (`EP-CHAT-003/004/007/011`) |
| `CHAT_LAST_MANAGER` | 422 | Removing this member would leave the group with no manager (`EP-CHAT-012`) |
| `ADDRESS_LOOKUP_UNAVAILABLE` | 503 | Postcode lookup has no key set, or the provider failed or timed out (`ADR-114`); type the address instead |
| `WHATSAPP_UNAVAILABLE` | 503 | Meta did not give the templates (`EP-WA-011`, `ADR-161`); try again in a minute |
| `INTERNAL_ERROR` | 500 | Unexpected; `requestId` only |

## 2. Endpoint catalogue

`EP-*` IDs are canonical and referenced by tests and the traceability matrix.

### 2.1 Authentication (`/auth`)

| EP | Method & path | Purpose | Permission | Request | Success | Errors |
|---|---|---|---|---|---|---|
| EP-AUTH-001 | `POST /auth/login` | Authenticate | public, rate-limited (`SECURITY_DESIGN` §9) | `{identifier, password, totpCode?}` — `identifier` is a username or an email address | `200` `{user, permissions, restriction, expiresAt}` + session cookie | 401 `INVALID_CREDENTIALS` (uniform for every refusal), 429 |
| EP-AUTH-002 | `POST /auth/logout` | End session | authenticated | — | `204` | 401 |
| EP-AUTH-003 | `GET /auth/csrf` | Bootstrap CSRF token | public | — | `200` `{token, headerName}` and sets cookie | — |
| EP-AUTH-004 | `GET /auth/me` | Current identity | authenticated | — | `200` `MeResponse` including `restriction` | 401 |
| EP-AUTH-005 | `POST /auth/forgot-password` | Request reset | public, rate-limited (`SECURITY_DESIGN` §9) | `{identifier}` — username or email | `202` empty (uniform, whether or not an address exists) | 429 |
| EP-AUTH-006 | `POST /auth/reset-password` | Set password with token | public | `{token, newPassword}` | `204` | 400, 422 `PASSWORD_REUSED` |
| EP-AUTH-007 | `POST /auth/change-password` | Change own password | authenticated (permitted from a restricted session) | `{currentPassword, newPassword}` | `204` | 403 `INVALID_CURRENT_PASSWORD`, 422 |
| EP-AUTH-008 | `POST /auth/accept-invitation` | Activate invited account | public | `{token, newPassword}` | `204` | 400, 422 |
| EP-AUTH-009 | `POST /users/{id}/invitation` | (Re)send invitation | `users.manage` | — | `202` | 404, 409 |
| EP-AUTH-010 | `POST /users/{id}/password-reset` | Send reset to a user | `users.manage` | — | `202` | 404, 422 `EMAIL_REQUIRED` |
| EP-AUTH-011 | `POST /auth/totp/enrol` | Start second-factor enrolment | authenticated (permitted from a restricted session) | — | `200` `{secret, otpauthUri}` — **returned once** | 409 `TOTP_ALREADY_ENROLLED` |
| EP-AUTH-012 | `POST /auth/totp/confirm` | Confirm enrolment with a code | authenticated (permitted from a restricted session) | `{code}` | `204`; invalidates all sessions | 401 `INVALID_TOTP` |
| EP-AUTH-013 | `POST /auth/users/{id}/temporary-password` | Issue a temporary credential | `users.manage` | `{reason?}` | `200` `{temporaryPassword, expiresAt}` — **returned once** | 404 |
| EP-AUTH-014 | `POST /auth/users/{id}/totp-reset` | Reset a user's second factor | `users.manage` | `{reason?}` | `204` (idempotent) | 404 |
| EP-AUTH-015 | `POST /auth/me/email` | **Added 2026-12-15.** Set, change or remove **one's own** email (the sender address of `ADR-085`, `CRM-R-102`). Requires the current password, because the address is also a sign-in identifier (`ADR-073`). Full session only (not in a restricted allow-list). Audited `USER_UPDATED` with field names only | authenticated | `{email (blank removes it), currentPassword}` | `200` `MeResponse` | 403 `INVALID_CURRENT_PASSWORD`, 409 `EMAIL_ALREADY_EXISTS`, 422 |

**Restricted sessions.** While `restriction` is not null, every endpoint except the ones listed for that
restriction returns `403 RESTRICTED_SESSION`:

| `restriction` | Reachable |
|---|---|
| `cargem:restricted:password` | `POST /auth/change-password`, `/auth/totp/enrol`, `/auth/totp/confirm`, `/auth/logout`, `/auth/me`, `/auth/csrf` |
| `cargem:restricted:totp` | `/auth/totp/enrol`, `/auth/totp/confirm`, `/auth/logout`, `/auth/me`, `/auth/csrf` |

**Credential-shaped responses.** `EP-AUTH-011` and `EP-AUTH-013` return a secret exactly once. They must never
be logged by the application, the reverse proxy or an APM tool, and no endpoint returns the value again.

**`POST /auth/login`**

```http
POST /api/v1/auth/login
Content-Type: application/json
X-XSRF-TOKEN: <token>

{ "email": "marcus@cargem.co.uk", "password": "correct horse battery staple" }
```

```json
200 OK
Set-Cookie: __Host-cargem-session=…; Path=/; Secure; HttpOnly; SameSite=Lax
{
  "user": {
    "id": 12, "publicId": "6b0f…", "email": "marcus@cargem.co.uk",
    "firstName": "Marcus", "lastName": "Reid", "status": "ACTIVE",
    "mustChangePassword": false
  },
  "roles": ["INVENTORY_MANAGER"],
  "permissions": ["inventory.view", "inventory.create", "…"],
  "expiresAt": "2026-11-30T18:15:30Z"
}
```

**`GET /me`** returns the same shape plus `menu` hints and `lastLoginAt`. `permissions` is the union of all roles; the client must not infer more.

### 2.2 Users and roles (`/users`, `/roles`, `/permissions`)

| EP | Method & path | Purpose | Permission | Request | Success | Errors |
|---|---|---|---|---|---|---|
| EP-USR-001 | `GET /users` | List users | `users.view` | `q, status, roleCode, page, size, sort` | `200` paginated `UserSummary` | 403 |
| EP-USR-002 | `GET /users/{id}` | User detail | `users.view` | — | `200` `UserDetail`, including `membershipStatus` (`PENDING`, `ACTIVE`, `SUSPENDED`; added 2026-12-15, `MD-11`) | 404 |
| EP-USR-003 | `POST /users` | Create + invite | `users.manage` | `{email, firstName, lastName, jobTitle?, phone?, roleIds[]}` | `201` `UserDetail` | 409 `EMAIL_ALREADY_EXISTS`, 403 `PRIVILEGE_ESCALATION`, 422 |
| EP-USR-004 | `PATCH /users/{id}` | Update profile | `users.manage` | `{firstName?, lastName?, email?, jobTitle?, phone?, version}` | `200` | 412, 409, 422 |
| EP-USR-005 | `POST /users/{id}/status` | Change status | `users.manage` | `{status, reason?}` | `200` | 409 `LAST_ADMIN_PROTECTED`, 422 `REASON_REQUIRED` |
| EP-USR-006 | `GET /users/{id}/roles` | Roles held | `users.view` | — | `200` `RoleSummary[]` | 404 |
| EP-USR-007 | `PUT /users/{id}/roles` | Replace roles | `users.manage` | `{roleIds[]}` | `200` `RoleSummary[]` | 403 `SELF_ROLE_CHANGE_FORBIDDEN`/`PRIVILEGE_ESCALATION`, 409 `USER_REQUIRES_ROLE` |
| EP-USR-008 | `GET /users/{id}/activity` | Recent audit for user | `audit.view` | `page,size,from,to` | `200` paginated `AuditEvent` | 403 |
| EP-ROLE-001 | `GET /roles` | List roles | `roles.view` | — | `200` `RoleSummary[]` with `userCount` | 403 |
| EP-ROLE-002 | `GET /roles/{id}` | Role with grants | `roles.view` | — | `200` `RoleDetail` | 404 |
| EP-ROLE-003 | `PUT /roles/{id}/permissions` | Replace grants | **`platform.roles.manage`** (MD-12, 2026-12-15; was `roles.manage`) | `{permissionCodes[]}` | `200` `RoleDetail` | 403 `SYSTEM_ROLE_IMMUTABLE`/`PRIVILEGE_ESCALATION`, 422 `UNKNOWN_PERMISSION` |
| EP-ROLE-004 | `POST /roles` | Create role | **refused for everyone** (MD-12, 2026-12-15) | `{code, name, description, permissionCodes[]}` | `201` | 409, 422 |
| EP-ROLE-005 | `DELETE /roles/{id}` | Delete an unused role | **`platform.roles.manage`** (MD-12, 2026-12-15) | — | `204` | 409 (in use or system) |
| EP-PERM-001 | `GET /permissions` | Read-only catalog | `roles.view` | — | `200` `{code, module, description, isDangerous}[]` | 403 |

**`POST /users`**

```json
{
  "email": "aisha.khan@cargem.co.uk",
  "firstName": "Aisha",
  "lastName": "Khan",
  "jobTitle": "Stock Controller",
  "phone": "+44 7700 900123",
  "roleIds": [4]
}
```

```json
201 Created
{
  "id": 24, "publicId": "d1c2…", "email": "aisha.khan@cargem.co.uk",
  "firstName": "Aisha", "lastName": "Khan", "status": "INVITED",
  "roles": [{ "id": 4, "code": "STOCK_CONTROLLER", "name": "Stock Controller" }],
  "lastLoginAt": null, "createdAt": "2026-11-30T10:00:00Z"
}
```

Validation: email RFC-compliant and unique case-insensitively; names 1–80 chars; at least one role; unknown role id → `422 UNKNOWN_ROLE`; any requested role's permissions not a subset of the actor's → `403 PRIVILEGE_ESCALATION`.

### 2.3 Dashboard (`/dashboard`)

| EP | Method & path | Purpose | Permission | Query | Success |
|---|---|---|---|---|---|
| EP-DASH-001 | `GET /dashboard/summary` | Composite payload (KPIs, charts, widgets) | `dashboard.view` | `from?, to?` | `200` `DashboardSummary` |
| EP-DASH-002 | `GET /dashboard/kpis` | KPI cards only | `dashboard.view` | `from, to` | `200` `{asOf, cards[]}` |
| EP-DASH-003 | `GET /dashboard/charts` | Chart series | `dashboard.view` | `months=12` | `200` `{inventoryByStatus, acquisitionTrend, salesTrend, byMake, ageBuckets}` |
| EP-DASH-004 | `GET /dashboard/activity` | Widgets | `dashboard.view` | — | `200` `{recentlyAdded, recentlyUpdated, needsAttention, upcomingPreparation, recentActivity}` |

Field gating is applied server-side per card:

```json
200 OK
{
  "asOf": "2026-11-30T10:20:00Z",
  "cards": [
    { "key": "inStock", "label": "In stock", "value": "84", "unit": "count" },
    { "key": "available", "label": "Available", "value": "31", "unit": "count" },
    { "key": "landedCapital", "label": "Landed capital", "value": "1243500.00", "unit": "GBP" }
  ]
}
```

Without `inventory.view_cost`, the `landedCapital` card is **not present**. Without `inventory.view_profit`, margin cards are absent. The response never carries a null placeholder for a forbidden metric.

Caching: 60 s TTL keyed by permissions signature and period; `asOf` reflects cache fill time. Response includes `X-Cache: HIT|MISS` (non-production only).

### 2.4 Vehicles (`/vehicles`)

| EP | Method & path | Purpose | Permission | Notes |
|---|---|---|---|---|
| EP-VEH-001 | `GET /vehicles` | Search, filter, sort, page | `inventory.view` | See §2.4.1 |
| EP-VEH-002 | `GET /vehicles/{publicId}` | Detail | `inventory.view` | Field-gated projection |
| EP-VEH-003 | `POST /vehicles` | Create DRAFT | `inventory.create` | Allocates `stock_id` |
| EP-VEH-004 | `PATCH /vehicles/{publicId}` | Update non-commercial fields | `inventory.update` | Requires `version` |
| EP-VEH-005 | `DELETE /vehicles/{publicId}` | Delete DRAFT | `inventory.update` | TR-024 |
| EP-VEH-006 | `POST /vehicles/check-uniqueness` | Pre-flight VRM/VIN check | `inventory.create` | `{registrationNumber?, vin?, excludePublicId?}` |
| EP-VEH-007 | `GET /vehicles/{publicId}/history` | Status history | `inventory.view` | Ordered ascending |
| EP-VEH-008 | `GET /vehicles/{publicId}/allowed-transitions` | Allowed targets for this actor | `inventory.view` | Returns `TR-` list with permissions |
| EP-VEH-009 | `PATCH /vehicles/{publicId}/pricing` | Prices and target margin | `inventory.update_pricing` | Below-minimum needs `inventory.approve` |
| EP-VEH-010 | `POST /vehicles/{publicId}/transitions` | Lifecycle command | per transition | See WORKFLOWS §5.1 |
| EP-VEH-011 | `GET /vehicles/lookups` | Makes, models, locations, assignable users | `inventory.view` | Cacheable 10 min |

#### 2.4.1 `GET /vehicles` query parameters

| Parameter | Type | Notes |
|---|---|---|
| `q` | string | Trigram over stock id, VRM (spaces ignored), VIN, make, model, variant |
| `status` | enum[] | Multi-value. One of `DRAFT`, `AWAITING_PURCHASE_APPROVAL`, `PURCHASED`, `AWAITING_ARRIVAL`, `RECEIVED`, `AWAITING_INSPECTION`, `UNDER_INSPECTION`, `PREPARATION_REQUIRED`, `UNDER_PREPARATION`, `READY_FOR_SALE`, `PUBLISHED`, `RESERVED`, `SOLD`, `AWAITING_DELIVERY`, `DELIVERED`, `ARCHIVED` |
| `makeId`, `modelId` | long | |
| `fuelType`, `transmission`, `bodyType` | enum[] | Multi-value |
| `stockLocationId` | long | |
| `assignedUserId` | long | |
| `priceMin`, `priceMax` | decimal | Inclusive |
| `mileageMin`, `mileageMax` | int | |
| `yearMin`, `yearMax` | int | |
| `includeArchived` | bool (default false) | |
| `ageingOnly` | bool | Uses `ageing_threshold_days` |
| `page`, `size`, `sort` | | `sort` whitelist: `stockId, registrationNumber, make, model, year, mileage, sellingPrice, status, acquisitionDate, createdAt, updatedAt, daysInStock` |

```json
200 OK
{
  "data": [
    {
      "publicId": "9f2a…",
      "stockId": "CGM-2026-000123",
      "registrationNumber": "AB12 CDE",
      "make": "Volkswagen",
      "model": "Golf",
      "variant": "2.0 TDI Style",
      "year": 2021,
      "mileage": 41250,
      "fuelType": "DIESEL",
      "transmission": "MANUAL",
      "bodyType": "HATCHBACK",
      "colour": "Deep Black",
      "status": "PUBLISHED",
      "stockLocation": { "id": 1, "code": "FORECOURT-A", "name": "Forecourt A" },
      "sellingPrice": "15995.00",
      "acquisitionDate": "2026-10-02",
      "daysInStock": 60,
      "isAgeing": false,
      "primaryImageUrl": "/api/v1/files/1f2e…/thumbnail"
    }
  ],
  "page": 0, "size": 25, "total": 84, "totalPages": 4
}
```

The list projection never includes `purchasePrice`, `landedCost`, `minSellingPrice`, `expectedMargin` unless the actor holds the corresponding permission.

#### 2.4.2 `GET /vehicles/{publicId}`

```json
200 OK
{
  "publicId": "9f2a…",
  "stockId": "CGM-2026-000123",
  "identification": {
    "registrationNumber": "AB12 CDE", "vin": "WVWZZZ1KZMW123456",
    "make": { "id": 12, "name": "Volkswagen" },
    "model": { "id": 88, "name": "Golf" },
    "variant": "2.0 TDI Style", "year": 2021, "firstRegistrationDate": "2021-03-18",
    "mileage": 41250, "fuelType": "DIESEL", "transmission": "MANUAL",
    "engineCc": 1968, "bodyType": "HATCHBACK", "colour": "Deep Black",
    "doors": 5, "seats": 5
  },
  "commercial": {
    "purchasePrice": "12850.00", "additionalCosts": "620.00",
    "landedCost": "13470.00", "sellingPrice": "15995.00",
    "minSellingPrice": "15000.00", "targetMarginPct": "12.00",
    "expectedMargin": "2525.00", "expectedMarginPct": "15.79",
    "vatFlag": "MARGIN", "pricingStatus": "PRICED"
  },
  "condition": {
    "conditionGrade": "GOOD", "inspectionStatus": "PASSED",
    "motExpiry": "2027-03-17", "serviceHistoryAvailable": true,
    "accidentHistory": "NONE", "preparationNotes": null
  },
  "inventory": {
    "status": "PUBLISHED", "stockLocation": { "id": 1, "code": "FORECOURT-A", "name": "Forecourt A" },
    "supplier": { "publicId": "a1…", "name": "Midlands Trade Cars" },
    "acquisitionDate": "2026-10-02", "arrivalDate": "2026-10-05",
    "assignedUser": { "id": 24, "name": "Aisha Khan" },
    "publishedAt": "2026-10-09T09:12:00Z",
    "archivedAt": null
  },
  "reservation": { "publicId": "r1…", "customerName": "J. Patel", "expiresOn": "2026-12-04" },
  "sale": null,
  "images": [ { "publicId": "f1…", "caption": "Front three-quarter", "isPrimary": true, "sortOrder": 0, "url": "/api/v1/files/f1…", "thumbnailUrl": "/api/v1/files/f1…/thumbnail" } ],
  "documents": [ { "publicId": "f2…", "category": "V5C", "visibility": "RESTRICTED", "originalFilename": "v5c.pdf", "sizeBytes": 482113, "url": "/api/v1/files/f2…" } ],
  "allowedTransitions": [ { "targetStatus": "READY_FOR_SALE", "transitionCode": "TR-013", "permission": "inventory.publish" } ],
  "version": 7,
  "createdAt": "2026-10-02T14:03:00Z",
  "updatedAt": "2026-10-09T09:12:00Z"
}
```

Without `inventory.view_cost`, the entire `commercial` object is reduced to `{ "sellingPrice": "15995.00", "vatFlag": "MARGIN", "pricingStatus": "PRICED" }`. Without `inventory.view_cost`, `minSellingPrice` is also removed for sales roles. Documents of visibility `RESTRICTED` are omitted from the array for actors without `inventory.manage_documents`.

#### 2.4.3 `POST /vehicles`

```json
{
  "registrationNumber": "ab12 cde",
  "vin": "wvwzzz1kzmw123456",
  "makeId": 12, "modelId": 88, "variant": "2.0 TDI Style", "year": 2021,
  "firstRegistrationDate": "2021-03-18", "mileage": 41250,
  "fuelType": "DIESEL", "transmission": "MANUAL", "engineCc": 1968,
  "bodyType": "HATCHBACK", "colour": "Deep Black", "doors": 5, "seats": 5,
  "vatFlag": "MARGIN", "supplierId": 3, "stockLocationId": 1,
  "acquisitionDate": "2026-10-02", "assignedUserId": 24,
  "conditionGrade": "GOOD", "motExpiry": "2027-03-17",
  "serviceHistoryAvailable": true, "accidentHistory": "NONE",
  "internalNotes": "Two keys, service book present."
}
```

Rules: VRM normalised (uppercase, spaces removed) before uniqueness check; VIN uppercased; at least one of VRM or VIN required; `year` 1900..current+1; `engineCc` 50..10000; `doors` 1..7; `seats` 1..9; `mileage` ≥ 0. Response `201` with the detail body and `Location: /api/v1/vehicles/{publicId}`.

#### 2.4.4 `PATCH /vehicles/{publicId}`

Accepts any subset of the create body except `status`, `sellingPrice`, `minSellingPrice`, `targetMarginPct`, `purchasePrice` (rejected as unknown properties), plus `version`. Returns the detail body. Editing a sold or archived vehicle → `409 VEHICLE_NOT_EDITABLE`.

#### 2.4.5 `PATCH /vehicles/{publicId}/pricing`

```json
{ "sellingPrice": "15495.00", "minSellingPrice": "15000.00", "targetMarginPct": "10.00", "version": 7 }
```

Below-minimum selling price requires `inventory.approve`; otherwise `422 SELLING_BELOW_MINIMUM`. If approved, the response includes `approval: { approvedBy, approvedAt }`. Sold/delivered/archived → `409 VEHICLE_NOT_PRICED`.

#### 2.4.6 `POST /vehicles/{publicId}/transitions`

Request and response per WORKFLOWS §5.1:

```json
{ "targetStatus": "PUBLISHED", "reason": null, "version": 7, "context": {} }
```

```json
200 OK
{
  "publicId": "9f2a…", "stockId": "CGM-2026-000123", "status": "PUBLISHED",
  "publishedAt": "2026-11-30T10:25:00Z", "version": 8,
  "allowedTransitions": [ { "targetStatus": "READY_FOR_SALE", "transitionCode": "TR-013", "permission": "inventory.publish" } ]
}
```

Guard failure example:

```json
422 Unprocessable Entity
{
  "type": "https://cargem.local/problems/publication-requirements-unmet",
  "title": "Publication requirements unmet",
  "status": 422,
  "code": "PUBLICATION_REQUIREMENTS_UNMET",
  "detail": "2 requirements are not met.",
  "instance": "/api/v1/vehicles/9f2a…/transitions",
  "requestId": "…", "timestamp": "…",
  "unmetRequirements": [
    { "code": "MIN_IMAGES", "message": "At least 3 images are required (2 present)." },
    { "code": "MISSING_DOCUMENT", "message": "Document category HPI_CHECK is required." }
  ]
}
```

### 2.5 Inspections and preparation

| EP | Method & path | Purpose | Permission |
|---|---|---|---|
| EP-INSP-001 | `GET /inspection-templates` | List active templates with items | `inventory.manage_inspection` |
| EP-INSP-002 | `GET /inspection-templates/{id}` | Template detail | `inventory.manage_inspection` |
| EP-INSP-003 | `POST /vehicles/{publicId}/inspections` | Create inspection (snapshot) | `inventory.manage_inspection` |
| EP-INSP-004 | `GET /vehicles/{publicId}/inspections` | List inspections | `inventory.view` |
| EP-INSP-005 | `GET /inspections/{publicId}` | Inspection detail | `inventory.view` |
| EP-INSP-006 | `PATCH /inspections/{publicId}` | Update in-progress items | `inventory.manage_inspection` |
| EP-INSP-007 | `POST /inspections/{publicId}/complete` | Complete with result | `inventory.manage_inspection` |
| EP-PREP-001 | `GET /vehicles/{publicId}/preparation-tasks` | List tasks | `inventory.view` |
| EP-PREP-002 | `POST /vehicles/{publicId}/preparation-tasks` | Create task | `inventory.manage_preparation` |
| EP-PREP-003 | `PATCH /preparation-tasks/{id}` | Update/complete task | `inventory.manage_preparation` |
| EP-PREP-004 | `DELETE /preparation-tasks/{id}` | Cancel task | `inventory.manage_preparation` |

**`POST /vehicles/{publicId}/inspections`**

```json
{
  "templateId": 2,
  "inspectionType": "WORKSHOP",
  "items": [
    { "templateItemId": 11, "result": "PASS", "notes": null },
    { "templateItemId": 12, "result": "ADVISORY", "notes": "Front pads 4mm" }
  ],
  "notes": "Vehicle driven 3 miles"
}
```

`201` returns the inspection with snapshotted item labels. Completing with `result: "PASSED"` while a mandatory item is `FAIL` → `422 INSPECTION_RESULT_INCONSISTENT`.

**`PATCH /preparation-tasks/{id}`**

```json
{ "status": "COMPLETED", "actualCost": "250.00", "version": 2 }
```

On completion the service upserts the `PREPARATION_TASK` cost row (idempotent by `UNIQUE(source_type, source_id)`). Response includes `costPosted: { id, amount }`.

### 2.6 Media and files

| EP | Method & path | Purpose | Permission |
|---|---|---|---|
| EP-FILE-001 | `POST /vehicles/{publicId}/files` | Upload image or document (multipart) | `inventory.manage_documents` |
| EP-FILE-002 | `GET /vehicles/{publicId}/files` | List files (gated) | `inventory.view` |
| EP-FILE-003 | `PATCH /vehicle-files/{publicId}` | Caption, category, visibility, sort order, primary | `inventory.manage_documents` |
| EP-FILE-004 | `DELETE /vehicle-files/{publicId}` | Soft delete | `inventory.manage_documents` |
| EP-FILE-005 | `GET /files/{publicId}` | Stream file: always `Content-Disposition: attachment`, `nosniff`, `private, no-store`, audited. **Built 2026-12-17 for uploaded customer files** (`CUSTOMER_FILE_VIEWED`; opening by a verifier moves the file to `UNDER_REVIEW`); vehicle files join this path when they are built | Customer files: `documents.view_customer_files`, a salesperson only for customers on their own leads (404 otherwise). Vehicle files: `inventory.view` + visibility rule |
| EP-FILE-006 | `GET /files/{publicId}/thumbnail` | Stream thumbnail | `inventory.view` |

Upload multipart fields: `file` (binary), `kind` (`IMAGE`|`DOCUMENT`), `category` (documents), `visibility` (`INTERNAL`|`RESTRICTED`), `caption` (images).

### 2.7a Documents, templates and signature (`EP-DOC`) — added 2026-12-06

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-DOC-001 | `GET /document-templates` | List templates | `documents.read_templates` |
| EP-DOC-002 | `POST /document-templates` | Create a template | `documents.manage_templates` |
| EP-DOC-003 | `PATCH /document-templates/{id}` | Edit, producing a new version | `documents.manage_templates` |
| EP-DOC-004 | `GET /document-templates/{id}/versions` | Version history | `documents.read_templates` |
| EP-DOC-005 | `POST /document-templates/{id}/preview` | Render against a sample transaction | `documents.read_templates` |
| EP-DOC-006 | `POST /deals/{publicId}/documents` | Generate the triggered documents for a deal | `documents.generate` |
| EP-DOC-007 | `POST /reservations/{publicId}/documents` | Generate, e.g. the deposit order form | `documents.generate` |
| EP-DOC-008 | `POST /generated-documents/{id}/send` | Send by email, recording delivery | `documents.generate` |
| EP-DOC-009 | `GET /generated-documents/{id}` | Detail with pinned version and status | `documents.read_templates` |
| EP-DOC-010 | `POST /generated-documents/{id}/acknowledge` | Record a signature with an uploaded return or provider acknowledgement | `documents.acknowledge` |
| EP-DOC-011 | `GET /deals/{publicId}/documents` | The document pack for a deal | `documents.read_templates` |
| EP-DOC-012 | `GET /documents/outstanding` | Mandatory documents still unsigned or unsent | `documents.read_templates` |

**Added 2026-12-17 — customer documents, IDD consent and uploads** ([M-CUSTOMER-DOCUMENTS](../product/modules/M-CUSTOMER-DOCUMENTS.md),
`ADR-120`…`ADR-124`). Specified, not built. Template endpoints `EP-DOC-001…005` take the extended template shape
(kind, subject, typed fields, behaviour) of M-CUSTOMER-DOCUMENTS §4.2; `EP-DOC-005` validates staff fields exactly
as a send would (`TPL-R-5`). The public endpoints take no session: the path token is the only credential, and an
unknown, expired or revoked token gets one indistinguishable `404 LINK_NOT_VALID` (`LINK-R-5`).

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-DOC-013 | `POST /crm/leads/{publicId}/idd` | Issue (or re-issue) the IDD for the lead's customer and deliver it: `EMAIL` from the salesperson's address, or `LINK` returning the link once to copy or open in WhatsApp | `documents.generate` |
| EP-DOC-014 | `GET /crm/customers/{publicId}/documents` | The customer's document repository: IDD and consent evidence, issued documents, finance applications, requests and uploads (uploads listed only with the proposed customer-file capability of `ADR-124`) | `customers.view` |
| EP-DOC-015 | `POST /crm/leads/{publicId}/template-messages` | Send a `MESSAGE` template with the staff fields completed; refused with the failing field until valid | `documents.generate` |
| EP-DOC-016 | `POST /generated-documents/{id}/cancel` | Cancel an issued document with a reason; revokes its links | `documents.generate` |
| EP-DOC-017 | `POST /crm/leads/{publicId}/documents` | Issue a `DOCUMENT` template (reservation confirmation, deposit receipt, collection) with its staff fields, and deliver it. **Built 2026-12-17**: `{templateCode, values, channel}` issues; `{documentPublicId, channel}` sends an outstanding one again with a new link (the old link is revoked). Refuses the IDD (use `EP-DOC-013`) and any template with an unavailable reason, such as the final invoice before `OD-002`; a missing or invalid field is a 422 naming it | `documents.generate` |
| EP-DOC-018 | `GET /crm/leads/{publicId}/finance-application` | IDD state and the finance application tracker for the lead | `crm.view_lead` |
| EP-DOC-019 | `POST /crm/leads/{publicId}/finance-application/status` | Change the finance application status; leaving `NOT_STARTED` is refused with `IDD_NOT_ACKNOWLEDGED` without a valid acknowledged IDD | `crm.move_lead` |
| EP-DOC-020 | `GET /public/documents/{token}` | The customer page: dealership, frozen document text, consent wording, status; records the first view | Public — customer link (`ADR-120`) |
| EP-DOC-021 | `POST /public/documents/{token}/acknowledge` | Acknowledge with the explicit consent flag; records IP, user agent, time, version, hash | Public — customer link (`ADR-120`) |
| EP-DOC-022 | `POST /public/documents/{token}/sign` | Sign a signature-required document: `{consent, electronicSignature, signerName, strokes}` — the document's consent tick (when it has consent wording), the electronic-signature tick, the typed name, and the drawn signature as pen strokes of `[x, y]` points in a 600 × 200 box (10–6,000 points). Records the evidence of `EP-DOC-021` plus the name and strokes once; a second call returns the same receipt. Refused (422) for a document that is acknowledged, not signed (`ADR-123`) | Public — customer link (`ADR-120`) |
| EP-DOC-023 | `POST /crm/customers/{publicId}/document-requests` | Ask the customer for documents: `{leadPublicId, types[], message?, channel}` (`EMAIL`, `LINK`, `WHATSAPP`); sends the `DOCUMENT_REQUEST` template with an upload link valid 14 days. **Built 2026-12-17** | `documents.generate` + lead visibility |
| EP-DOC-024 | `GET /public/document-requests/{token}` | The upload page: dealership, the customer's first name, the requested items as the customer sees them (`NEEDED`, `RECEIVED`, `ACCEPTED`, `SEND_AGAIN` with the reason), files remaining. **Built 2026-12-17**; an invalid link is `INVALID_TOKEN` (400) | Public — customer link (`ADR-120`) |
| EP-DOC-025 | `POST /public/document-requests/{token}/files` | Upload one file (`file`) against one requested item (`item`), multipart; JPEG, PNG or PDF by magic bytes, 20 MB, ten files a request; images re-encoded so EXIF and GPS are dropped; the lead's conversation is told. **Built 2026-12-17**; `UNSUPPORTED_FILE_TYPE` (400), `FILE_TOO_LARGE` (413), `DOCUMENT_LIMIT_EXCEEDED` (422) | Public — customer link (`ADR-120`) |
| EP-DOC-026 | `POST /customer-files/{publicId}/review` | `{action: ACCEPT, REJECT or RECLASSIFY, reason?, note?, typeCode?, version}`. Accept and reject only after the file was opened (`UNDER_REVIEW`); a rejection needs a reason the customer sees, and `OTHER` a note they do not; the item reopens for a replacement. **Built 2026-12-17** | `documents.verify` (`ADR-124`, approved) |
| EP-DOC-027 | `GET /crm/leads/{publicId}/documents` | The lead's customer documents card: the customer's IDD state, issued documents with their deliveries and evidence, template messages sent, the finance application and the message templates that may be sent. A salesperson only for their own leads (404 otherwise) | `crm.view_lead` |
| EP-DOC-028 | `GET /generated-documents/{publicId}` | The staff copy of an issued document: the frozen text as blocks, the consent wording, status, deliveries and the evidence (typed name, signature, time, address, fingerprint). **Added and built 2026-12-17**; a salesperson only for their own leads (404 otherwise) | `customers.view` |
| EP-DOC-029 | `GET /crm/customers/{publicId}/uploads` | Document requests and uploaded files for the customer. `files` is **absent** without `documents.view_customer_files` and `filesRestricted` is true, so the screen shows a 403 state (`PROF-R-3`); `canVerify` and the request types are included. **Added and built 2026-12-17** | `customers.view` |
| EP-DOC-030 | `POST /document-requests/{publicId}/cancel` | Cancel an open request with a reason; its link stops working and items still waiting are cancelled. **Added and built 2026-12-17** | `documents.generate` + lead visibility |
| EP-DOC-031 | `POST /crm/board/document-markers` | Body `{leads: [publicId…]}` (≤ 500). Returns, for each lead the member may see (a salesperson only their own; others left out), `idd` (the customer's IDD state, as the lead's card) with `iddAt`, and `finance` (the lead's latest application) with `financeAt`. Read-only; POST only because the board holds many ids. **Added and built 2026-12-18** | `crm.view_lead` + lead visibility |
| EP-DOC-032 | `GET /generated-documents/{publicId}/pdf` | The signed or acknowledged copy as a PDF, kept with the customer (`ADR-130`): attachment, `nosniff`, `no-store`, audited `DOCUMENT_DOWNLOADED`. 422 before the customer completes it; 404 for a lead the reader cannot see. **Added and built 2026-12-18** | `customers.view` + lead visibility |

### 2.7b CRM activities and pipeline (`EP-ACT`, `EP-PIPE`) — added 2026-12-06

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-ACT-001 | `GET /crm-activities` | List, filtered by user, due date and status | `crm.manage_activity` |
| EP-ACT-002 | `POST /crm-activities` | Schedule an activity with a reminder lead time | `crm.manage_activity` |
| EP-ACT-003 | `PATCH /crm-activities/{id}` | Edit, or set the reminder lead time | `crm.manage_activity` |
| EP-ACT-004 | `POST /crm-activities/{id}/complete` | Complete, with outcome (`{outcome?, noAnswer?}`; `noAnswer` only for a call, `ADR-149`) | `crm.manage_activity` |
| EP-ACT-005 | `POST /crm-activities/{id}/cancel` | Cancel, with a reason | `crm.manage_activity` |
| EP-ACT-006 | `GET /crm/diary` | The shared diary: every booking of the dealership in a window (`from`, `to`, at most 62 days), optionally one `type` (`ADR-137`) | `diary.use` |
| EP-ACT-007 | `POST /crm/activities/{id}/arrived` | Mark the customer of an open on-premises booking arrived; once, audited (`ADR-137`) | `diary.use` |
| EP-ACT-008 | `GET /crm/activities/vehicle-clashes` | Open on-premises bookings of a `registration` overlapping `from`–`to` (an hour when `to` is absent), excluding `excludeId`: type, times and person only, never the customer (`ADR-137`) With `type=TEST_DRIVE` also the car's other viewings that start less than 48 hours away; `sameTime` tells them apart (`ADR-150`) | `crm.manage_activity` or `diary.use` |
| EP-ACT-009 | `GET /crm/arrivals` | The caller's customers who arrived in the last 12 hours and whom they have not acknowledged: bookings they are responsible for, on a lead assigned to them, or every arrival for a holder of `diary.arrival_alerts`; each person acknowledges for themselves (`ADR-137`, `ADR-138`) | `crm.manage_activity` or `diary.use` or `diary.arrival_alerts` |
| EP-ACT-010 | `POST /crm/activities/{id}/arrival-seen` | The caller has seen the arrival, for themselves only; 204 (also when already seen), 404 when it is not theirs to see (`ADR-137`, `ADR-138`) | `crm.manage_activity` or `diary.use` or `diary.arrival_alerts` |
| EP-ACT-011 | `GET /crm/diary/customers` | Customers matching `q` (name, company, phone however it is typed, email or the start of a registration, extra contacts included; at least two characters, at most ten results) to book from the diary, each with their open lead's primary registration (`ADR-137`) | `diary.use` |
| EP-ACT-012 | `GET /crm/activities/{id}/edits` | A booking's kept edits, newest first: when, by whom, the reason, and the start, end, vehicle and title before and after, with whether the notes changed; `404` when the caller may not see the booking (`ADR-139`) | `crm.manage_activity` or `diary.use` |

**As built 2026-12-16 (`ADR-106`).** `EP-ACT-001…005` are served under `/api/v1/crm/activities` (the CRM prefix every
other CRM endpoint uses), each activity belongs to a lead (`leadPublicId`), and `EP-ACT-003` changes the subject, time
and reminder. A salesperson sees and schedules only on leads assigned to them and only for themselves; someone with
`crm.assign_lead` sees every activity and may make another salesperson responsible. Out-of-scope lead or activity:
`404`. `EP-ACT-001` filters: `leadPublicId`, `status` (`OPEN`|`COMPLETED`|`CANCELLED`), `from`, `to`, and `userId`
(assigners only). Each item carries `overdue` and `remindAt`, computed by the server. `GET /api/v1/crm/activities/options`
(the types, and for an assigner who may be made responsible) is part of `EP-ACT-002`, as `EP-LBC-007` is for leads.

**Amended 2026-12-24 (`ADR-140`).** Only a holder of `diary.book_for_others` gets the `responsible` list from the options
and may send `responsibleUserId` naming someone else on `EP-ACT-002` (`422 VALIDATION_FAILED` otherwise); everyone else
books as themselves.

**Amended 2026-12-21 (`ADR-137`, Schedule).** `EP-ACT-001…005` also accept `diary.use`, whose holder sees every booking as
an assigner does. A booking belongs to a lead or, when the customer has no open lead, to the customer: `EP-ACT-002` takes
`leadPublicId` or `customerPublicId` (a booking on a customer with an open lead goes onto it), optional `endsAt` (after
`dueAt`), `description`, `vehicleRegistration` (defaults to the lead's primary registration) and `vehicleDescription`;
`subject` is optional (the type's label). Without `crm.manage_activity` of their own the caller must name
`responsibleUserId` unless the lead has a salesperson. `EP-ACT-001` takes `customerPublicId`. `EP-ACT-003` takes `endsAt`;
without it a booking keeps its length. Items add `customerPublicId`, `endsAt`, `description`, `vehicleDescription`,
`onPremises`, `arrivedAt`, `arrivedByName`, `createdByName`; a booking with no lead has no `leadPublicId`. The options
add `onPremisesTypes`. Types: `CALL` (Follow-up call), `MEETING`, `EMAIL`, `TASK`, `TEST_DRIVE`, `HANDOVER`.
| EP-PIPE-001 | `GET /pipeline-stages` | Stage configuration for both boards | `crm.move_lead` |
| EP-PIPE-002 | `POST /leads/{publicId}/stage` | Move a lead to a stage | `crm.move_lead` |
| EP-PIPE-003 | `POST /deals/{publicId}/stage` | Move a deal to a stage | `sales.move_deal` |
| EP-PIPE-004 | `GET /leads/{publicId}/stage-history` | Stage change history | `crm.move_lead` |
| EP-PIPE-005 | `GET /deals/{publicId}/stage-history` | Stage change history | `sales.move_deal` |
| EP-PIPE-006 | `POST /reservations/queue/reorder` | Reorder a vehicle reservation queue | `sales.reorder_queue` |
| EP-PIPE-007 | `GET /reservations/queue/{vehiclePublicId}` | The queue for a vehicle, in order | `sales.reorder_queue` |
| EP-CFG-001 | `GET /crm/config/stages` | Stages for both boards, with probability and rotting days | `crm.configure` |
| EP-CFG-002 | `POST /crm/config/stages` | Add a stage | `crm.configure` |
| EP-CFG-003 | `PATCH /crm/config/stages/{id}` | Rename, reorder, change probability or rotting days, or deactivate | `crm.configure` |
| EP-CFG-004 | `GET /crm/config/fields` | Custom field definitions | `crm.configure` |
| EP-CFG-005 | `POST /crm/config/fields` | Add a custom field | `crm.configure` |
| EP-CFG-006 | `PATCH /crm/config/fields/{id}` | Edit or deactivate a field; type changes refused once data exists | `crm.configure` |
| EP-CFG-007 | `GET /crm/config/lost-reasons` | Lost reason list | `crm.configure` |
| EP-CFG-008 | `POST /crm/config/lost-reasons` | Add a lost reason | `crm.configure` |
| EP-CFG-009 | `PATCH /crm/config/lost-reasons/{id}` | Rename, reorder or deactivate | `crm.configure` |
| EP-CFG-010 | `GET /crm/config/activity-types` | Activity types with active flags | `crm.configure` |
| EP-CFG-011 | `PATCH /crm/config/activity-types/{id}` | Rename, reorder or toggle active | `crm.configure` |
| EP-CFG-012 | `GET/POST /crm/filters` | List or create a saved filter, private or shared | `crm.move_lead` |
| EP-INT-001 | `GET /integrations/connectors` | Connector dashboard | `integrations.view` |
| EP-INT-002 | `POST /integrations/connectors` | Create a connector | `integrations.manage` |
| EP-INT-003 | `PATCH /integrations/connectors/{id}` | Edit, enable, disable | `integrations.manage` |
| EP-INT-004 | `POST /integrations/connectors/{id}/test` | Real connection test | `integrations.manage` |
| EP-INT-005 | `POST /integrations/connectors/{id}/sync` | Trigger a synchronisation | `integrations.manage` |
| EP-INT-006 | `GET /integrations/ingestion` | Received items by state, with filters | `integrations.view` |
| EP-INT-007 | `POST /integrations/ingestion/{id}/retry` | Replay a failed item from its stored payload | `integrations.manage` |
| EP-INT-008 | `POST /integrations/ingestion/{id}/resolve` | Resolve a NEEDS_REVIEW item to a customer and vehicles | `crm.assign_lead` |
| EP-INT-009 | `GET /integrations/logs` | Integration log, identifiers and outcomes only | `integrations.view` |
| EP-LEAD-001 | `GET /leads` | Authorised leads, filtered and paged | `crm.view_lead` |
| EP-LEAD-002 | `POST /leads/{publicId}/assign` | Assign or reassign one lead | `crm.assign_lead` |
| EP-LEAD-003 | `POST /leads/assign-bulk` | Bulk assign with per-item results | `crm.assign_lead` |
| EP-LEAD-004 | `GET /leads/{publicId}/assignments` | Assignment history | `crm.view_lead` |
| EP-LEAD-005 | `GET /vehicles/{publicId}/leads` | Leads that enquired about this vehicle | `crm.view_lead` |
| EP-LEAD-006 | `POST /leads/{publicId}/convert` | Convert to a deal with explicitly selected vehicles | `sales.move_deal` |
| EP-STAGE-001 | `POST /crm/config/stages/{id}/migrate-and-retire` | Migrate leads then retire a stage | `crm.configure` |

**`EP-PIPE-002` and `EP-PIPE-003` are the drag-and-drop endpoints** (`ADR-066`). They are ordinary commands —
the board calls them and adopts the response. A refused move returns `409` or `422` and changes nothing.

```json
201 Created
{
  "publicId": "f1…", "kind": "IMAGE", "category": null, "visibility": "INTERNAL",
  "originalFilename": "golf-front.jpg", "mimeDetected": "image/jpeg", "sizeBytes": 1823411,
  "width": 4032, "height": 3024, "isPrimary": true, "sortOrder": 0,
  "url": "/api/v1/files/f1…", "thumbnailUrl": "/api/v1/files/f1…/thumbnail"
}
```

Download response headers:

```
Content-Type: application/pdf
Content-Disposition: attachment; filename="v5c.pdf"
Content-Length: 482113
Cache-Control: private, no-store
X-Content-Type-Options: nosniff
```

Errors: `400 UNSUPPORTED_FILE_TYPE`, `413 FILE_TOO_LARGE`, `422 IMAGE_LIMIT_EXCEEDED`/`DOCUMENT_LIMIT_EXCEEDED`, `403` for restricted visibility or soft-deleted link, `404` for unknown or deleted file.

### 2.7c Customer profile (`EP-CUST`) — added 2026-12-11

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-CUST-001 | `POST /api/v1/crm/customers` | Create a customer profile with identity, licence, company, address and contact data; optional `sourceCode` and `vrm` | `customers.manage` |
| EP-CUST-002 | `GET /api/v1/crm/customers/{publicId}` | Read a profile and its interested VRMs | `customers.view` |
| EP-CUST-003 | `PATCH /api/v1/crm/customers/{publicId}` | **Added 2026-12-16 (`ADR-104`).** Replace the editable details: `title`, `firstName`, `middleName`, `lastName`, `companyName`, `email`, `mobile`, `telephone`, `addressLine1`, `addressLine2`, `city`, `county`, `postcode`, `country`, and `version`. A field sent empty is cleared. `412` on a stale version, `409 DUPLICATE_CUSTOMER` if the email or a phone belongs to another customer, `422` if invalid. Audited `CUSTOMER_UPDATED` (field names only). Returns the `EP-CUST-002` body. **2026-12-17 (`ADR-115`):** with `customers.manage` alone, only blank fields may be filled; a change to or clearing of a recorded field is `403 FORBIDDEN` | `customers.edit_details`, or `customers.manage` (blanks only) |
| EP-CUST-004 | `POST /api/v1/crm/customers/{publicId}/contacts` | **Added 2026-12-16.** Add an extra phone or email: `{kind: PHONE\|EMAIL, value, label: MOBILE\|HOME\|WORK\|OTHER}`. `409 DUPLICATE_CUSTOMER` if another customer holds it or this customer already does. Returns the profile | `customers.edit_details` or `customers.manage` (`ADR-115`) |
| EP-CUST-005 | `DELETE /api/v1/crm/customers/{publicId}/contacts/{contactId}` | **Added 2026-12-16.** Remove an extra phone or email. Returns the profile | `customers.edit_details` |
| EP-CUST-006 | `GET /api/v1/crm/customers/{publicId}/changes` | **Added 2026-12-16 (client 11:03).** The profile's change history, newest first, at most 50: when, who, and what in a few words ("Changed first name, email", "Added a phone number"). Read from the audit rows `CUSTOMER_UPDATED` already written in the same transaction as the change, through the `ix_audit_entity` index; no values are stored or returned. Shown in the lead's History and on the customer page | `customers.view` |
| EP-CUST-007 | `GET /api/v1/crm/customers/{publicId}/assignments` | **Added 2026-12-17 (`ADR-116`).** Every hand-off on every lead of the customer, newest first: `leadPublicId`, `vehicleRegistration` and the `EP-LBC-002` assignment item (from, to, type `CREATED`/`MANUAL`/`REASSIGN`/`ROUND_ROBIN`, reason, actor name and role codes, site, time). Role and site are null on rows written before `V22_22`. `EP-CUST-002` also gained `origin` (creation time, site, creator, sites of the customer's enquiries; `ADR-117`) | `customers.view` and `crm.view_lead` |
| EP-CUST-008 | `GET /api/v1/crm/customers` | **Added 2026-12-18 (`ADR-128`).** The customer list: `?q=&source=&sort=recent|name|leads&page=&size=` (size ≤ 100, default 25). Each item: `publicId`, `name`, `address`, `postcode`, `mobile`, `telephone`, `email`, `vrms[]`, `sources[]`, `leads`, `openLeads`, `lastEnquiryAt`; page `{data, page, size, total}`. `q` matches name, email, postcode, registration (spaces ignored) or the last digits of a phone. `422` on an unknown sort or a page too large. Dealership-scoped | `customers.directory` |
| EP-CUST-009 | `GET /api/v1/crm/customers/sources` | **Added 2026-12-18 (`ADR-128`).** The dealership's lead source codes for the list's filter | `customers.directory` |
| EP-CUST-010 | `POST /api/v1/crm/customers/match` | **Added 2026-12-28 (`ADR-142`).** `{email?, mobile?, telephone?}`: the customers who already have one of them, main or extra contact, in any way of writing the number, with the name, contact and address a form fills in. Whole values only (an incomplete email or a number under ten digits is ignored). Read-only; a POST keeps the values out of URLs and logs | `customers.view` |

`POST` accepts `customerType` (`INDIVIDUAL` default, `TRADE`), `title`, `firstName`, `middleName`, `lastName`,
`dateOfBirth`, `placeOfBirth`, `gender`, `drivingLicenceNumber`, `licenceStartDate`, `licenceExpiryDate`,
`licenceIssueNumber`, `companyName`, `companyRegistrationNumber`, `vatNumber`, `addressLine1`, `addressLine2`,
`postcode`, `county`, `city`, `country` (ISO alpha-2, default `GB`), `mobile`, `telephone`, `email`,
`sourceCode`, `vrm`. A duplicate email or mobile returns `409 DUPLICATE_CUSTOMER`. The VRM is stored in
`customer_vehicle_interests`, not on the customer.

**Note:** `customers.manage`/`customers.view` are the catalogue codes. `FR-CRM-057` cites a CRM-scoped customer
permission that is absent from the catalogue; the endpoint uses the real code and the gap is recorded.

### 2.7d Lead board and capture (`EP-LBC`) — added 2026-12-15 (milestone M1, `MD-14`)

**ID note (corrected 2026-12-15).** This section first reused `EP-LEAD-001…006`, which §2.7b already uses for the
designed lead endpoints; it was renamed `EP-LBC` before it left the working branch. `EP-LBC-006` is the built form
of `EP-LEAD-002` (single assignment); the other `EP-LEAD` rows are still design only.

The lead endpoints below were built with `V16` but had no entry here. They are recorded as built, with the M1 changes
marked. Paths are under `/api/v1/crm`.

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-LBC-001 | `GET /board` | Open and won leads by stage, with no limit (`ADR-142`); each card carries `vehicleRegistration`, `siteName` and `nextFollowUpAt` (earliest open activity), added 2026-12-17; and `customerPublicId` (null without a profile), added 2026-12-18 so the dashboard counts customers. **Amended 2026-12-21 (`ADR-136`):** a card may carry `reservation` `{registration?, amount, reservedAt}` (the lead's own reservation while it is reserved; `amount` a money string such as `"99.00"`) and `reservedElsewhere` `{registration, amount, reservedAt}` (the latest reservation on another open, reserved lead for one of its registrations; nothing about that lead or its customer); both absent when there is none. **Amended 2026-12-21 (user 15:29):** `reservedElsewhere` is a list, one item per other reserving lead (at most five, newest first), each with `heldBy` (the first four letters of its salesperson's first name, absent when unassigned). **Amended 2026-12-28 (`ADR-145`):** `reservation` adds `method` (`CARD_MACHINE`, `BANK_TRANSFER`, `STRIPE_LINK` or `CASH`), absent when an email reported the payment | `crm.view_lead` |
| EP-LBC-002 | `GET /leads/{publicId}` | The lead screen (below). **Amended 2026-12-21 (`ADR-136`):** `reservation` as on the card, and `reservedElsewhere[]` (open leads only, at most five, newest first): `registration`, `amount`, `reservedAt`, `assignedUserName` (who holds the reserving lead, absent when nobody does) and `leadPublicId` only when the caller may open that lead. The reserving lead's customer is never included. A move made by a reservation email is a `stageHistory` row with no `actorUserId` and `reason` `"Reservation email"`. **Amended 2026-12-21 (user 15:29):** each `reservedElsewhere` item adds `heldBy`; and `openElsewhere[]`, on an open lead that is reserved: the other open leads on its reservation's registration (not hidden from the board, at most 20, newest first): `registration`, `heldBy`, `reserved`, and `leadPublicId` only when the caller may open that lead. **Amended 2026-12-28 (`ADR-145`):** a `stageHistory` row adds `contactChannels[]` and `note`, and its `reason` says what the move recorded ("£250 by cash", "Booked for Sat 2 Jan 2027, 10:30"); and an open lead carries `onRecord` `{deposit?, viewing?, handover?}`: its latest payment (as `reservation`), and its booking of each kind from today on that was not cancelled (`dueAt`, `endsAt`, `responsibleName`). **Amended 2026-12-28 (`ADR-146`):** `deposits[]`, every payment on the lead whatever its stage, latest first: `id`, `registration`, `amount`, `method` (absent for one a reservation email reported), `reservedAt`, `recordedByName`, `version` and `corrections[]`, latest first (`at`, `byName`, `reason`, `oldAmount`, `oldMethod`, `newAmount`, `newMethod`). **Amended 2026-12-29 (`ADR-151`):** a `stageHistory` row adds `actorName`, `actorRole` (role codes at the time) and `siteName`, each absent where not recorded **Amended 2026-12-31 (`ADR-162`):** a `deposits` item adds `emailReports[]` (when each reservation email reported this same payment again; they add nothing) and `removed` `{at, byName, reason}`, absent while the payment counts. `reservation`, `onRecord` and every total leave removed payments out | `crm.view_lead` |
| EP-LBC-003 | `POST /leads` | Staff capture of an enquiry (below). **Amended 2026-12-17 (client 12:04):** optional `title`, `middleName`, `companyName`, `telephone`, `addressLine1`, `addressLine2`, `city`, `county`, `postcode` fill only the customer fields not yet recorded, never overwriting one; the audit row names the fields filled. **Amended 2026-12-21 (`ADR-135`):** a known customer's enquiry goes onto their open lead (`200`, `outcome` `ATTACHED`); when that lead is a colleague's the caller may not open, `200` with `outcome` `ATTACHED_ELSEWHERE` and only `publicId` and `assignedUserName` | `crm.view_lead` (as built; recorded) |
| EP-LBC-004 | `POST /leads/{publicId}/stage` | Move stage (= `EP-PIPE-002`): `{stageCode, contact?, deposit?, booking?}`. **Amended 2026-12-28 (`ADR-145`):** the stage the lead lands in may ask for details, saved with the move in one transaction. `QUALIFIED`: `contact` `{channels: [EMAIL\|SMS\|WHATSAPP\|CALL…] (at least one), note? (1000)}`. `RESERVED_DEPOSIT`: `deposit` `{amount (a money string, above 0), method: CARD_MACHINE\|BANK_TRANSFER\|STRIPE_LINK\|CASH}`; it may be left out when the lead already has a payment. `BOOKING_VIEWING` and `HANDOVER`: `booking` `{dueAt, endsAt?}`, which makes a booking as `EP-ACT-002` does; it may be left out when one is already booked from today on. `422 VALIDATION_FAILED`, and the lead does not move, when what the stage asks for is missing or wrong, when details are sent for another stage, or when the lead is already in the stage. Audited `STATUS_CHANGED` **Amended 2026-12-29 (`ADR-148`):** `WON` is `422` until payments besides the £99 reservation come to £401; it may carry the `deposit` that is missing, and `onRecord.neededForWon` says how much. `CASH` is `403` without `crm.configure`. **Amended 2026-12-30 (`ADR-159`):** `HANDOVER` may carry a `deposit` beside its `booking`; both are kept or neither. Everywhere a `reservation` is returned it adds `total` (a money string, all payments on the lead) and `payments` (how many); its other fields are the latest payment's. A `reservedElsewhere` item's `amount` is all that lead paid on that registration. **Amended 2026-12-31 (`ADR-162`):** `deposit` may carry `paymentsSeen`, how many payments the caller was shown (`reservation.payments`, 0 for none): `412 VERSION_CONFLICT`, with nothing recorded and the lead not moved, when it has another number by now | `crm.move_lead` |
| EP-LBC-005 | `POST /leads/{publicId}/lost` | Mark lost with a reason | `crm.move_lead` |
| EP-LBC-006 | `POST /leads/{publicId}/assign` | Manual assignment | `crm.assign_lead` |
| EP-LBC-008 | `POST /leads/{publicId}/board-visibility` | **Added 2026-12-15.** Hide a lead from, or show it again on, the board and list: `{hidden: boolean}`. Mainly for won leads, which now stay in the Won column until hidden. Audited `LEAD_BOARD_VISIBILITY_CHANGED`. **Amended 2026-12-28 (`ADR-142`):** a Sales Controller may too | `crm.assign_lead` |
| EP-LBC-009 | `GET /leads/{publicId}/messages` | **Added 2026-12-15.** The lead's conversation (`lead_messages`), oldest first (`CRM-R-105`): `channel`, `direction`, `subject`, `body`, `sendStatus`, `failureReason`, `occurredAt`, `actorName` | `crm.view_lead` (and the lead visible to the caller) |
| EP-LBC-010 | `POST /leads/{publicId}/messages` | **Added 2026-12-15.** Add to the conversation: `{channel: NOTE\|EMAIL\|SMS\|WHATSAPP, subject?, body}`. `NOTE` is a comment, status `LOGGED`. `EMAIL` is sent from the caller's own address to the customer's (`ADR-085`): refused 422 when the caller has no email (`CRM-R-103`), the lead has no customer email, or the lead is do-not-contact (`CRM-R-110`); stored `QUEUED`, sent after commit, then `SENT` or `FAILED` with a reason. An `EMAIL` body is the formatting markup of `ADR-100` (bold, italic, underline, lists, `http(s)` links; never HTML), sent as plain-text and HTML alternatives. `SMS` and `WHATSAPP` have **no provider yet**: they are recorded `LOGGED` (not sent) and need a phone. Audited `LEAD_MESSAGE_SENT` with the channel only, never the text | `crm.manage_activity` (and the lead visible) |
| EP-LBC-011 | `GET /assignment` | **Added 2026-12-16 (`ADR-103`).** Automatic assignment for the caller's dealership: `mode` (`MANUAL`\|`AUTO`), `maxOpenLeads`, `version`, `checkEveryMinutes`, `lastRunAt`, `lastRunAssigned`, `waiting` (open unassigned leads), `waitingReason` (when leads wait in `AUTO`: `NOBODY_ELIGIBLE` or `ALL_FULL`), `staff` (each eligible salesperson: `userId`, `name`, `openLeads`, `full`), `canConfigure` | `crm.assign_lead` |
| EP-LBC-012 | `PUT /assignment` | **Added 2026-12-16.** Change `{mode, maxOpenLeads (1–200), version}`; `412 VERSION_CONFLICT` on a stale version, `422` outside 1–200; audited `SETTING_CHANGED`. Switching to `AUTO` assigns waiting leads at once. Returns the `EP-LBC-011` body | `crm.configure` |
| EP-LBC-013 | `POST /assignment/run` | **Added 2026-12-16.** Assign waiting leads now; `422` unless the mode is `AUTO`. Returns the `EP-LBC-011` body | `crm.assign_lead` |
| EP-LBC-014 | `GET /preferences` | **Added 2026-12-16 (`ADR-105`).** The caller's own CRM preferences: `{leadView: LIST\|BOARD, chosen}`. When the caller has not chosen, `leadView` is `BOARD` for a salesperson (`crm.move_lead` without `crm.assign_lead`) and `LIST` for everyone else, and `chosen` is false | `crm.view_lead` |
| EP-LBC-015 | `PUT /preferences` | **Added 2026-12-16.** Set the caller's own default Leads view. `BOARD` needs `crm.move_lead` (the board does), else `422`. Not audited: a display preference, not a business change | `crm.view_lead` |
| EP-LBC-016 | `GET /my-day` | **Added 2026-12-16 (`ADR-106`, `US-CRM-044`).** The caller's day: counts (open leads, new today, follow-ups overdue, due today), open leads per stage, overdue and today's follow-ups, and the next 7 days. Every count is defined once in `ADR-106` and labelled on screen (`FR-CRM-068`). Optional `userId` for someone with `crm.assign_lead`, to see a salesperson's day | `crm.view_lead` |
| EP-LBC-017 | `GET /source-health` | **Added 2026-12-16 (`ADR-107`, `US-CRM-046` of the CRM module plan, `CRM-R-12`).** Each lead source: `lastAutomaticLeadAt` (latest lead that arrived by email or API, never one typed by staff), `leadsLast7Days`, `quietAfterHours` as set, `effectiveHours` and `status` `OK`\|`QUIET`\|`NOT_WATCHED`, derived on every read | `crm.assign_lead` |
| EP-LBC-018 | `PUT /source-health/{code}` | **Added 2026-12-16.** `{quietAfterHours}`: `null` returns to the default, `0` stops watching, `1…720` hours. Audited `SETTING_CHANGED` (`LEAD_SOURCE`) | `crm.configure` |
| EP-LBC-020 | `POST /leads/{publicId}/customer` | **Added 2026-12-17 (`ADR-115`).** Give an open lead that has no customer (the enquiry had no phone or email) its customer: the `EP-CUST-001` body. A phone or email on exactly one customer links that customer unchanged; on several, `422` (a manager links the right one, `LEAD-R-12`); otherwise a customer is created. `422` if the lead already has a customer or is closed; `404` for a lead the caller cannot see or in another dealership. Audited `CUSTOMER_UPDATED` (`LEAD`, `customerMatch` only). Returns the `EP-LBC-002` body | `customers.manage` |
| EP-LBC-021 | `GET /api/v1/crm/lead-reviews` | **Added 2026-12-17 (`ADR-118`, `MD-07`).** Leads due for the 48-hour review in the caller's dealership, longest held first: open, assigned, held by that assignee 48 clock hours or more, never in Reserved / Deposit or later, not reviewed since given to that assignee. Each: `publicId`, `name`, `vehicleRegistration`, `sourceCode`, `stageLabel`, `assignedUserId`, `assignedUserName`, `siteName`, `heldSince`, `hoursHeld`. Computed on read; nothing is reassigned | `crm.assign_lead` |
| EP-LBC-022 | `POST /api/v1/crm/leads/{publicId}/review` | **Added 2026-12-17 (`ADR-118`).** Record that a manager reviewed a due lead; optional `note` (≤ 500). Writes `lead_reviews` for the current assignment and audits `LEAD_REVIEWED` (note as `{"changed": true}`). `204`; `404` for a lead in another dealership; `422` for an unassigned lead | `crm.assign_lead` |
| EP-LBC-023 | `GET /api/v1/crm/inbox` | **Added 2026-12-17 (client, inbox).** One row per lead with a conversation, newest message first (at most 200): `leadPublicId`, `leadName`, `vehicleRegistration`, `assignedUserName`, and the latest message's `channel`, `direction`, `subject`, a plain-text `snippet` (≤ 160 characters), `sendStatus`, `occurredAt`, `actorName`, plus `messageCount`. Optional `channel=NOTE\|EMAIL\|SMS\|WHATSAPP` (`422` otherwise). A salesperson sees only their own leads, as on the board; sandbox leads are left out. SMS rows stay `LOGGED`: recorded, not delivered (no provider). **Amended 2026-12-31 (`ADR-161`):** `q` (2 to 100 characters, longer is `422`) looks in every message and subject, the customer's name, company, email and numbers, and the lead's registrations; a lead found by words shows the latest message that has them. `unread` is the caller's own count of unread WhatsApp messages | `crm.view_lead` |
| EP-LBC-024 | `GET /api/v1/crm/assigned-to-me?since` | **Added 2026-12-18 (client, assignment notice).** Leads someone else handed to the caller after `since` (ISO instant; never more than 48 hours back; omitted = 48 hours), newest first, at most 20: `assignmentId`, `leadPublicId`, `leadName`, `vehicleRegistration`, `assignmentType`, `assignedAt`, `actorName`. Only leads the caller still holds and that are still open; a lead the caller created or took themselves is left out. Read-only; the app asks every 15 seconds and on focus | `crm.view_lead` |
| EP-LBC-025 | `GET /api/v1/crm/leads/lost` | **Added 2026-12-21 (client, quick links and the Lost list).** Lost leads, which the board leaves out: `total` (all of them) and `leads`, the most recently lost first, at most 500, as board cards (`LeadCard`, `open: false`, in the stage they were lost from; no follow-up date, and no reservation markers, `ADR-136`). Scoped like the board: a salesperson without `crm.assign_lead` sees only leads they hold. Read-only | `crm.view_lead` |
| EP-LBC-026 | `POST /api/v1/crm/leads/{publicId}/registrations` | **Added 2026-12-21 (`ADR-134`).** `{vrm, primary?}`: another registration on an open lead (spaces ignored, capitals); `primary: true` makes it the lead's registration. Also a vehicle of interest of the customer; linked to stock on a single match. Returns the lead. `422` on a closed lead or an empty registration. Audited `LEAD_REGISTRATION_ADDED` | `crm.move_lead` |
| EP-LBC-027 | `POST /api/v1/crm/leads/{publicId}/primary` | **Added 2026-12-21 (`ADR-134`); amended the same day (`ADR-135`).** `{registration}`: the primary registration, one already on the lead. The source is not chosen: the one the lead came in on stays primary (`sourceCode` and `primarySourceCode` removed). `400` without a registration; `422` on a closed lead or a registration not on the lead. Audited `LEAD_PRIMARY_CHANGED`. The lead detail (`EP-LBC-002`) adds `receivedRegistration` and `registrations[]` (`vrm`, `primary`, `origin`, `addedAt`, `addedByName`) | `crm.move_lead` |
| EP-LBC-028 | `GET /api/v1/crm/leads/{publicId}/previous` | **Added 2026-12-21 (`ADR-135`).** The same customer's earlier enquiries (leads created before this one, live or sandbox like it), newest first, at most 20: `publicId`, `createdAt`, `sourceCode`, `vehicleRegistration`, `registrations[]`, `sourceTouches[]`, `stageLabel`, `outcome` (`WON`/`LOST`, absent while open), `closedAt`, `lostReason`, `lostNote`, `assignedUserName`, `openable` (whether the caller may open it), `statusChanges[]` (`fromStageLabel`, `toStageLabel`, `at`, `actorName`, `reason`, and `note` since `ADR-145`; a lost lead ends with a step to `Lost: <reason>` at `closedAt`, with no `actorName`, because lost is an outcome and not a stage, `ADR-082`), `assignments[]` and, since `ADR-146`, `deposits[]` (both as `EP-LBC-002`) and `messages[]` (as `EP-LBC-009`). `404` when the caller may not see this lead (a Sales Executive sees only their own), exactly as `EP-LBC-002`; reading it opens no earlier lead. `[]` for a lead without a customer | `crm.view_lead` |
| EP-LBC-029 | `POST /api/v1/crm/leads/{publicId}/reopen` | **Added 2026-12-28 (`ADR-142`).** Open a lead won or lost by mistake: a won one in the stage it was won from, a lost one in the stage it had. Opens the follow-ups the loss cancelled, and shows a hidden lead on the board. Returns the lead. `422` when it is already open or its customer has another open lead. Audited `STATUS_CHANGED` | `crm.configure` |
| EP-LBC-030 | `POST /api/v1/crm/leads/board-visibility` | **Added 2026-12-28 (`ADR-142`).** `EP-LBC-008` for several leads: `{leads: [publicId…] (1 to 5000), hidden}`. All or none: `404` when one is not in the dealership. Returns `{changed}`; each change is audited on its lead | `crm.assign_lead` |
| EP-LBC-031 | `GET /api/v1/crm/stages` | **Added 2026-12-28 (`ADR-143`).** The lead board's active stages in order: `{code, label, position, targetHours?, warningHours, terminal, version}` | `crm.configure` |
| EP-LBC-032 | `PUT /api/v1/crm/stages` | **Added 2026-12-28 (`ADR-143`).** `{stages: [{code, label (1–80), targetHours (1–8760 or null), warningHours (0–8760, absent keeps), version}], order?: [code…]}` (`order`, user 28 Dec 13:13: every working stage once, in its new order; a final stage stays last; each stage named must come with its version), all or none: `412 VERSION_CONFLICT` on a stale version, `404` for an unknown stage, `422` for a value out of range or a target on a final stage. Each changed stage is audited `SETTING_CHANGED`. Returns the `EP-LBC-031` body | `crm.configure` |
| EP-LBC-033 | `PATCH /api/v1/crm/leads/{publicId}/deposits/{depositId}` | **Added 2026-12-28 (`ADR-146`).** Correct a deposit typed in by hand, on an open, won or lost lead: `{amount (above 0, two decimals), method (CARD_MACHINE\|BANK_TRANSFER\|STRIPE_LINK\|CASH), reason (1–500), version}`. Returns the lead. `404` when the lead is not in the dealership or the deposit is not on this lead; `412 VERSION_CONFLICT` when it was corrected since; `422` without a reason, when nothing changes, or for a payment a reservation email reported. Audited `LEAD_DEPOSIT_CORRECTED` **Amended 2026-12-31 (`ADR-162`):** `422` for a deposit that was removed; the reservation emails about it are matched again | `crm.configure` |
| EP-LBC-034 | `PUT /api/v1/crm/leads/{publicId}/temperature` | **Added 2026-12-29 (`ADR-149`).** Mark an open lead by hand: `{temperature: HOT\|WARM\|COLD, reason? (500)}`; without `temperature`, back to automatic. Returns the lead. `404` when the caller may not see it; `422` when a hot lead is marked cold without a reason. Audited `LEAD_TEMPERATURE_CHANGED`. Cards and leads return `temperature` and `temperatureInfo` `{why, marked, markedAt?, until?, reason?}`, both absent on a closed lead | `crm.move_lead` |
| EP-LBC-035 | `GET /api/v1/crm/quiet-leads` | **Added 2026-12-29 (`ADR-150`).** The caller's own open leads with nothing booked and nothing recorded for 48 hours, quiet longest first: `{publicId, name, vehicleRegistration?, stageLabel, assignedUserName, quietSince, hoursQuiet, nudges}` | `crm.move_lead` |
| EP-LBC-036 | `GET /api/v1/crm/quiet-leads/missed` | **Added 2026-12-29 (`ADR-150`).** The same for every lead of the dealership whose nudges were missed | `crm.assign_lead` |
| EP-LBC-037 | `POST /api/v1/crm/leads/{publicId}/deposits/{depositId}/remove` | **Added 2026-12-31 (`ADR-162`).** Take a deposit off an open, won or lost lead, typed in or reported by a reservation email: `{reason (1–500), version}`. Returns the lead, which stays in its stage; the deposit stays in `deposits[]` with `removed`. `404` when the lead is not in the dealership or the deposit is not on this lead; `412 VERSION_CONFLICT` when it was corrected or removed since; `422` without a reason or when it was removed already. Audited `LEAD_DEPOSIT_REMOVED` | `crm.configure` |
| EP-LBC-019 | `PUT /lead-sources/{code}/weight` | **Added 2026-12-16 (client 10:52, `ADR-053`).** `{weight}` `1…5`, the source's weight band for automatic assignment (`ADR-103`); the source-health list returns `weight` for each source. Takes effect at the next run. Audited `SETTING_CHANGED` (`LEAD_SOURCE`, before and after) | `crm.configure` |

### 2.7e Sales teams and staff leave (`EP-TEAM`, `EP-LEAVE`) — added 2026-12-16 (`ADR-110`)

Base `/api/v1/crm`. Every query names the caller's dealership; another dealership's team, member or leave is `404`.

| ID | Method and path | Behaviour | Authorisation |
|---|---|---|---|
| EP-TEAM-001 | `GET /teams` | Teams (active first) with their members, and the sales executives who can be members, each with their current team | `crm.assign_lead` |
| EP-TEAM-002 | `POST /teams` | `{name}`; the code is derived from the name. `422` if the name is taken | `crm.assign_lead` |
| EP-TEAM-003 | `PATCH /teams/{id}` | `{name?, active?, version}`; optimistic lock (`412` `VERSION_CONFLICT` on a stale version) | `crm.assign_lead` |
| EP-TEAM-004 | `PUT /teams/{id}/members/{userId}` | Puts the sales executive in the team, out of any other (one team each). `422` if the user is not a sales executive or the team is switched off | `crm.assign_lead` |
| EP-TEAM-005 | `DELETE /teams/{id}/members/{userId}` | Takes them out of the team | `crm.assign_lead` |
| EP-LEAVE-001 | `GET /leave` | Leave that is current or to come (and the last 30 days), every person, plus the sales executives to choose from | `crm.assign_lead` |
| EP-LEAVE-002 | `POST /leave` | `{userId, startDate, endDate}` (ISO dates, end on or after start, at most 366 days). `422` if it overlaps their other leave or the user is not a sales executive | `crm.assign_lead` |
| EP-LEAVE-003 | `DELETE /leave/{id}` | Cancels the leave (kept, `cancelled_at` set) | `crm.assign_lead` |
| EP-LEAVE-004 | `GET /leave/mine` | The caller's own leave, current and to come | Signed in (own data only) |
| EP-LEAVE-005 | `POST /leave/mine` | `{startDate, endDate}` for the caller; the same rules as EP-LEAVE-002 | Signed in (own data only) |
| EP-LEAVE-006 | `DELETE /leave/mine/{id}` | Cancels the caller's own leave; another person's is `404` | Signed in (own data only) |

### 2.7f Address lookup (`EP-ADDR`) — added 2026-12-17 (`ADR-114`)

| ID | Method and path | Behaviour | Authorisation |
|---|---|---|---|
| EP-ADDR-001 | `GET /api/v1/address-lookup?postcode=` | The addresses at a UK postcode from EasyPostcodes, called server-side: `[{label, addressLine1, addressLine2, town, county, postcode}]`. `422` for a malformed postcode, `503` `ADDRESS_LOOKUP_UNAVAILABLE` when no key is set or the provider fails. The postcode is not logged | `customers.edit_details` |

### 2.7d CRM sales reports (`EP-CRPT`) — added 2026-12-16 (`ADR-108`, `FR-CRM-075`)

All under `/api/v1/crm/reports`, read-only, permission `crm.assign_lead` **and** `reports.view`. Shared query
parameters: `from`, `to` (London dates, inclusive; default this month; `from` after `to` or a span over 366 days is
`422`), `userId` (a salesperson), `teamId`, `source`. An unknown `userId`, `teamId` or `source` in the dealership is
`422`.

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-CRPT-001 | `GET /reports/overview` | Sections 1, 2 and 5 from one snapshot, the period, `generatedAt`, and the salespeople, teams and sources for the filters. **2026-12-17:** also `lostReasons` (label, count, percent of leads lost in the period, "No reason recorded" where none) and `bySource` (sold and lost in the period per source label) | `crm.assign_lead` + `reports.view` |
| EP-CRPT-002 | `GET /reports/pipeline?pipelineUserId` | Section 3: one salesperson's open leads by stage, with total | `crm.assign_lead` + `reports.view` |
| EP-CRPT-003 | `GET /reports/slow-leads?page&size` | Section 4, longest without action first, paginated (`size` ≤ 100) | `crm.assign_lead` + `reports.view` |
| EP-CRPT-004 | `GET /reports/monthly?year&month` | Section 6: one row per salesperson (assigned, won, lost, work in progress) and a total row | `crm.assign_lead` + `reports.view` |
| EP-CRPT-005 | `GET /reports/leads?metric&stage&page&size` | The leads behind a figure. `metric`: `OPEN`, `STAGE`, `SOLD`, `LOST`, `ASSIGNED`, `WON`, `MONTH_LOST`, `WIP` (the last four need `year` and `month`); `UNASSIGNED` too. Total equals the figure (`MET-R-17`). Contact details only with `customers.view` | `crm.assign_lead` + `reports.view` |
| EP-LBC-007 | `GET /lead-options` | **Added 2026-12-15 (M1 phase 5).** What the lead screens offer: `stages` and `lostReasons` (each `code`, `label`) and, **only for a caller with `crm.assign_lead`**, `assignees` (`id`, `name`): active members of the dealership whose role carries `crm.view_lead`. Absent otherwise. **Amended 2026-12-17 (client 12:01):** also `sources` (`code`, `label`), the active lead sources, so a source is always chosen from a list, never typed | `crm.view_lead` |

**`POST /leads` (M1).** Body: `firstName`, `lastName`, `email`, `phone`, `sourceCode`, and new
`vehicleRegistration`. Every capture path (staff, partner API, email) goes through one service with these rules:

1. Email is lower-cased; phone keeps digits and a leading `+`. **At least one of** a phone, an email, a first name or a
   registration is required, otherwise `422 VALIDATION_FAILED`.
2. **No phone and no email** → the lead is created with **no customer** (`customerMatch: NONE`), carrying the first
   name and registration (`INT-R-44`, `LEAD-R-26`).
3. Otherwise customers of the caller's dealership are looked up by email, phone and mobile. **None** → a customer is
   created (`CREATED`). **Exactly one** → linked (`MATCHED`). **More than one** → no customer is linked and nothing is
   merged (`AMBIGUOUS`, `LEAD-R-12`); a person decides later.
4. **Amended 2026-12-21 (`ADR-135`).** `MATCHED` with an **open lead** → no new lead: the enquiry goes onto that lead
   (the one already about this registration, else the newest open one). A source touch is added, the registration joins
   the lead's registrations without changing its primary one, the message joins its conversation, and the response is
   `200` with `outcome: ATTACHED` (`INT-R-39`, `INT-R-47`), or `ATTACHED_ELSEWHERE` when the lead is a colleague's
   the caller may not open. `MATCHED` with **no open lead** (every lead won or lost) → a new lead on the same profile,
   its own source and registration primary. Otherwise `201`, `outcome: CREATED`.
5. A known customer with a registration gains a vehicle of interest (`customer_vehicle_interests`).
6. The registration is linked to stock (`lead_vehicles`) **only** when exactly one vehicle of the dealership has that
   registration (`INT-R-48`).
7. Every capture writes one `lead_source_touches` row. The lead's own `sourceCode` is its first source, never changed,
   and is its primary source (`ADR-135`).

**Board after the phase 5 test (2026-12-15).** `GET /board` returns open leads **and won leads that are not hidden**
(a won lead stays in the Won column, as the client asked); lost leads still leave it (`CRM-R-107`). Hidden leads are
left out; `?includeHidden=true` adds them for a caller with `crm.configure` and is ignored otherwise. Each card adds
`open`, `hidden` and `createdAt`. Within a stage the **newest lead comes first**. `totalOpen` counts open leads only.

**Names (M1 phase 5).** Board cards and the lead carry `assignedUserName`; assignment history items carry
`fromUserName` and `toUserName`. A name is given only for a member of the lead's dealership, never across
dealerships; other user fields stay ids.

**`GET /leads/{publicId}` (M1 additions).** `customerPublicId` (nullable), `customerMatch`, `intakeFirstName`,
`intakeLastName`, `vehicleRegistration` (as captured), `stockVehicleLinked` (boolean), `sourceTouches[]`
(`sourceCode`, `touchedAt`) for this lead, and `customerEnquiries[]`: every lead of the same customer, including this
one (`publicId`, `vehicleRegistration`, `sourceCode`, `stageCode`, `open`, `createdAt`, and from 2026-12-21
`openable`: whether the caller may open it, `ADR-135`), so the salesperson sees every
vehicle the customer has asked about (`LEAD-R-27`). No cost or margin field appears. `outcome` appears only in the
`POST` response. As everywhere in this API, a null field is **absent** from the JSON (`default-property-inclusion:
non_null`), so a lead without a customer has no `customerPublicId` key.

**`GET /customers/{publicId}` (EP-CUST-002, M1 additions).** `enquiries[]` as above (2026-12-18, `ADR-128`: each enquiry adds `assignedUserName` and `outcome` `WON|LOST`), and `sources[]`: each source that
has touched the customer, with its first and latest touch and the count (`INT-R-47`). Both are **absent** unless the
caller also holds `crm.view_lead`: `customers.view` alone (for example `FINANCE_OFFICER`) shows the profile without
the enquiry history.

**Partner intake (`POST /api/v1/integration/leads`, M1).** Uses the same capture rules. The wire contract is
unchanged: `status` is `CREATED` or `DUPLICATE` (an enquiry put on the customer's open lead, `ADR-135`), and
`customerPublicId` is absent when the match is `AMBIGUOUS`. Each push writes a source touch with channel `API` and its
intake row, and **from 2026-12-21** its `message` is stored on the lead in both cases (it was dropped on `DUPLICATE`).

**Source reporting (M1-8).** No endpoint yet: the read model is the view `v_lead_source_summary` (ERD), for the
report screen that follows.

### 2.7f Lead API gateway (`EP-GW`) — added 2026-12-21 (`ADR-132`)

Paths under `/api/v1/integrations/gateway`: signed-in staff endpoints with a session and CSRF, for watching and
driving the provider connectors. Providers themselves never call these. Bodies carry counts, states and ids only:
never a key, a secret, a token or a customer's contact details.

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-GW-001 | `GET /connectors` | Each gateway provider for the caller's dealership: `code`, `provider`, `mode` (`PULL`/`PUSH`), `environment` (`sandbox`/`production`), `configured`, `missingSettings` (names of unset environment variables, never values), `status`, `lastCheckedAt`, `lastSuccessfulAt`, `nextCheckAt`, `lastError`, `lastCheck {listed, added, alreadyHeld, failed}`, `received` (items held) | `integrations.view` |
| EP-GW-002 | `POST /connectors/{code}/poll` | Fetch from the provider now instead of waiting for the next scheduled check; returns the `EP-GW-001` row. `404` for an unknown code, `422 VALIDATION_FAILED` when the provider is not configured for the dealership or a fetch is already running. Audited `GATEWAY_CONNECTOR_POLLED` with counts only | `integrations.manage` |
| EP-GW-003 | `GET /items?connector=&page=` | Provider records received, newest first, 30 per page: `id`, `connector`, `externalRef` (the provider's id, e.g. the Autotrader `dealId`), `receivedAt`, `state`, `failureDetail`, `leadPublicId`, `leadOutcome`, `sandbox`, `attempts` | `integrations.view` |

### 2.7g WhatsApp connection (`EP-WA`) — added 2026-12-30 (`ADR-160`)

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-WA-001 | `GET /api/v1/integrations/whatsapp/status` | The connection, for the caller's dealership: `available`, `configured`, `receiving`, `missingSettings` (names, never values), `phoneNumberId`, `callbackPath`, `verifiedAt`, `lastReceivedAt`, `received`, `unknownNumber`, `refused` and `lastRefusedAt` (since the server started); since 2026-12-31 (`ADR-161`) also `sending`, `missingForSending`, `testPhonesOnly`, `unhandled`, `failed` (saved calls), `filesWaiting`, `accessRefusedAt`. Another dealership gets `available: false` and nothing else | `integrations.view` |
| EP-WA-002 | `GET /api/v1/webhooks/whatsapp` | Meta checks the address: `hub.mode=subscribe`, `hub.verify_token`, `hub.challenge`. `200` with the challenge as plain text when the token is ours, else `403`. Works while receiving is off | Public: the verify token |
| EP-WA-003 | `POST /api/v1/webhooks/whatsapp` | Messages and delivery updates from Meta. `200` once saved, or already held; `403` without Meta's signature; `503` while receiving is off or a setting is missing, so Meta tries again for up to seven days; `400` when signed but not JSON; `413` above 3 MB. The body is never returned or logged | Public: `X-Hub-Signature-256` |

**Chats on leads, added 2026-12-31 (`ADR-161`).** The caller needs both permissions named, and the lead must be one they may open, else `404`.

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-WA-004 | `GET /api/v1/crm/leads/{publicId}/whatsapp?before=` | The chat with the lead's customer, oldest first, 100 messages; `before` (a message id) gives the page above, `earlier` says there is one. `connected`, `person`, `phone`, `blocked` (why nothing can be sent, in words), `textUntil` (free text until then; absent when only a template may be sent), `leadClosed`, `canMove`; `otherLead {leadPublicId, vehicle}` when the chat is on another lead of the same customer that the caller may open: all of it shows, and new messages arrive there. A message: `direction`, `type`, `text`, `status`, `failureReason`, `at`, `deliveredAt`, `readAt`, `actorName` (*From the phone* for one staff wrote in WhatsApp Business, `ADR-165`), `templateName`, `file {state, name, mimeType, sizeBytes}` | `whatsapp.use`, `crm.view_lead` |
| EP-WA-005 | `POST /api/v1/crm/leads/{publicId}/whatsapp` | Send: `clientRef` (UUID, the same one twice is one message) and either `text` (at most 4,096) or `templateName`, `templateLanguage`, `values`. `201` with the message as Meta left it: `ACCEPTED`, `FAILED` with the reason, or `UNCONFIRMED`. `422` outside the 24 hours, for a template that is not approved, or when `blocked` | `whatsapp.use`, `crm.view_lead` |
| EP-WA-006 | `POST /api/v1/crm/leads/{publicId}/whatsapp/read` | Everything `EP-WA-004` shows for the lead is read by the caller; `204`. The customer gets blue ticks only when the caller owns the lead the chat is on | `whatsapp.use`, `crm.view_lead` |
| EP-WA-007 | `GET /api/v1/crm/whatsapp/unread` | For the bell: `chats` (unread, on the caller's own leads and, with `crm.assign_lead`, on leads nobody has), `waiting` (chats under New in WhatsApp Intake) and `waitingAt` (the newest message in them), both only with `crm.assign_lead`, the `latest` five, `notDelivered` (the caller's own, last three days); only with `integrations.view`: `accessRefusedAt`, and `disconnectedAt`, since when Meta has cut the number off (`ADR-165`) | `whatsapp.use`, `crm.view_lead` |
| EP-WA-009 | `POST /api/v1/crm/whatsapp/chats/{conversationId}/match` | Move a chat: exactly one of `leadPublicId`, `customerPublicId`, `newCustomer`. Returns the lead. Audited. Since 2026-12-31 (`ADR-170`) a new customer is refused with `409 DUPLICATE_CUSTOMER` while another one has the number or the email, unless `sharesNumber`; `422` for a blocked person | `whatsapp.use`, `crm.assign_lead` |
| EP-WA-010 | `POST /api/v1/crm/leads/{publicId}/whatsapp/new-lead` | From the chat on a won or lost lead: a new lead for the same customer and salesperson, or their open one; the chat moves there. `201` | `whatsapp.use`, `crm.view_lead` |
| EP-WA-011 | `GET /api/v1/crm/whatsapp/templates` | Templates approved by Meta whose parts are text: `name`, `language`, `category`, `header`, `body`, `footer`, `placeholders`. Kept five minutes. `503 WHATSAPP_UNAVAILABLE` | `whatsapp.use`, `crm.view_lead` |
| EP-WA-012 | `GET /api/v1/crm/whatsapp/messages/{messageId}/file` | A customer's photo, PDF, voice note or video, as an attachment; byte ranges work, which players need. Audited once per person and hour | `whatsapp.use`, `crm.view_lead` |

**WhatsApp Intake, added 2026-12-31 (`ADR-170`),** in place of `GET /crm/whatsapp/waiting` (number 8), which is gone. `404` for a chat that is not in
intake (any more), and for another dealership's.

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-WA-015 | `GET /api/v1/crm/whatsapp/intake?state=&q=&page=` | One tab, `NEW` (default), `JUNK` or `BLOCKED`, newest first, 30 a page: `items`, `more`, and how many chats each tab holds (`fresh`, `junk`, `blocked`). An item: `conversationId`, `state`, `person`, `phone`, `reason` (`AMBIGUOUS`, `NO_NUMBER`, `NUMBER_REUSED`; absent for a number no customer has), `since`, `lastAt`, `snippet`, `reviewedBy`, `reviewedAt`, `atMeta` (blocked at Meta too). `q` looks at the name, the number and every message | `whatsapp.use`, `crm.assign_lead` |
| EP-WA-016 | `GET /api/v1/crm/whatsapp/intake/{conversationId}` | One chat: the item, the newest 100 `messages` (as in `EP-WA-004`; `earlier` says there are more), `firstName` and `lastName` from the WhatsApp name, `registration` and `email` found in the messages, `candidates` (customers with the number) and `stranger` (it may be put in junk, blocked or deleted). Tells the person nothing | `whatsapp.use`, `crm.assign_lead` |
| EP-WA-017 | `POST /api/v1/crm/whatsapp/intake/{conversationId}/state` | `state`: `JUNK`, `BLOCKED` (Meta is asked as well) or `NEW` (out of junk, or unblocked). `note` says what WhatsApp did not do. `422` for a customer's number, and when Meta cannot unblock at the moment. Audited | `whatsapp.use`, `crm.assign_lead` |
| EP-WA-018 | `DELETE /api/v1/crm/whatsapp/intake/{conversationId}` | Erases the messages and files of a chat in `JUNK` or `BLOCKED` for good. `204`; `409 DELETE_NOT_PERMITTED` in `NEW`, `422` for a customer's number. Audited with their number | `whatsapp.use`, `crm.assign_lead` |
| EP-WA-019 | `POST /api/v1/crm/whatsapp/intake/{conversationId}/match` | As `EP-WA-009`, for a chat in intake: of two people at once, one places it and the other gets `404`. With `newCustomer` also `firstName`, `lastName`, `email`, `vehicleRegistration`, `assignTo` (a salesperson's id; without it the usual rules) and `sharesNumber` | `whatsapp.use`, `crm.assign_lead` |

**The number at Meta, added 2026-12-31 (`ADR-161`).** For the caller's dealership; another one gets `404`.

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-WA-013 | `GET /api/v1/integrations/whatsapp/number` | Asks Meta: `phone`, `name`, `newName` and `newNameStatus` (a name asked for at Meta that is not in use yet; absent when the account may not ask), `connected`, `delivering` (Meta passes the account's messages to our app), `onPhone` (the number is in WhatsApp Business on a phone too, `ADR-165`; then no `newName`), `phoneMessages` (Meta passes on what staff write there; absent when Meta does not say), `quality`, `remarks` (Meta's words). Only `problem` when a setting is missing or Meta refuses | `integrations.view` |
| EP-WA-014 | `POST /api/v1/integrations/whatsapp/number/connect` | Registers the number (`pin`, six digits, never kept) and subscribes our app to the account, whichever is missing. `again: true` registers a connected number once more, with `pin` as its new PIN: Meta wants that before customers see a newly approved name. A number that is `onPhone` is never registered from here. Returns the `EP-WA-013` body. `422` with the reason in words. Audited | `integrations.manage` |

### 2.7e Email lead intake (`EP-MAIL`) — added 2026-12-15 (milestone M1 phase 4)

Paths under `/api/v1/integrations/email`: plural, a signed-in staff endpoint with a session and CSRF. (The singular
`/api/v1/integration/**` is the partner API-key chain and is never used for staff.) There is no mailbox connection yet (`INT-R-19` needs Microsoft 365
credentials); a **mock connector** (`INT-R-40`) accepts one `.eml` at a time and runs it through the same pipeline a
mailbox will use (`INT-R-42`).

| ID | Method and path | Purpose | Permission |
|---|---|---|---|
| EP-MAIL-001 | `GET /items?state=&page=&category=&received=` | **Amended 2026-12-17 (client 15:48):** `received=today` keeps only emails received since midnight, London time. | Received emails, newest first, optionally one state. **Amended 2026-12-28 (`INT-R-51`):** `category=REVIEW` lists only `NEEDS_REVIEW`, `category=LEAD` leaves those out; neither includes finance emails; without `category` nothing changes. **Amended 2026-12-17 (`ADR-113`):** `category=FINANCE` lists only emails whose sender address contains "finance"; otherwise those are left out. **Amended 2026-12-16 (`ADR-109`):** 30 per page (`page` from 0) with `total`, `page`, `pageSize`; without `state`, `IGNORED` items are left out; each item also carries `sender` and `subject` | `integrations.view` or `crm.assign_lead` |
| EP-MAIL-002 | `POST /mock` | Feed one `.eml` to the mock connector | `integrations.manage` |
| EP-MAIL-003 | `GET /items/{id}` | One received email in full: file name, sender, subject, forwarded-from, the values extracted, the text, attempts. **Added 2026-12-15 after the user's phase 4 test**. **Amended 2026-12-16 (`ADR-109`):** `extracted` also for an item in review when the labelled-field reader finds anything, to pre-fill Add as lead | `integrations.view` or `crm.assign_lead` |
| EP-MAIL-005 | `GET /mailbox` | **Added 2026-12-15 (`ADR-102`).** The Microsoft 365 mailbox reader for the caller's dealership: `connected`, `enabled`, `missingSettings` (names of unset environment variables, never values), `mailbox`, `folder`, `checkEveryMinutes`, `lastCheckedAt`, `lastSuccessfulAt`, `nextCheckAt`, `lastError`, `lastCheck {listed, added, alreadyHeld, tooLarge, putAside}`, `manualUploadEnabled`. **Amended 2026-12-31 (`ADR-168`):** `putAside` counts the emails given to a person after three tries; `lastError` also says how many emails wait for the next check. Another dealership gets `connected: false` and no mailbox name | `integrations.view` |
| EP-MAIL-006 | `POST /mailbox/check` | **Added 2026-12-15 (`ADR-102`).** Read the mailbox now instead of waiting for the next scheduled check; returns the `EP-MAIL-005` body. `404` unless this dealership's mailbox is connected. Audited `EMAIL_MAILBOX_CHECKED` with counts only | `integrations.manage` |
| EP-MAIL-004 | `POST /items/{id}/retry` | Run an item without a lead through the pipeline again from the stored original (`M-INTEGRATION` §6 `INT-R-35`); `422` if it already became a lead | `integrations.manage` or `crm.assign_lead` (2026-12-16) |
| EP-MAIL-007 | `POST /items/{id}/dismiss` | **Added 2026-12-16 (`ADR-109`).** Delete after review: the item becomes `IGNORED` and leaves the default list; the row and the original are kept. `422` for an item that became a lead. Audited `EMAIL_ITEM_DISMISSED` | `integrations.manage` or `crm.assign_lead` |
| EP-MAIL-003a | (part of `EP-MAIL-003`) | **Added 2026-12-16 (`ADR-111`):** for an item without a lead, `existingCustomers` lists `{publicId, name}` of the customers its email or phone belongs to (at most 5) | as EP-MAIL-003 |
| EP-MAIL-008 | `POST /items/{id}/lead` | **Added 2026-12-16 (`ADR-109`).** Add as lead: `{firstName, lastName, email, phone, vehicleRegistration, sourceCode}`, at least a name, email or phone; through the email capture path, the email's text on the lead's timeline. Returns the item, now `IMPORTED` with `parserSource` `MANUAL` and the lead's id. `422` if it is already a lead or the source is unknown | `integrations.manage` or `crm.assign_lead` |

**`POST /mock`.** Body: `{"fileName": "...", "contentBase64": "..."}`, the raw message at most 2 MB. Refused with
`404 NOT_FOUND` unless the deployment sets `cargem.integration.mail-mock.enabled=true` (local only). Response `200`:
the ingestion item. Re-sending the same message (same `Message-ID`) returns the **existing** item with
`replayed: true` and changes nothing (`INT-R-25`). **Amended 2026-12-15:** if that existing item has no lead yet (in
review or failed), the re-send runs it through the pipeline again from the stored original, so an improved parser
can still turn it into a lead; it is never a second item and never a second lead. **Amended 2026-12-15 (`ADR-102`):** a
message the dealership already holds through the **other** connector (read from the Microsoft 365 mailbox, or uploaded
by hand) returns that item with `replayed: true`, so one message is one lead whichever way it arrived.

**Item.** `id`, `state` (`IMPORTED`, `NEEDS_REVIEW`, `FAILED`), `reason` (for review or failure: `UNKNOWN_SENDER`,
`FORWARDED`, `FORMAT_MISMATCH`, `SEVERAL_CUSTOMERS` (the email or phone belongs to more than one customer, so no lead was made and a person adds it or deletes it; `ADR-135`), `EXISTING_CUSTOMER` (no longer set from 2026-12-21, `ADR-135`; on items held before: the email or phone was already a customer's; `ADR-111`, `ADR-133`), `NOTHING_TO_IDENTIFY`, `UNREADABLE`, `TOO_LARGE` (a mailbox message over 15 MB, recorded but not stored, `ADR-102`), `COULD_NOT_PROCESS` (a mailbox message that could not be fetched or stored in three tries, `ADR-168`)), `parserSource` (for example `CARWOW`),
`formatKey` (for example `CARWOW_WEB`), `leadSourceCode` (the lead source used), `leadPublicId`, `leadOutcome`
(`CREATED` or `ATTACHED`), `customerMatch`, `receivedAt`, `replayed`. The list response is
`{"mockEnabled": bool, "items": [...]}`. No item carries the sender's address, the subject or the body: those are
customer data and stay in the stored payload and on the lead's messages; `EP-MAIL-003` shows them for one item, to a
user with `integrations.view`.

**Rules.** The source is decided by the original sender address, never by body text (`INT-R-33`). **Forwarded copies (amended 2026-12-15 after the user's test):** a copy forwarded by staff is read from the
original it quotes (the innermost `From:` … `Subject:` block) when that original's sender is a known source; a forward
of anything else is `NEEDS_REVIEW` `FORWARDED`. A message from an
unknown sender, or one whose layout does not match its sender's format becomes `NEEDS_REVIEW`
and creates no lead (`INT-R-34`, `INT-R-42`). A recognised message goes through the lead capture of `EP-LBC-003`
with channel `EMAIL`: same matching, the same attach to the customer's open lead (`ADR-135`), same source touch, and its text is stored as an
inbound message on the lead (`INT-R-24`, `INT-R-39`, `INT-R-40`). Links in the message are never followed
(`INT-R-37`). Where a parser's source has no active lead source of that code (today `CARWOW`, `CAZOO`), the lead
uses `EMAIL` and the item keeps `parserSource`. **Amended 2026-12-21 (`ADR-136`, `INT-R-49`):** a ClickDealer *"A customer
made a reservation!"* email (`formatKey` `CLICKDEALER_RESERVATION`) is captured the same way, and then its reservation
(registration, amount, date) is recorded on the lead it landed on, which moves forward to Reserved / Deposit (`LEAD-R-35`).
The same happens when such an email is put through **Add as lead** (`EP-MAIL-008`) or tried again; one email is recorded
once. The item and its response do not change.

### 2.7g Internal chat (`EP-CHAT`) — added 2026-12-18 (`ADR-125…127`, [M-CHAT](../product/modules/M-CHAT.md))

Base `/api/v1/chat`. Every query names the caller's dealership; another dealership's conversation, group or person
is `404`, and so is a conversation the caller was never in. There is **no** endpoint that edits or deletes a
message (`ADR-127`): `PUT`, `PATCH` or `DELETE` on a message path is `405`.

| ID | Method and path | Behaviour | Authorisation |
|---|---|---|---|
| EP-CHAT-001 | `GET /people?q=` | Colleagues in the caller's dealership who can chat (active, holding `chat.use`), excluding the caller, filtered by name | `chat.use` |
| EP-CHAT-002 | `GET /conversations?filter=ALL\|PRIVATE\|GROUP\|UNREAD` | The caller's conversations, current and former, newest activity first: name, type, latest message preview and time, unread count, whether the caller has left | `chat.use` |
| EP-CHAT-003 | `POST /conversations/private` | `{userId}`; opens the pair's one private conversation, creating it the first time. `422 CHAT_PERSON_UNAVAILABLE` if the colleague cannot chat | `chat.use` |
| EP-CHAT-004 | `POST /groups` | `{name, description?, memberIds[]}`; the caller becomes its manager. Members must be colleagues who can chat | `chat.create_group` |
| EP-CHAT-005 | `GET /conversations/{id}` | Name, type, description, created by and when, participants (current and former, with manager flag and dates), membership history for groups, and what the caller may do. `404` unless the caller is or was a participant | `chat.use` + participant |
| EP-CHAT-006 | `GET /conversations/{id}/messages?before=&after=&day=&limit=` | At most 100 messages: older than `before`, newer than `after` (polling), or one London `day`; each with sender, time, day and read status. A former participant sees only what was sent before they left | `chat.use` + participant |
| EP-CHAT-007 | `POST /conversations/{id}/messages` | `{body, clientId}`; 1–4000 characters; the same `clientId` twice stores one message. `403 CHAT_NOT_A_MEMBER` for a former participant; `422 CHAT_PERSON_UNAVAILABLE` if the other person of a private conversation can no longer chat | `chat.use` + current participant |
| EP-CHAT-008 | `POST /conversations/{id}/read` | `{lastMessageId}`; moves the caller's read position forward, never back | `chat.use` + participant |
| EP-CHAT-009 | `GET /conversations/{id}/days` | The London days that have messages the caller may see, newest first, with counts | `chat.use` + participant |
| EP-CHAT-010 | `PATCH /groups/{id}` | `{name?, description?, version}`; optimistic lock | `chat.create_group` + group manager |
| EP-CHAT-011 | `PUT /groups/{id}/members/{userId}` | Adds a colleague who can chat (or re-adds a former member) | `chat.create_group` + group manager |
| EP-CHAT-012 | `DELETE /groups/{id}/members/{userId}` | Ends that member's participation (kept as history). The caller may always remove themselves (leave); removing anyone else needs a group manager. `422` if it would leave the group without a manager | `chat.use`; others: `chat.create_group` + group manager |
| EP-CHAT-013 | `PUT /groups/{id}/managers/{userId}` | Makes a current participant who holds `chat.create_group` a manager | `chat.create_group` + group manager |
| EP-CHAT-015 | `POST /conversations/{id}/messages` (multipart) | Parts `body` (optional when files are attached), `clientId`, and `files` (1–5 JPEG, PNG or PDF; 10 MB each, 20 MB together). Message and files are stored in one transaction; images re-encoded. `400 UNSUPPORTED_FILE_TYPE`, `413 FILE_TOO_LARGE`, `422 VALIDATION_FAILED` for more than five (`ADR-131`) | `chat.use` + current participant |
| EP-CHAT-016 | `GET /attachments/{publicId}` | The file, as an attachment with `nosniff` and `no-store`; `404` unless the caller may read its message. Audited `CHAT_ATTACHMENT_OPENED` | `chat.use` + participant |
| EP-CHAT-014 | `GET /unread` | `{total, conversations: [{id, unread}]}` for the sidebar badge and notices | `chat.use` |
| EP-CHAT-020 | `GET /monitor/conversations?type=&person=&group=&day=&page=` | Every conversation of the dealership: type, name or the two people, participants, created, last activity, message count. Read-only | `chat.monitor` |
| EP-CHAT-021 | `GET /monitor/conversations/{id}` | As EP-CHAT-005 for any conversation, including full membership history. Audited `CHAT_CONVERSATION_MONITORED` | `chat.monitor` |
| EP-CHAT-022 | `GET /monitor/conversations/{id}/messages?day=&before=` | Messages in order, with sender and time. Audited `CHAT_CONVERSATION_MONITORED` | `chat.monitor` |
| EP-CHAT-023 | `GET /monitor/search?q=&day=&page=` | Messages containing the words (at least 2 characters), with their conversation. Audited `CHAT_MESSAGES_SEARCHED` | `chat.monitor` |
| EP-CHAT-025 | `GET /monitor/people` | Everyone who ever took part in a conversation of the dealership, by name, for the person filter | `chat.monitor` |
| EP-CHAT-026 | `GET /monitor/attachments/{publicId}` | Any file of the dealership's conversations, as EP-CHAT-016. Audited `CHAT_CONVERSATION_MONITORED` | `chat.monitor` |
| EP-CHAT-024 | `GET /monitor/archives?page=` | The daily archive: each finished day with its conversations and message counts | `chat.monitor` |

### 2.7 Suppliers and purchases

| EP | Method & path | Purpose | Permission |
|---|---|---|---|
| EP-SUP-001 | `GET /suppliers` | List/search suppliers | `suppliers.view` |
| EP-SUP-002 | `GET /suppliers/{publicId}` | Detail | `suppliers.view` |
| EP-SUP-003 | `POST /suppliers` | Create | `suppliers.manage` |
| EP-SUP-004 | `PATCH /suppliers/{publicId}` | Update | `suppliers.manage` |
| EP-PUR-001 | `GET /purchases` | List with filters | `purchases.view` |
| EP-PUR-002 | `GET /purchases/{publicId}` | Detail with lines and files | `purchases.view` |
| EP-PUR-003 | `POST /purchases` | Create header | `purchases.manage` |
| EP-PUR-004 | `PATCH /purchases/{publicId}` | Update DRAFT header | `purchases.manage` |
| EP-PUR-005 | `POST /purchases/{publicId}/submit` | `DRAFT → PENDING_APPROVAL` | `purchases.manage` |
| EP-PUR-006 | `POST /purchases/{publicId}/approve` | Approve | `purchases.approve` |
| EP-PUR-007 | `POST /purchases/{publicId}/cancel` | Cancel DRAFT/PENDING | `purchases.manage` |
| EP-PUR-008 | `POST /purchases/{publicId}/lines` | Add vehicle line | `purchases.manage` |
| EP-PUR-009 | `DELETE /purchases/{publicId}/lines/{lineId}` | Remove line (DRAFT only) | `purchases.manage` |
| EP-PUR-010 | `POST /purchases/{publicId}/files` | Attach invoice | `purchases.manage` |
| EP-COST-001 | `GET /vehicles/{publicId}/costs` | Cost ledger | `inventory.view_cost` |
| EP-COST-002 | `POST /vehicles/{publicId}/costs` | Add manual cost | `purchases.manage` |
| EP-COST-003 | `PATCH /costs/{id}` | Edit manual cost | `purchases.manage` |
| EP-COST-004 | `DELETE /costs/{id}` | Soft-delete manual cost | `purchases.manage` |

**`POST /purchases`**

```json
{
  "supplierId": 3,
  "invoiceNumber": "INV-2026-4417",
  "invoiceDate": "2026-10-01",
  "notes": "Auction invoice, 2 vehicles"
}
```

`409 DUPLICATE_INVOICE` if `(supplierId, invoiceNumber)` exists.

**`POST /purchases/{publicId}/lines`**

```json
{ "vehiclePublicId": "9f2a…", "amount": "12850.00", "vatFlag": "MARGIN", "notes": null }
```

Creates the `PURCHASE_LINE` cost row in the same transaction. `409 VEHICLE_ALREADY_PURCHASED` if a line already exists.

**`GET /vehicles/{publicId}/costs`**

```json
200 OK
{
  "purchasePrice": "12850.00",
  "additionalCosts": "620.00",
  "landedCost": "13470.00",
  "costs": [
    { "id": 91, "category": "PURCHASE", "amount": "12850.00", "sourceType": "PURCHASE_LINE", "sourceId": 14, "incurredOn": "2026-10-01", "description": null },
    { "id": 97, "category": "PREPARATION", "amount": "250.00", "sourceType": "PREPARATION_TASK", "sourceId": 42, "incurredOn": "2026-10-06", "description": "Front brake pads" },
    { "id": 98, "category": "TRANSPORT", "amount": "370.00", "sourceType": "MANUAL", "sourceId": null, "incurredOn": "2026-10-05", "description": "Transporter" }
  ]
}
```

### 2.8 Customers, reservations and sales

| EP | Method & path | Purpose | Permission |
|---|---|---|---|
| EP-CUS-001 | `GET /customers` | Search customers | `customers.view` |
| EP-CUS-002 | `GET /customers/{publicId}` | Detail | `customers.view` |
| EP-CUS-003 | `POST /customers` | Create | `customers.manage` |
| EP-CUS-004 | `PATCH /customers/{publicId}` | Update | `customers.manage` |
| EP-RES-001 | `GET /reservations` | List, filter by status/customer/vehicle | `inventory.reserve` |
| EP-RES-002 | `POST /reservations` | Create (moves vehicle to RESERVED) | `inventory.reserve` |
| EP-RES-003 | `GET /reservations/{publicId}` | Detail | `inventory.reserve` |
| EP-RES-004 | `POST /reservations/{publicId}/cancel` | Cancel and restore status | `inventory.reserve` |
| EP-SAL-001 | `GET /sales` | List with filters | `inventory.sell` |
| EP-SAL-002 | `GET /sales/{publicId}` | Detail | `inventory.sell` |
| EP-SAL-003 | `POST /sales` | Create sale (atomic status change) | `inventory.sell` |
| EP-SAL-004 | `POST /sales/{publicId}/cancel` | Cancel sale | `inventory.sell` |
| EP-SAL-005 | `POST /sales/{publicId}/deliver` | Record delivery | `inventory.sell` |
| EP-SAL-006 | `POST /sales/{publicId}/schedule-delivery` | `SOLD → AWAITING_DELIVERY` | `inventory.sell` |

**`POST /reservations`**

```json
{ "vehiclePublicId": "9f2a…", "customerPublicId": "c8…", "expiresOn": "2026-12-07", "depositAmount": "500.00", "depositReference": "Card 4242", "notes": "Wants delivery after payday" }
```

`201` returns the reservation and the vehicle's new status. Errors: `409 VEHICLE_ALREADY_RESERVED`, `422 VEHICLE_NOT_RESERVABLE`, `422 INVALID_DATE` (expiry in the past).

**`POST /sales`**

```json
{
  "vehiclePublicId": "9f2a…",
  "customerPublicId": "c8…",
  "salePrice": "15495.00",
  "saleType": "RETAIL",
  "paymentStatus": "DEPOSIT_PAID",
  "depositAmount": "500.00",
  "salespersonUserId": 31,
  "approvalId": "ap-7f…",
  "notes": "Part exchange agreed separately"
}
```

```json
201 Created
Location: /api/v1/sales/s-3a…
{
  "publicId": "s-3a…", "saleNumber": "S-2026-000042",
  "vehicle": { "publicId": "9f2a…", "stockId": "CGM-2026-000123", "status": "SOLD" },
  "customer": { "publicId": "c8…", "name": "J. Patel" },
  "saleType": "RETAIL", "salePrice": "15495.00", "salePriceSnapshot": "15495.00",
  "landedCostSnapshot": "13470.00",
  "margin": "2025.00", "marginPct": "13.07",
  "paymentStatus": "DEPOSIT_PAID", "vatScheme": "MARGIN",
  "soldAt": "2026-11-30T10:30:00Z", "deliveredAt": null,
  "salesperson": { "id": 31, "name": "Tom Ellis" },
  "version": 0
}
```

For an actor without `inventory.view_cost`, `landedCostSnapshot` is omitted; without `inventory.view_profit`, `margin` and `marginPct` are omitted; `salePrice` remains visible to sellers.

Below minimum without approval → `422 APPROVAL_REQUIRED` with `shortfall`. Reserved for another customer → `409 VEHICLE_RESERVED_FOR_OTHER_CUSTOMER`. Second concurrent sale → `409 VEHICLE_ALREADY_SOLD`.

**`POST /sales/{publicId}/deliver`**

```json
{ "deliveredOn": "2026-12-02", "deliveryMileage": 41302, "deliveryAddress": "…" }
```

`200` with `status: "DELIVERED"`. Delivery date before `soldAt` → `422 INVALID_DELIVERY_DATE`.

### 2.9 Reports

| EP | Method & path | Purpose | Permission |
|---|---|---|---|
| EP-RPT-001 | `GET /reports` | Reports the actor may run | `reports.view` |
| EP-RPT-002 | `GET /reports/{key}` | Run report (JSON, paginated) | per-report + `reports.view` |
| EP-RPT-003 | `GET /reports/{key}/export` | Export CSV or XLSX | per-report + `reports.export` |

| `key` | Title | Requires |
|---|---|---|
| `stock` | Current stock | `inventory.view` |
| `valuation` | Stock valuation | `inventory.view` + `inventory.view_cost` |
| `status` | Vehicle status | `inventory.view` |
| `ageing` | Ageing inventory | `inventory.view` |
| `acquisition-cost` | Acquisition cost | `purchases.view` + `inventory.view_cost` |
| `preparation` | Vehicle preparation | `inventory.view` |
| `sold` | Sold vehicles | `inventory.sell` (+`inventory.view_profit` for margin columns) |
| `user-activity` | User activity | `audit.view` |

`GET /reports/{key}` parameters: the report's declared filter set (documented per report in the UI spec) plus `page`, `size` (max 200), `from`, `to`.

```json
200 OK
{
  "key": "stock", "title": "Current stock", "generatedAt": "2026-11-30T10:35:00Z",
  "columns": [
    { "key": "stockId", "label": "Stock ID", "type": "string" },
    { "key": "registrationNumber", "label": "VRM", "type": "string" },
    { "key": "landedCost", "label": "Landed cost", "type": "currency" }
  ],
  "data": [ { "stockId": "CGM-2026-000123", "registrationNumber": "AB12 CDE", "landedCost": "13470.00" } ],
  "page": 0, "size": 50, "total": 84, "totalPages": 2,
  "totals": { "landedCost": "1243500.00" }
}
```

`columns` is authoritative: a gated column is absent from `columns`, `data` and `totals`.

**`GET /reports/{key}/export?format=csv`**

```
200 OK
Content-Type: text/csv; charset=utf-8
Content-Disposition: attachment; filename="cargem-stock-2026-11-30.csv"
Cache-Control: private, no-store
```

CSV rules: UTF-8, header row, `,` separator, `\r\n` line endings, quoting per RFC 4180, formula-injection prefix, no totals row unless the report declares one. XLSX uses `format=xlsx` with the same columns and no formulas.

Export limits: 50,000 rows (`report_export_row_cap`), 2 concurrent per user set, 10/hour per user, streaming with `fetchSize=500`.

### 2.10 Audit, settings, notifications, meta

| EP | Method & path | Purpose | Permission |
|---|---|---|---|
| EP-AUD-001 | `GET /audit-logs` | Query audit events | `audit.view` |
| EP-AUD-002 | `GET /audit-logs/{id}` | Event detail | `audit.view` |
| EP-SET-001 | `GET /settings` | List settings (secrets masked) | `settings.view` |
| EP-SET-002 | `PATCH /settings` | Update settings | `settings.manage` |
| EP-NOT-001 | `GET /notifications` | List own notifications | authenticated |
| EP-NOT-002 | `POST /notifications/read` | Mark read (ids or all) | authenticated |
| EP-META-001 | `GET /health` | Health probe (management port) | none (internal) |
| EP-META-002 | `GET /v3/api-docs` | OpenAPI document | non-production only |
| EP-META-003 | `GET /lookups/roles` | Role options for forms | `users.view` or `users.manage` |

**`GET /audit-logs`** parameters: `actorUserId, action, entityType, entityId, vehicleId, outcome, from, to, page, size, sort` (default `occurredAt,desc`).

**`PATCH /settings`**

```json
{ "ageing_threshold_days": 45, "min_publication_images": 4 }
```

Secrets are write-only: sending `smtp.password` stores/forwards it but `GET /settings` returns `"••••••••"`.

### 2.11 Third-party lead intake (`/integration`) — added 2026-12-10, **backend implemented**

Authentication for this family is an **API key**, not a session: `Authorization: Bearer cgk_live_…` or
`cgk_test_…`. The path runs on a separate stateless chain; a session cookie is ignored. Full contract, field
rules, limits and sandbox behaviour are in [M-LEAD-INTAKE-API](../product/modules/M-LEAD-INTAKE-API.md).

| EP | Method and path | Scope | Success | Notes |
|---|---|---|---|---|
| `EP-INT-001` | `POST /api/v1/integration/leads` | `leads:write` | `201`, or `200` on replay | Creates one lead; `externalRef` unique per client; `Idempotency-Key` optional |
| `EP-INT-002` | `GET /api/v1/integration/leads/{externalRef}` | `leads:read` | `200` | Scoped to the calling client; another client's reference is `404` |
| `EP-INT-003` | `GET /api/v1/integration/health` | any valid key | `200` | Proves authentication and routing only |
| `EP-INT-004` | `POST /api/v1/integration/sandbox/reset` | session + `integrations.manage` | `204` | Administrator-only; clears that client's sandbox data |

Errors use the same `application/problem+json` envelope and stable codes as §1.1–1.2. Rate limit: `429` with
`Retry-After`. The API is **disabled until a client is provisioned** (`ADR-092`).

## 3. DTO field gating summary

| Endpoint family | Requires `inventory.view_cost` | Requires `inventory.view_profit` |
|---|---|---|
| `GET /vehicles`, `GET /vehicles/{id}` | `purchasePrice`, `additionalCosts`, `landedCost`, `minSellingPrice`, `commercial.*` cost keys | `expectedMargin`, `expectedMarginPct` |
| `GET /vehicles/{id}/costs` | entire endpoint (403 without) | — |
| `GET /dashboard/*` | purchase value, landed capital, average purchase price cards | margin and realised profit cards |
| `GET /reports/*` | valuation, acquisition-cost; cost columns in stock | margin columns in sold; profit totals |
| `GET /sales/*` | `landedCostSnapshot` | `margin`, `marginPct` |
| `GET /purchases/*` | line amounts and totals (403 on detail without `purchases.view` at all) | — |

Gated keys are **omitted**, not nulled. This is asserted by contract tests for every role in the matrix.

## 4. Pagination, filtering and sorting contracts

- `total` is the count of the same filtered query, computed with a separate `COUNT(*)` over the same predicates, never by loading rows.
- Requests with `size > 100` (or `> 200` for reports) return `422 MAX_PAGE_SIZE_EXCEEDED`.
- Sorting by a field not in the endpoint whitelist returns `422 INVALID_SORT_FIELD` naming the allowed set.
- Multi-value params are OR-ed within a parameter, AND-ed across parameters.
- Date ranges are inclusive of both bounds; `from > to` returns `422 INVALID_RANGE`.
- Free-text `q` is trimmed, lowercased for matching, and limited to 100 characters; longer input returns `422 VALIDATION_FAILED`.

## 5. Validation rules (shared)

| Field group | Rule |
|---|---|
| Registration number | 1–8 alphanumeric after normalisation; UK format not enforced (imports may vary) |
| VIN | Exactly 17 chars, alphanumeric excluding I, O, Q (warn, not block, to allow legacy imports); uppercased |
| Milage (`mileage`) | 0..2,000,000 |
| Year | 1900..current+1 |
| Engine cc | 50..10,000 (nullable) |
| Prices | ≥ 0, ≤ 99,999,999.99, scale ≤ 2 |
| Percentage | 0..100, scale ≤ 2 |
| Dates | Business dates not in the future where they denote an event that has occurred (acquisition, arrival, delivery, inspection) |
| Email | RFC 5322 practical validation; ≤ 254 chars; lowercased for storage comparison |
| Password | §SECURITY_DESIGN 3.3 |
| Phone | Optional; 7–20 characters, digits plus `+ - ( ) space` |
| Notes / free text | Max lengths per column in ERD; HTML is stored as text and rendered as text |

## 6. Rate limits and throttling responses

Per SECURITY_DESIGN §9. A throttled response is:

```
429 Too Many Requests
Retry-After: 60
Content-Type: application/problem+json

{ "type": "…/rate-limited", "title": "Too many requests", "status": 429,
  "code": "RATE_LIMITED", "detail": "Try again in 60 seconds.", "requestId": "…", "timestamp": "…" }
```

## 7. OpenAPI and client generation

- `springdoc-openapi` generates `/v3/api-docs` from annotated controllers and DTOs.
- Every operation documents `@Operation(summary, description)` and every error response via `@ApiResponse`.
- CI runs `openapi-generator` (typescript-fetch) into `apps/web/src/generated/` and fails if the generated output differs from the committed client (`--fail-on-warnings` plus a diff check).
- Contract tests assert: every endpoint has a permission, every documented status code is produced by a test, and no response schema contains a gated field without a documented condition.

## 8. API versioning and change policy

| Change | Version impact |
|---|---|
| Additive field, new endpoint, new optional parameter | Minor, no version bump |
| Remove/rename field, change type, change error code, tighten validation | Breaking — requires `v2` or a deprecation window with `Sunset` header |
| New enum value in a response | Announce in release notes; clients must tolerate unknown values |
| New enum value accepted in a request | Minor |

Rules: error `code` strings are part of the contract and are never reused with a different meaning; a field documented as gated may not become always-present without a version review.

## 9. Endpoint count and coverage

| Group | Endpoints |
|---|---|
| Auth | 11 |
| Users & roles & permissions | 14 |
| Dashboard | 4 |
| Vehicles & lifecycle | 11 |
| Inspections & preparation | 11 |
| Media & files | 6 |
| **Documents, templates & signature** | **32** |
| **CRM activities** | **11** |
| **Pipeline & queue** | **7** |
| **CRM configuration** | **12** |
| **Integration & ingestion** | **17** |
| **Lead lifecycle & conversion** | **7** |
| **Lead board and capture, as built (`EP-LBC`)** | **37** |
| Suppliers & purchases & costs | 18 |
| Customers, reservations, sales | 22 |
| Reports | 3 |
| **CRM sales reports (`EP-CRPT`)** | **5** |
| **Sales teams and staff leave (`EP-TEAM`, `EP-LEAVE`)** | **11** |
| **Address lookup (`EP-ADDR`)** | **1** |
| **Internal chat (`EP-CHAT`)** | **23** |
| **Lead API gateway (`EP-GW`)** | **3** |
| **WhatsApp connection and chats (`EP-WA`)** | **18** |
| Audit, settings, notifications, meta | 9 |
| **Total** | **300** |

**Changed 2026-12-17 (customer documents, Phases 3 and 4 as built):** `EP-DOC-017`, `023…026` and `EP-FILE-005` built;
`EP-DOC-028` (staff copy of an issued document), `EP-DOC-029` (uploads for a customer) and `EP-DOC-030` (cancel a
request) added, **227 → 230**. `EP-DOC-026` now names the approved `documents.verify` (`ADR-124`).

**Changed 2026-12-17 (customer documents, IDD signing):** `EP-DOC-022` built and specified (`ADR-123`); the IDD may be
acknowledged or signed, as its template says. Count unchanged.

**Changed 2026-12-17 (customer documents, Phase 2 as built):** `EP-DOC-027` (the lead's documents card) added,
**225 → 226**. `EP-DOC-020/021` answer every unknown, revoked, expired or cancelled link with the same
`INVALID_TOKEN` (400); `EP-DOC-019` refuses with `IDD_NOT_ACKNOWLEDGED` (422).

**Changed 2026-12-17 (customer documents):** `EP-DOC-013…026` (IDD, template messages, finance tracker, public
customer links, document requests and uploads — M-CUSTOMER-DOCUMENTS), **211 → 225**.

**Changed 2026-12-15 (M1 phase 4):** `EP-MAIL-001/002` (email intake) added to integration and ingestion, **158 → 160**. Then `EP-MAIL-003/004` (detail, retry), **160 → 162**. Then the as-built lead endpoints of
§2.7d got their own IDs (`EP-LBC-001…007`; six existed but shared `EP-LEAD` IDs, so they were not counted),
**162 → 169**. Then `EP-AUTH-015` and `EP-LBC-008…010` (after the phase 5 test), **169 → 173**. Then `EP-MAIL-005/006` (the Microsoft 365 mailbox reader, `ADR-102`), **173 → 175**. Then `EP-LBC-011…013` (automatic assignment, `ADR-103`), **175 → 178**. Then `EP-CUST-003…005` (editing customers, extra contacts, `ADR-104`), **178 → 181**. Then `EP-LBC-014/015` (default Leads view, `ADR-105`), **181 → 183**. Then `EP-LBC-017/018` (quiet lead sources, `ADR-107`), **184 → 186**. Then `EP-CRPT-001…005` (sales reports, `ADR-108`), **186 → 191**. Then `EP-LBC-019` (source weight, `ADR-053`), **191 → 192**. Then `EP-CUST-006` (customer change history), **192 → 193**. Then `EP-MAIL-007/008` (Delete and Add as lead, `ADR-109`), **193 → 195**. Then `EP-TEAM-001…005` and `EP-LEAVE-001…006` (teams and leave, `ADR-110`), **195 → 206**. Then `EP-ADDR-001` (postcode lookup, `ADR-114`), **206 → 207**. Then `EP-LBC-020` (a customer for a lead without one, `ADR-115`), **207 → 208**. Then `EP-LBC-021/022` (48-hour review, `ADR-118`) and `EP-CUST-007` (customer assignment history, `ADR-116`), **208 → 211**. Then `EP-LBC-023` (the inbox, client 17 Dec), **+1**. Then `EP-LBC-024` (the assignment notice, client 18 Dec), **+1**. Then `EP-LBC-025` (lost leads for the list, client 21 Dec), **+1**. Then `EP-GW-001…003` (the lead API gateway, `ADR-132`), **+3**, total **262**. Then `EP-LBC-026/027` (registrations on a lead, `ADR-134`), **+2**, and `EP-LBC-028` (a customer's earlier enquiries, `ADR-135`), **+1**, total **265**. Then `EP-ACT-006…011` (Schedule and the diary, `ADR-137`), **+6**, total **271**. Then `EP-ACT-012` (a booking's kept edits, `ADR-139`), **+1**, total **272**. Then `EP-LBC-029/030` and `EP-CUST-010` (`ADR-142`), **+3**, total **275**. Then `EP-LBC-031/032` (stage targets in clock hours, `ADR-143`), **+2**, total **277**. Then `EP-LBC-033` (correct a typed deposit, `ADR-146`), **+1**, total **278**. Then `EP-LBC-034…036` (temperature and quiet leads, `ADR-149`, `ADR-150`), **+3**, total **281**. Then `EP-WA-001…003` (the WhatsApp connection, `ADR-160`), **+3**, total **284**. Then `EP-WA-004…014` (WhatsApp chats and the number at Meta, `ADR-161`), **+11**, total **295**. Then `EP-LBC-037` (take a deposit off a lead, `ADR-162`), **+1**, total **296**. Then `EP-WA-015…019` (WhatsApp Intake, `ADR-170`) in place of number 8, the list of waiting chats, **+4**, total **300**. `EP-MAIL-001` gained `category=FINANCE|OTHER` (`ADR-113`). Before that, `EP-LBC-016` (My day, `ADR-106`), **183 → 184**; `EP-ACT-001…005` were already counted.

**Changed 2026-12-06:** documents (+12), CRM activities (+5) and pipeline/queue (+7) were added by
`ADR-064`/`065`/`066`. The total moved from 100 to **124**, measured from the tables rather than derived.

Every endpoint above carries an explicit permission or is public-by-design (login, forgot/reset password, accept invitation, CSRF bootstrap, health, the WhatsApp webhook under Meta's signature, OpenAPI in non-production).
