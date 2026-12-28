# RENTSAFE Backend REST API Reference

Base URL (local dev): `http://localhost:8080`  
Stack: Java 17 · Spring Boot `3.4.3` · Maven · Spring Security (stateless JWT)

## 1. Authentication, Envelopes & Headers

- **Authentication header:** `Authorization: Bearer <jwt>` (required on all endpoints except `/api/v1/health`, `/actuator/health`, `/actuator/info`, and `/api/v1/auth/{register,login,forgot-password,reset-password}`).
- **Correlation header:** `X-Request-Id` — accepted if matching `^[A-Za-z0-9._-]{1,64}$`, otherwise regenerated as a UUID and echoed on every response.
- **Security headers:** `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy: camera=(), microphone=(), geolocation=()`.
- **Standard response envelope (`ApiResponse<T>`):**
  ```json
  { "success": true, "data": {}, "message": "Optional status text" }
  ```
- **Standard pagination envelope (`PagedResponse<T>`):**
  ```json
  {
    "items": [],
    "page": 0,
    "size": 20,
    "totalElements": 0,
    "totalPages": 0,
    "sortBy": "updatedAt",
    "sortDir": "desc"
  }
  ```
- **Error HTTP status codes:** `400` validation/bad request, `401` unauthenticated, `403` forbidden, `404` not found, `405` method not allowed, `409` conflict/lifecycle lock, `413` upload > 10 MB, `500` unexpected error (no stack trace leaked).

---

## 2. Endpoints by Module (15 Controllers)

### Health & Auth
| Method | Path | Access | Notes |
|---|---|---|---|
| `GET` | `/api/v1/health` | Public | Backend health check |
| `POST` | `/api/v1/auth/register` | Public | Register user (`owner`, `manager`, `tenant`) |
| `POST` | `/api/v1/auth/login` | Public | Authenticate and issue JWT |
| `POST` | `/api/v1/auth/logout` | Authenticated | Revoke current JWT |
| `POST` | `/api/v1/auth/forgot-password` | Public | Initiate demo reset flow |
| `POST` | `/api/v1/auth/reset-password` | Public | Complete password reset |
| `GET` | `/api/v1/users/me` | Authenticated | Current user profile |
| `PATCH` | `/api/v1/users/me` | Authenticated | Update profile/preferences/privacy |
| `POST` | `/api/v1/users/me/change-password` | Authenticated | Change password |
| `GET` | `/api/v1/users` | Authenticated | Role-scoped user directory |

### Properties, Rentals, Agreements & Tenants
| Method | Path | Access | Notes |
|---|---|---|---|
| `POST` | `/api/v1/properties` | Owner / Manager / Admin | `ownerId` derived from JWT |
| `GET` | `/api/v1/properties` | Authenticated | Search, filter, sort, paginate |
| `GET` | `/api/v1/properties/{id}` | Authenticated | Property details |
| `PUT` / `PATCH` | `/api/v1/properties/{id}` | Authorized owner/manager/admin | Update property |
| `DELETE` | `/api/v1/properties/{id}` | Authorized owner/admin | Delete property |
| `POST` | `/api/v1/rentals` | Owner / Assigned Manager / Admin | Prevents duplicate active property+unit |
| `GET` | `/api/v1/rentals` | Role-scoped | Live `Property.managerId()` enforced |
| `GET` | `/api/v1/rentals/deposits/total` | Role-scoped | `ActiveDepositSummaryDto` |
| `GET` | `/api/v1/rentals/{id}` | Role-scoped | Single rental |
| `PUT` / `PATCH` | `/api/v1/rentals/{id}` | Authorized | Cannot reopen `Ended` rentals |
| `POST` | `/api/v1/rentals/{id}/end` | Authorized | Mark rental `Ended` |
| `POST` | `/api/v1/agreements` | Owner / Assigned Manager / Admin | Draft agreement |
| `GET` | `/api/v1/agreements` | Role-scoped | List agreements |
| `GET` | `/api/v1/agreements/{id}` | Role-scoped | Single agreement |
| `PUT` / `DELETE` | `/api/v1/agreements/{id}` | Authorized | `Draft` only |
| `POST` | `/api/v1/agreements/{id}/submit` | Authorized | Submit for signature |
| `POST` | `/api/v1/agreements/{id}/sign` | Tenant / Owner only | Demo signature (`isDemoRecord = true`) |
| `GET` | `/api/v1/tenants` | Role-scoped | Read-only; phone masked per privacy |
| `GET` | `/api/v1/tenants/{id}` | Role-scoped / Self / Admin | Consistent `404` when inaccessible |

### Maintenance, Notifications & Audit Logs
| Method | Path | Access | Notes |
|---|---|---|---|
| `POST` | `/api/v1/maintenance` | Tenant (active rental) / Owner / Mgr / Admin | `imageUrl` HTTP(S) <= 500 chars |
| `GET` | `/api/v1/maintenance` | Role-scoped | Filter, search, sort, paginate |
| `GET` | `/api/v1/maintenance/{id}` | Role-scoped | Live `Property.managerId()` |
| `PATCH` | `/api/v1/maintenance/{id}/status` | Owner / Live Mgr / Admin | `Completed`/`Rejected` are terminal |
| `POST` | `/api/v1/maintenance/{id}/comments` | Participant | Cannot reopen request |
| `GET` | `/api/v1/notifications` | Self | Per-user isolated |
| `GET` | `/api/v1/notifications/unread-count` | Self | Unread count |
| `PATCH` | `/api/v1/notifications/{id}/read` | Self | Mark one read |
| `PATCH` | `/api/v1/notifications/read-all` | Self | Mark all read |
| `DELETE` | `/api/v1/notifications/{id}` | Self | Delete own notification |
| `GET` | `/api/v1/audit-logs` | `ADMIN` only | Append-only; mutations return `405` |
| `GET` | `/api/v1/audit-logs/{id}` | `ADMIN` only | Single audit entry |

### Inspections & Evidence
| Method | Path | Access | Notes |
|---|---|---|---|
| `POST` | `/api/v1/inspections` | Owner / Live Mgr / Admin | Move-In / Move-Out |
| `GET` | `/api/v1/inspections` | Role-scoped | Filter & paginate |
| `GET` | `/api/v1/inspections/summary` | Role-scoped | Status counts |
| `GET` | `/api/v1/inspections/{id}` | Role-scoped | Single inspection |
| `PUT` / `PATCH` | `/api/v1/inspections/{id}` | Authorized | Resets acks on content edit; locked when `Acknowledged` |
| `POST` | `/api/v1/inspections/{id}/rooms/{roomId}/items` | Authorized | Duplicate ID rejected |
| `PATCH` | `/api/v1/inspections/{id}/rooms/{roomId}/items/{itemId}` | Authorized | Locked when `Acknowledged` |
| `POST` | `/api/v1/inspections/{id}/acknowledgements` | Tenant / Owner only | Demo record (`isDemoRecord = true`) |
| `POST` | `/api/v1/evidence` | Role-scoped | Multipart, magic bytes, 10 MB max, SHA-256 |
| `GET` | `/api/v1/evidence` | Role-scoped | Filter & paginate |
| `GET` | `/api/v1/evidence/{id}` | Role-scoped | Metadata |
| `GET` | `/api/v1/evidence/{id}/original` | Role-scoped | Exact original bytes (`nosniff`) |
| `GET` | `/api/v1/evidence/{id}/preview` | Role-scoped | Currently byte-identical separate copy |
| `DELETE` | `/api/v1/evidence/{id}` | Live Mgr / Admin | Reason required; safe cleanup |

### Deposit Claims, Settlements & Reports
| Method | Path | Access | Notes |
|---|---|---|---|
| `GET` | `/api/v1/deposits/claims` | Role-scoped | Filter by `rentalId`, `propertyId`, `status` |
| `GET` | `/api/v1/deposits/claims/{id}` | Role-scoped | Single claim |
| `GET` | `/api/v1/deposits/rentals/{rentalId}/summary` | Role-scoped | `RentalDepositSummaryDto` |
| `POST` | `/api/v1/deposits/claims` | Owner / Live Mgr / Admin | `BigDecimal`, ceiling check, `evidenceIds` only |
| `PATCH` | `/api/v1/deposits/claims/{id}` | Authorized | Blocked when `Settled` |
| `POST` | `/api/v1/deposits/claims/{id}/tenant-response` | Assigned Tenant only | `Approved` / `Disputed` (reason required) |
| `PATCH` | `/api/v1/deposits/claims/{id}/status` | Authorized | `Settled` is terminal |
| `DELETE` | `/api/v1/deposits/claims/{id}` | Authorized | Blocked when `Settled` |
| `GET` | `/api/v1/settlements` | Role-scoped | `Draft`, `Pending Tenant Review`, `In Dispute`, `Finalized` |
| `GET` | `/api/v1/settlements/{id}` | Role-scoped | Includes `SettlementTotalsDto` |
| `POST` | `/api/v1/settlements` | Owner / Live Mgr / Admin | Max 1 non-finalized per rental; `isDemoRecord = true` |
| `POST` | `/api/v1/settlements/{id}/deductions` | Authorized | `evidenceIds` only (no Base64) |
| `PATCH` / `DELETE` | `/api/v1/settlements/{id}/deductions/{deductionId}` | Authorized | Blocked when `Finalized` |
| `POST` | `/api/v1/settlements/{id}/submit` | Authorized | `Draft` → `Pending Tenant Review` |
| `POST` | `/api/v1/settlements/{id}/deductions/{deductionId}/tenant-response` | Assigned Tenant only | Blocked when `Resolved` or `Finalized` |
| `POST` | `/api/v1/settlements/{id}/deductions/{deductionId}/owner-response` | Authorized | Only on `Disputed` / `Owner Responded` |
| `POST` | `/api/v1/settlements/{id}/deductions/{deductionId}/resolve` | Authorized | Blocked when `Finalized` |
| `POST` | `/api/v1/settlements/{id}/finalize` | Authorized | Blocked while active disputes exist |
| `GET` | `/api/v1/reports/dashboard` | Role-scoped | Claims & settlements kept separate |
| `GET` | `/api/v1/reports/inspections/summary` | Role-scoped | Date-range filterable |
| `GET` | `/api/v1/reports/inspections/{id}/breakdown` | Role-scoped | Room condition & completion % |
| `GET` | `/api/v1/reports/comparisons` | Role-scoped | Move-In vs Move-Out condition diff |
| `GET` | `/api/v1/reports/deposits/summary` | Role-scoped | Separate claim & settlement aggregates |
| `GET` | `/api/v1/reports/export/csv?kind=...` | Role-scoped | Formula-injection safe CSV (`nosniff`) |

---

## 3. Environment Variables
| Variable | Default (dev) | Required in Prod |
|---|---|---|
| `SERVER_PORT` | `8080` | Optional |
| `JWT_SECRET` | *(ephemeral in dev only)* | **Yes** (Base64, 256-bit+) |
| `JWT_ISSUER` | `rentsafe-backend` | Optional |
| `JWT_EXPIRATION_SECONDS` | `3600` | Optional |
| `PASSWORD_RESET_EXPIRATION_MINUTES` | `30` | Optional |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://localhost:3000` | **Yes** |
| `EVIDENCE_STORAGE_DIR` | `${java.io.tmpdir}/rentsafe-evidence` | **Yes** |

---

## 4. Database Integration Contract (Pending Teammate 2)

No database schema, SQL, Prisma, Flyway, or Liquibase files are present yet. All persistence is cleanly abstracted behind **11 repository interfaces**:

1. `UserRepository`
2. `PropertyRepository`
3. `RentalRepository`
4. `RentalAgreementRepository`
5. `MaintenanceRepository`
6. `NotificationRepository`
7. `AuditLogRepository`
8. `InspectionRepository`
9. `EvidenceRepository`
10. `DepositClaimRepository`
11. `DepositSettlementRepository`

Once Teammate 2 delivers the confirmed engine, DDL, foreign keys, unique constraints, and migrations, implement persistent adapters behind these interfaces without modifying existing service contracts or teammate schema files.
