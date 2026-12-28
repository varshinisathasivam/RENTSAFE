# RENTSAFE Backend Security & Deployment Guide

This guide documents the security controls implemented across the backend (PRs #16–#54) and the exact steps required to run the service safely in production.

## 1. Production Deployment (Docker)

Build and run from `backend/`:

```bash
docker build -t rentsafe-backend:0.1.0 ./backend
docker run --rm -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=prod \
  -e JWT_SECRET="<base64-encoded-256-bit-or-larger-secret>" \
  -e CORS_ALLOWED_ORIGINS="https://app.example.com" \
  -e EVIDENCE_STORAGE_DIR="/var/lib/rentsafe/evidence" \
  -v rentsafe_evidence:/var/lib/rentsafe/evidence \
  rentsafe-backend:0.1.0
```

- Runs as non-root user `rentsafe` (`eclipse-temurin:17-jre-alpine`).
- Graceful shutdown is enabled (`timeout-per-shutdown-phase: 20s`).
- `allow-ephemeral-secret` is `false` in `application-prod.yml` — startup fails fast if `JWT_SECRET` is missing or weak.
- Container health check probes `/actuator/health`, which includes the `evidenceStorage` indicator (reports `DOWN` if the evidence directory is missing or not writable, without exposing host paths).

## 2. Implemented Security Controls

- **Stateless JWT & Password Security:** BCrypt password hashing, JJWT `0.12.6`, atomic token revocation (`TokenRevocationService`), single-use SHA-256 hashed password reset tokens that invalidate all prior reset tokens for the user on new request or completion.
- **Role-Based & Live Ownership Authorization:** Derived `ownerId`/`tenantId`/`securityDeposit` from backend records; **live `Property.managerId()` checks** enforced consistently across Properties (only Owner/Admin may reassign `managerId`), Rentals, Rental Agreements, Tenant Directory, Maintenance, Inspections, Evidence, Deposit Claims, Deposit Settlements, and Reports.
- **Anti-Impersonation & Privacy:** Only the actual tenant/owner may sign agreements, acknowledge inspections, or submit tenant responses on claims/settlements. Tenant phone numbers are masked when `sharePhoneWithCounterparty` is `false`. Cross-user notification lookups and inaccessible tenant lookups return consistent `404` responses.
- **URL, File & CSV Safety:** `http`/`https`-only validation for `avatarUrl`, property `imageUrl`/`PropertyImageMetadata.url`, and maintenance `imageUrl`. Evidence uploads validate magic bytes (JPEG/PNG/WebP/GIF), enforce a 10 MB limit (`413`), generate server-side UUID keys with path-traversal guards, compute SHA-256 hashes, and reject SVG/HTML/script/Base64 payloads. CSV exports neutralize spreadsheet formula injection (`=`, `+`, `-`, `@`, `\t`, `\r`).
- **HTTP Hardening & Observability:** `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, `Permissions-Policy: camera=(), microphone=(), geolocation=()`, validated `X-Request-Id` correlation header with `MDC` cleanup, and CORS allowing/exposing `X-Request-Id` and `Content-Disposition`.
- **Error Handling & Audit Trail:** `GlobalExceptionHandler` maps validation, `IllegalArgumentException`, malformed JSON, missing/mismatched params, `405`, `409`, `413`, and unexpected errors without leaking stack traces or secrets. Audit logs are append-only and `ADMIN`-only.

## 3. Pre-Production Checklist (External Dependencies)

- [ ] **Database Integration (Teammate 2):** Swap the 11 `InMemory*Repository` beans for persistent adapters once the confirmed database engine, DDL, foreign keys, uniqueness constraints, and migrations are delivered.
- [ ] **TLS / Reverse Proxy:** Terminate HTTPS in front of port `8080` and set `X-Forwarded-*` headers (`forward-headers-strategy: framework` is enabled in `prod`).
- [ ] **Secrets Management:** Inject `JWT_SECRET` and future DB credentials via a secret manager or CI/CD environment variables — never commit secrets.
- [ ] **Distributed Token Revocation & Reset Tokens:** Move `TokenRevocationService` and password reset token storage to the shared DB or Redis when scaling past a single instance.
- [ ] **Evidence Storage:** Replace `LocalEvidenceStorageService` with object storage + resized thumbnail generation for multi-instance production deployments.
