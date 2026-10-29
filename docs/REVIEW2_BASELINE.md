# EcoGrid P2P — Review 2 Technical Baseline

**Date:** 2026-10-29  
**Platform:** Decentralized Renewable Energy Peer-to-Peer Trading Platform  
**Target:** 40/40 across Review 2 Technical Rubrics

---

## 1. System Inventory

### 1.1 Backend Architecture (Maven Reactor)
- **Root POM:** `pom.xml` (Spring Boot `3.3.4`, Spring Cloud `2023.0.3`, Java `17`, JJWT `0.12.6`, Springdoc `2.6.0`)
- **Reactor Modules:**
  1. **`eureka-server`** (Port `8761`): Netflix Eureka Service Discovery registry with self-preservation disabled for fast local lease eviction (`eviction-interval-timer-in-ms: 5000`).
  2. **`api-gateway`** (Port `8080`): Reactive Spring Cloud Gateway acting as the single public entry point for all frontend traffic. Enforces centralized JWT validation, CORS policy, correlation ID stamping (`X-Correlation-Id`), and routes to downstream microservices via Eureka discovery (`lb://<SERVICE-NAME>`).
  3. **`prosumer-service`** (Port `8081`): Prosumer and user management, role-based registration, BCrypt password hashing, JWT issuance with HS256, profile CRUD, and security audit log repository.
  4. **`telemetry-service`** (Port `8082`): Minute-level smart meter telemetry ingestion and retrieval (`energyGenerated`, `energyConsumed`, net balance), with prosumer-level ownership checks (`AccessGuard`).
  5. **`matching-service`** (Port `8083`): Energy listings management, price-time priority double-auction matching engine with partial-fill execution, trade lifecycle state management, and internal token authentication.
  6. **`settlement-service`** (Port `8084`): Cross-service settlement orchestration via `@LoadBalanced` `RestClient` calling `matching-service`, SHA-256 cryptographic micro-ledger transaction hash generation, and hash recomputation verification.

### 1.2 Frontend Architecture
- **Framework:** React 18.3.1 with TypeScript 5.7.2, Vite 6.0.6, Tailwind CSS 3.4.17.
- **Client & Routing:** Axios with JWT request interceptor and automatic 401 redirect; React Router 6 with role-aware protected routes (`/prosumer/*`, `/buyer/*`, `/operator/*`, `/admin/*`).
- **Icons & UI:** Lucide React, Framer Motion, Recharts for generation/consumption charts and trading activity.

### 1.3 Persistence & Database
- **PostgreSQL 16 Schema:** 6 relational tables:
  - `prosumers`: User profiles, credentials, grid node bindings, roles (`ADMIN`, `OPERATOR`, `PROSUMER`, `BUYER`), account status.
  - `audit_logs`: Immutable trail of authentication and administrative actions.
  - `telemetry`: Timestamped generation and consumption meter readings.
  - `energy_listings`: Published sell orders with available quantities and ask prices.
  - `trades`: Matched bilateral energy contracts with clearing price and lifecycle status (`MATCHED`, `TRANSFER`, `SETTLED`, `CANCELLED`).
  - `settlements`: Financial settlement records linked to trades, storing immutable SHA-256 micro-ledger hashes and timestamps.
- **Active Database Instance:** Local PostgreSQL running on port `5433` (database `ecogrid_p2p`).
- **Docker Compose Setup:** PostgreSQL container configured on port `5432` with `docker/init-db.sql` creating isolated databases (`ecogrid_prosumer`, `ecogrid_telemetry`, `ecogrid_matching`, `ecogrid_settlement`).

---

## 2. Environment & Tooling Verification

| Component | Detected Version | Target Specification | Status |
|---|---|---|---|
| Java JDK | OpenJDK 21.0.12.1 (aarch64) | Java 17+ bytecode target (`<maven.compiler.release>17`) | Compatible |
| Maven | Apache Maven 3.9.14 | Maven 3.8+ | Compatible |
| Node.js | v24.4.1 | Node 18+ | Compatible |
| npm | 11.5.1 | npm 9+ | Compatible |
| Docker CLI | Not found in current PATH | Optional local container execution; native macOS execution used | Documented Alternative |
| PostgreSQL | PostgreSQL 16 (port 5433 active) | PostgreSQL 15+ | Verified Active |

---

## 3. Initial Build & Test Verification

### 3.1 Backend Maven Reactor (`mvn clean test`)
- **Reactor build status:** SUCCESS (Total time: 26.067s)
- **Module breakdown:**
  - `eureka-server`: 1 test run, 0 failures, 0 errors, 0 skipped.
  - `api-gateway`: 14 tests run, 0 failures, 0 errors, 0 skipped.
  - `prosumer-service`: 30 tests run, 0 failures, 0 errors, 0 skipped.
  - `telemetry-service`: 14 tests run, 0 failures, 0 errors, 0 skipped.
  - `matching-service`: 18 tests run, 0 failures, 0 errors, 0 skipped.
  - `settlement-service`: 17 tests run, 0 failures, 0 errors, 0 skipped.
- **Total Initial Backend Tests:** 94 tests, 0 failures, 0 errors, 0 skipped.

### 3.2 Frontend Build & Lint (`npm run build && npm run lint`)
- **TypeScript & Vite build:** SUCCESS (`dist/` created in 1.72s).
- **ESLint status:** 0 errors, 2 Fast Refresh warnings in context providers.
- **Frontend test status:** No automated unit/integration tests previously configured in `package.json`.

