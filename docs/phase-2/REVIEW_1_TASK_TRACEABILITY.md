# Review 1 Assigned Tasks — Traceability Matrix

**Official Review 1 Faculty Task Traceability Status:** **BLOCKED — AWAITING OFFICIAL FACULTY TASK LIST**

---

## 1. Repository Audit Finding

A thorough search of the entire repository (`main` branch, `phase-2` branch, full `git log --all`, `docs/`, `README.md`, and workspace files) was conducted to locate any official university Review 1 assigned task list or faculty evaluation sheet.

- **Result:** No official Review 1 assigned task sheet exists in this repository or its Git history.
- **Compliance Rule:** Official faculty Review 1 tasks have **NOT** been invented or extrapolated. Rubric Criterion 5 remains strictly **BLOCKED** until the faculty-issued Review 1 task sheet is provided.

---

## 2. Official Review 1 Assigned Tasks Template (Awaiting Faculty Input)

Once the official Review 1 task sheet is supplied, map each faculty-assigned task directly into this table:

| Official Task ID | Faculty-Assigned Review 1 Requirement | Implementation File(s) | API Endpoint(s) | Frontend Screen(s) | Automated Test(s) | Verification Status | Git Commit Ref |
| --- | --- | --- | --- | --- | --- | --- | --- |
| R1-T1 | *(Awaiting official faculty Review 1 task sheet)* | — | — | — | — | **BLOCKED** | — |

---

## 3. Provisional Phase 1 Functional Baseline Matrix (NOT Official Faculty Tasks)

> **Explicit Distinction:** The table below documents **implemented Phase 1 capabilities verified from the repository's `main` branch and `README.md` baseline**, and how they were preserved and hardened in Phase 2. This is a **provisional engineering baseline matrix** and **does NOT substitute for official faculty-assigned Review 1 tasks**.

| Provisional ID | Implemented Phase 1 Capability (Verified in Repo) | Primary Service / Files | Phase 2 Hardening & Verification | Status |
| --- | --- | --- | --- | --- |
| P1-F01 | Prosumer/Buyer Registration & BCrypt Login with JWT | `prosumer-service/.../AuthService.java`, `JwtService.java` | Exact `HS256` + `iss`/`aud` enforcement, `JavaTimeModule` 401 fix, `ProsumerJwtAuthenticationFilterTest` | **VERIFIED** |
| P1-F02 | Four-Role RBAC (`ADMIN`, `OPERATOR`, `PROSUMER`, `BUYER`) & Admin Audit Logging | `prosumer-service/.../ProsumerController.java`, `AuditLogService.java`, `*/AccessGuard.java` | Header-spoofing stripping at Gateway + downstream services, `AccessGuardTest`, live RBAC checks | **VERIFIED** |
| P1-F03 | Smart-Meter Energy Telemetry Submission & Surplus Computation | `telemetry-service/.../TelemetryController.java`, `TelemetryService.java` | Config Server integration, exact `HS256`/`aud` filter tests, `TelemetryControllerTest` + `TelemetryServiceTest` | **VERIFIED** |
| P1-F04 | P2P Energy Sell Listings, Order Matching & Partial Fills | `matching-service/.../MatchingController.java`, `MatchingEngine.java`, `ListingService.java` | Spring Cloud Contract provider tests (7), `ListingServiceTest`, 2-instance round-robin LB verified live | **VERIFIED** |
| P1-F05 | Trade State Machine (`MATCHED -> TRANSFER -> SETTLING -> SETTLED / CANCELLED`) | `matching-service/.../TradeService.java` | Split-brain stale `SETTLING` lease verification via `SettlementVerificationClient`, `TradeStateTransitionTest` | **VERIFIED** |
| P1-F06 | Simulated INR Wallet & Double-Entry Ledger (`FOR UPDATE` Locking) | `settlement-service/.../WalletService.java`, `WalletController.java` | Multi-threaded PostgreSQL concurrent debit test, precision/rounding test, `WalletControllerTest` | **VERIFIED** |
| P1-F07 | Atomic Settlement with Transactional Outbox & SHA-256 Integrity Verification | `settlement-service/.../SettlementService.java`, `SettlementOutboxProcessor.java`, `TransactionHashGenerator.java` | Concurrent lock-revert race fix, 4-thread race test, restart recovery test, 7 consumer contract tests | **VERIFIED** |
| P1-F08 | Eureka Service Discovery & Spring Cloud Gateway (`lb://`) | `eureka-server/`, `api-gateway/` | Dedicated `config-server:8888`, Caffeine LB cache, `SecurityHeadersFilter`, `/actuator/gateway` lockdown | **VERIFIED** |
| P1-F09 | Role-Specific React + TypeScript + Tailwind SPA (4 Consoles) | `ecogrid-frontend/src/pages/{admin,operator,prosumer,buyer}/` | Session/401 hardening, mobile responsive drawer, `PROCESSING` status visibility, 17 unit + 6 Playwright E2E tests | **VERIFIED** |

---

## 4. Phase 2 Commit Reference (For Fast Faculty Task Mapping)

- `8108ccc` — Baseline audit & preservation (`docs/phase-2/BASELINE_AUDIT.md`)
- `082e022` — Spring Cloud Config Server (`config-server:8888`) & Config Client integration
- `a022a8a` — JWT hardening, `JavaTimeModule` 401 fixes, Gateway security headers, actuator lockdown, sanitized DB diagnostics
- `ae685c9` — Settlement concurrent lock-revert race fix & stale `SETTLING` split-brain verification
- `fb77fa6` — Frontend auth/session hardening, unit tests, and npm high-vulnerability remediation
- `86d8548` — Spring Cloud Contract verification (14 tests), JaCoCo 0.8.12 aggregate reporting, expanded tests
- `7d571c8` — Docker Compose, startup/shutdown & 2-instance LB scripts, Postman collection, CI gates
- `e43ab94` — Phase 2 documentation suite and captured live evidence
- `c0aa31f` — Cleanup of unused test import and markdownlint compliance
- *(Final Audit commits on `phase-2` — exact `HS256` + `aud` enforcement, concurrency/branch coverage expansion to 89.6% line / 80.3% branch, frontend responsive/outbox fixes, Playwright CI job, and `FINAL_ACCEPTANCE_REPORT.md`)*
