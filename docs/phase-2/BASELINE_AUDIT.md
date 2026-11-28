# EcoGrid P2P — Phase 2 Baseline Audit

**Date:** 2026-11-28  
**Branch:** `phase-2` (branched from commit `50bfb3b`)  
**Workspace:** `/Users/gouravkarumudi/Documents/Documents - Gourav’s MacBook Air/UNI/3-1/ecogrid-p2p`

---

## 1. Environment & Toolchain Inventory

| Component | Observed Version | Notes |
| --- | --- | --- |
| Local JVM | OpenJDK 21.0.12.1 (Homebrew, aarch64) | Compiles with `<maven.compiler.release>17</maven.compiler.release>` |
| Maven | Apache Maven 3.9.14 | Reactor with 6 modules (7 after adding `config-server`) |
| Spring Boot | 3.3.4 | `spring-boot-starter-parent` |
| Spring Cloud | 2023.0.3 | `spring-cloud-dependencies` BOM |
| JJWT | 0.12.6 | HS256 JWT signing & verification |
| Springdoc OpenAPI | 2.6.0 | WebMVC UI (services) + WebFlux UI (gateway aggregation) |
| Node.js / npm | v24.4.1 / 11.5.1 | Native `node:test` runner for unit tests |
| React / Vite / TS | React 18.3.1 / Vite 6.4.3 / TypeScript 5.7.2 | Tailwind CSS 3.4.17, Playwright 1.65.1 |
| PostgreSQL | PostgreSQL 18 (local `localhost:5432`, DB `ecogrid_p2p`) | Active and serving all 9 EcoGrid tables |
| Docker CLI | Not installed in local PATH | `docker-compose.yml` maintained and YAML-validated; live runtime verified natively via Maven/JARs |

---

## 2. Baseline Test Execution Results (2026-11-28)

Executed `mvn test -B` and frontend `npm run lint && npm test && npm run build`:

| Module | Passed | Failed | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| `eureka-server` | 1 | 0 | 0 | 0 |
| `api-gateway` | 25 | 0 | 0 | 0 |
| `prosumer-service` | 36 | 0 | 0 | 0 |
| `telemetry-service` | 24 | 0 | 0 | 0 |
| `matching-service` | 52 | 0 | 0 | 0 |
| `settlement-service` | 38 | 0 | 0 | 0 |
| **Backend Subtotal** | **176** | **0** | **0** | **0** |
| `ecogrid-frontend` (`node:test`) | 14 | 0 | 0 | 0 |
| **Total** | **190** | **0** | **0** | **0** |

- Frontend ESLint: 0 errors, 0 warnings.
- Frontend TypeScript + Vite build: succeeded in 1.62s.

---

## 3. Existing Functionality Confirmed

- **Eureka Server (8761):** Service registry with health/info endpoints.
- **API Gateway (8080):** Discovery-based `lb://` routing, JWT filter, `X-Correlation-Id` filter, CORS policy, Swagger aggregation, `/api/admin/services/health` live instance health check.
- **Prosumer Service (8081):** Registration (blocks `ADMIN`/`OPERATOR` self-registration), login with BCrypt + HS256 JWT, profile CRUD, admin user management, audit log trail.
- **Telemetry Service (8082):** Meter reading ingestion, net surplus calculation, paginated history, latest reading, role/owner enforcement (`JwtAuthorizationFilter` + `AccessGuard`).
- **Matching Service (8083):** Energy listings CRUD, price-time priority matching with pessimistic locking (`SELECT ... FOR UPDATE`), `Idempotency-Key` support, strict trade state machine (`MATCHED`, `TRANSFER`, `SETTLING`, `SETTLED`, `CANCELLED`), stale `SETTLING` sweep.
- **Settlement Service (8084):** Server-calculated trade amount, simulated INR wallet with atomic debit/credit + append-only ledger, SHA-256 micro-ledger hash + tamper verification, transactional outbox (`settlement_outbox`) with scheduled exponential-backoff relay, `@LoadBalanced` `RestClient` with `JdkClientHttpRequestFactory` (native HTTP PATCH).
- **React Frontend (5173):** Role-based routes and views for `ADMIN`, `OPERATOR`, `PROSUMER`, and `BUYER`, Playwright E2E suite in `ecogrid-frontend/e2e/`.

---

## 4. Identified Gaps, Defects & Security Findings

### High Priority — Architectural & Rubric Gaps

1. **Missing Spring Cloud Config Server (`config-server`, port 8888):** No centralized configuration server or Config Client integration across gateway/business services.
2. **Missing Consumer-Provider Contract Testing:** No automated contract test suite verifying the Matching Service ↔ Settlement Service HTTP contract (headers, auth, schemas, status codes).
3. **Missing JaCoCo Code Coverage Reporting:** Root Maven reactor has no JaCoCo plugin or aggregate coverage report.
4. **Missing Phase 2 Postman Collection & Review 2 Documentation Suite (`docs/phase-2/`):** No importable Postman collection with automated JWT capture/tests; Review 1 official task list not present in repository (must be explicitly documented as awaiting faculty task list).
5. **Load Balancing Not Yet Live-Verified with Multiple Instances:** `lb://` is configured, but dual-instance registration and traffic distribution need repeatable scripts and actual execution evidence.

### High Priority — Verified Defects & Security Concerns

6. **Bug — `prosumer-service/JwtAuthenticationFilter` `ObjectMapper` Missing `JavaTimeModule`:** `ErrorResponse` contains an `Instant` timestamp; `new ObjectMapper()` fails to serialize `Instant` on direct invalid JWT calls, causing HTTP 500 instead of 401. Same `ObjectMapper` issue in `api-gateway/JwtAuthenticationFilter` (falls back to minimal JSON, dropping `status`, `message`, `path`, `timestamp`). Also `prosumer-service` does not distinguish `TOKEN_EXPIRED` vs `TOKEN_INVALID` and does not safely handle malformed `prosumerId` UUID claim.
7. **Security — Gateway `isPublic` Overly Broad `path.contains("/v3/api-docs")`:** Could match non-docs paths containing `/v3/api-docs`; must restrict to prefix `/v3/api-docs` only.
8. **Security — Unprotected `/actuator/gateway` Exposure on API Gateway:** `management.endpoints.web.exposure.include=health,info,gateway` exposes gateway route inspection/mutation endpoints without authentication.
9. **Security — Docker Compose Missing `JWT_SECRET` on Downstream Services:** `telemetry-service`, `matching-service`, and `settlement-service` omit `JWT_SECRET` in `docker-compose.yml`, causing them to fall back to the dev default secret while `api-gateway` and `prosumer-service` use `${JWT_SECRET}` (breaking all authenticated requests in Docker).
10. **Security — `DatabaseIdentityInfoContributor` Exposes `db_user`, `serverAddr`, `serverPort`, `backendPid` on Public `/actuator/info`:** Must sanitize public `/actuator/info` so sensitive infrastructure details (DB user, server IP/port, PID) are not exposed publicly.
11. **Security — Missing Explicit JWT Algorithm Pinning & Optional Issuer Validation:** `JwtService`, `JwtValidator`, and downstream `JwtAuthorizationFilter` should enforce HS256 explicitly and support issuer claim validation.
12. **Concurrency / Consistency Race Condition in Settlement & Stale `SETTLING` Recovery:**
    - If two concurrent `POST /api/settlement` requests race on the same trade, the losing thread hits `DataIntegrityViolationException` and executes `matchingServiceClient.revertTradeSettling(...)`, reverting the trade out of `SETTLING` while the winning thread already committed wallet transfer + outbox!
    - `TradeService.releaseStaleSettlingTrades()` blindly reverts `SETTLING -> TRANSFER` after timeout without consulting Settlement Service, which can reopen an already financially settled trade during a prolonged Matching outage and allow cancellation/double-spending!
    - `SettlementService` lacks explicit `Idempotency-Key` support and `MatchingServiceClient` does not propagate `X-Correlation-Id` or map 5xx responses to `MatchingServiceUnavailableException`.
13. **Gateway Hardening Gaps:** Missing explicit HTTP client `connect-timeout` / `response-timeout`, max request payload size limit, security response headers, and Caffeine cache for Spring Cloud LoadBalancer.
14. **Frontend Auth/Session Edge Cases:** `api.ts` 401 interceptor clears token but leaves stale `ecogrid.auth.prosumer` in `localStorage`; `AuthContext.tsx` does not guard `JSON.parse` or detect already-expired JWTs on initial load; `normalizeError` does not guard non-JSON error bodies.

### Medium Priority — Build Quality & Dependency Security

15. **12 npm Vulnerabilities (`npm audit`):** 3 high (`vite`, `follow-redirects`, `source-map-js`) and 9 moderate (`@typescript-eslint/*`, `minimatch`, `postcss-selector-parser`, `react-router`/`react-router-dom`). Most have non-breaking fixes (`vite`, `@typescript-eslint/*`, transitive fixes); `react-router-dom` v7 is semver-major and needs careful evaluation.
16. **Build Warnings:**
    - Duplicate `spring-boot-maven-plugin` `repackage` execution in root `pom.xml`.
    - Spring Cloud LoadBalancer default cache warning (add Caffeine).
    - macOS Netty native DNS resolver error log in `api-gateway` (add macOS-only profile).
    - Generated Spring Security password warning in `@WebMvcTest` slices (`AuthControllerTest`, `ProsumerControllerTest`).
    - Java 21 ByteBuddy dynamic agent loading warning in Surefire.

---

## 5. Implementation Priority Order

1. **Stage 1:** Dedicated `config-server` (port 8888) + native config repo + Basic Auth + Config Client integration across gateway and all 4 services + tests.
2. **Stage 2–5:** Security hardening (JWT, filters, actuator, CORS, headers, Docker env), Gateway timeouts/limits/Caffeine/Netty macOS fix, Inter-service correlation IDs & error handling.
3. **Stage 6–8:** Settlement concurrency & stale-lease race condition fixes, `Idempotency-Key`, DB diagnostic sanitization, PostgreSQL concurrency & recovery tests.
4. **Stage 9–10:** Frontend auth/session/error hardening, npm audit remediation, Maven build warning cleanup.
5. **Stage 11–12:** Consumer-provider contract tests (Matching ↔ Settlement), expanded security/controller/integration tests, JaCoCo multi-module + aggregate coverage.
6. **Stage 13–15:** Docker Compose, startup/shutdown scripts, load balancing demo script, Postman collection, GitHub Actions CI enhancement.
7. **Stage 16–18:** Live stack verification, dual-instance load balancing demo, Playwright E2E, full `mvn clean verify`, and complete `docs/phase-2/` documentation suite.
