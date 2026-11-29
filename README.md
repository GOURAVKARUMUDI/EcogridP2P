# EcoGrid P2P — Peer-to-Peer Renewable Energy Trading Platform (Phase 3 — Final Review)

EcoGrid enables renewable energy producers (**prosumers**) to record smart-meter telemetry, publish surplus kWh listings, and trade directly with **buyers** through a Spring Boot microservices architecture with centralized configuration, dynamic discovery, defense-in-depth JWT security, tiered API rate limiting, the **EcoGrid Smart Energy Optimizer**, simulated INR wallets, transactional-outbox settlement, a Terraform-provisioned Microsoft Azure deployment, and a React + TypeScript dashboard.

> **Live deployment:** **https://ecogrid-p2p-gourav.southindia.cloudapp.azure.com** — Microsoft Azure (South India, `Standard_D2as_v5`), provisioned with Terraform, Docker Compose on one VM, trusted Let's Encrypt HTTPS. See [`docs/AZURE_DEPLOYMENT.md`](docs/AZURE_DEPLOYMENT.md).
>
> **Simulation boundary:** Energy delivery ("transfer"), wallet balances (`simulated: true`, demo INR), and the SHA-256 micro-ledger are software simulations stored in PostgreSQL.

### Phase 3 Highlights
- **New Innovation — EcoGrid Smart Energy Optimizer:** Deterministic multi-seller energy purchasing planner (`LOWEST_COST`, `BEST_AVAILABILITY`, `BALANCED`) with `BigDecimal` precision, budget & unit-price caps, algorithmic explainability, UUID-ordered locked atomic execution (`POST /api/matching/recommendations/energy` & `/execute`), and dedicated `/buyer/optimizer` & `/prosumer/optimizer` UI.
- **Security Hardening:** Tiered per-IP API Gateway rate limiting (`RateLimitingFilter` returning `HTTP 429` + `Retry-After`, proxy-aware `X-Real-IP`), fail-fast `ProductionSecretGuard` across all 6 backend services, `Permissions-Policy` header, and **0 npm vulnerabilities** (`react-router-dom@^7.18.7`).
- **Cloud Deployment (Azure + Terraform + Docker):** 10 AzureRM Terraform resources (resource group, VNet/subnet, NSG allowing only 80/443 and admin-IP SSH, static IP with free `cloudapp.azure.com` hostname, D2as_v5 VM, persistent managed data disk). `compose.prod.yaml` runs all 9 application containers plus the Nginx TLS proxy; PostgreSQL, Config Server, Eureka and the microservices stay on a private Docker network. Live at https://ecogrid-p2p-gourav.southindia.cloudapp.azure.com.
- **Verified Quality:** **322 automated tests passing** (**293** backend incl. 14 contract tests + **22** frontend unit tests + **7** live Playwright browser E2E tests), **57/57** live API verification checks via Nginx, **90.6% LINE** (`2676/2954`) / **81.1% BRANCH** (`709/874`) JaCoCo aggregate coverage, **10/10** containers healthy, restart recovery & persistence verified.
- **Documentation Suite:** See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), [`docs/AZURE_DEPLOYMENT.md`](docs/AZURE_DEPLOYMENT.md), [`docs/LOCAL_DEPLOYMENT.md`](docs/LOCAL_DEPLOYMENT.md), [`docs/SMART_ENERGY_OPTIMIZER.md`](docs/SMART_ENERGY_OPTIMIZER.md), [`docs/API_DOCUMENTATION.md`](docs/API_DOCUMENTATION.md), [`docs/DATABASE_DESIGN.md`](docs/DATABASE_DESIGN.md), [`docs/TEST_RESULTS.md`](docs/TEST_RESULTS.md), [`docs/SECURITY.md`](docs/SECURITY.md), [`docs/DEMONSTRATION_GUIDE.md`](docs/DEMONSTRATION_GUIDE.md), [`docs/FINAL_REVIEW_EVIDENCE.md`](docs/FINAL_REVIEW_EVIDENCE.md), [`docs/VIVA_PREPARATION.md`](docs/VIVA_PREPARATION.md), and [`docs/INDIVIDUAL_CONTRIBUTIONS.md`](docs/INDIVIDUAL_CONTRIBUTIONS.md).

---

## Architecture & Services

| Service / Module | Port | Responsibility | Owned Tables |
| --- | ---: | --- | --- |
| `config-server` | 8888 | Spring Cloud Config Server (native config repo, HTTP Basic Auth, non-sensitive config only) | — |
| `eureka-server` | 8761 | Netflix Eureka Service Discovery Registry | — |
| `api-gateway` | 8080 | Single entry point: `lb://` routing, JWT validation, per-IP rate limiting, CORS, correlation IDs, security headers, Swagger UI | — |
| `prosumer-service` | 8081 | Registration, login (BCrypt + HS256 JWT), profiles, admin user CRUD, audit logs | `prosumers`, `audit_logs` |
| `telemetry-service` | 8082 | Minute-level meter readings (generation, consumption, net surplus) | `telemetry` |
| `matching-service` | 8083 | Listings CRUD, price-time matching (`FOR UPDATE`), **Smart Energy Optimizer** (multi-seller planning & atomic execution), trade lifecycle, stale `SETTLING` guard | `energy_listings`, `trades` |
| `settlement-service` | 8084 | Server-computed settlement, simulated INR wallet, SHA-256 micro-ledger, transactional outbox | `settlements`, `wallets`, `wallet_transactions`, `settlement_outbox` |
| `ecogrid-frontend` | 5173 (dev) / 4173 | React 18 + TypeScript + Tailwind SPA (`ADMIN`, `OPERATOR`, `PROSUMER`, `BUYER`) | — |
| `coverage-report` | — | JaCoCo 0.8.12 aggregate coverage module | — |

Roles: `PROSUMER` (sells & buys), `BUYER` (buys), `OPERATOR` (grid monitoring), `ADMIN` (platform administration). Public self-registration allows only `PROSUMER` and `BUYER`.

---

## Technology Stack

- **Backend:** Java 17 target (Java 21 runtime compatible), Spring Boot `3.3.4`, Spring Cloud `2023.0.3`, Spring Security, JJWT `0.12.6`, Spring Cloud Gateway, Spring Cloud Config, Netflix Eureka, Caffeine LoadBalancer Cache, Spring Data JPA, Flyway, PostgreSQL 16/18, Springdoc OpenAPI `2.6.0`.
- **Testing & Quality:** JUnit 5, Mockito, AssertJ, MockMvc, WebTestClient, Spring Cloud Contract `4.1.6` (Verifier + Stub Runner), JaCoCo `0.8.12`, Node.js `node:test`, Playwright `1.65.1`, GitHub Actions CI.
- **Frontend:** React `18.3.1`, TypeScript `5.7.2`, Vite `6.4.6`, Tailwind CSS `3.4.17`, Axios, Recharts.

---

## Prerequisites & Database Setup

Prerequisites: Java 17+, Maven 3.9+, Node.js 20+, PostgreSQL 15+ on `localhost:5432` (or `5433`).

```bash
createdb ecogrid_p2p
for f in supabase/migrations/*.sql; do psql -d ecogrid_p2p -v ON_ERROR_STOP=1 -f "$f"; done
psql -d ecogrid_p2p -f supabase/seed.sql
```

### Environment Variables

See [`.env.example`](.env.example). Never commit `.env` or real secrets. Key variables:

- `CONFIG_SERVER_USERNAME` / `CONFIG_SERVER_PASSWORD` (Config Server Basic Auth)
- `JWT_SECRET` (shared across gateway & all 4 services, >= 32 bytes)
- `INTERNAL_SERVICE_TOKEN` (shared between `matching-service` and `settlement-service`)
- `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`
- `CORS_ALLOWED_ORIGINS` (default `http://localhost:5173,http://localhost:4173`)

---

## Quick Start (Local Maven / JARs)

```bash
# 1. Build all modules (runs all 287 backend tests including 14 contract tests, and generates JaCoCo reports)
mvn -B clean verify

# 2. Start all 7 backend services in dependency order (Config Server -> Eureka -> Services -> Gateway)
bash scripts/start_services.sh

# 3. Start React frontend
npm --prefix ecogrid-frontend ci && npm --prefix ecogrid-frontend run dev
```

Open `http://localhost:5173`. Demo accounts (password `Password@123`, from `supabase/seed.sql`): `admin@example.com`, `operator@example.com`, `prosumer@example.com`, `buyer@example.com`.

Useful URLs:

- **Config Server Health:** `http://localhost:8888/actuator/health`
- **Eureka Dashboard:** `http://localhost:8761`
- **API Gateway Health:** `http://localhost:8080/actuator/health`
- **Unified Swagger UI:** `http://localhost:8080/swagger-ui.html`

Stop everything cleanly:

```bash
bash scripts/stop_services.sh
```

## Docker Compose

```bash
cp .env.example .env && chmod 600 .env
# Fill in strong JWT_SECRET, INTERNAL_SERVICE_TOKEN, CONFIG_SERVER_PASSWORD, and DB_PASSWORD
# (If local PostgreSQL already uses port 5432, set POSTGRES_HOST_PORT=5439 in .env)
bash scripts/docker_up.sh
# Or directly from the repo root (Docker Compose reads .env automatically):
docker compose up -d --wait
```

Stop containers cleanly without deleting the PostgreSQL volume:

```bash
docker compose down
```

In `docker` profile, each service uses its own PostgreSQL database initialized via `docker/init-db.sql` + Flyway and requires `config-server` (`fail-fast=true`). Verified on Apple Silicon (`arm64`) with all 9 containers healthy, 45/45 API E2E, 6/6 Playwright browser tests, and restart persistence (`docs/phase-2/evidence/docker-verification.txt`). If local PostgreSQL already uses port `5432`, set `POSTGRES_HOST_PORT=5439` in `.env`.

---

## Testing, Contract Verification & Coverage

```bash
# Full backend unit + integration + PostgreSQL + Spring Cloud Contract + JaCoCo aggregate report
mvn -B clean verify
open coverage-report/target/site/jacoco-aggregate/index.html

# Frontend lint, unit tests, production build, and high/critical vulnerability gate
cd ecogrid-frontend && npm run lint && npm test && npm run build && npm audit --audit-level=high

# Live 2-instance round-robin load balancing demonstration (ports 8083 + 8093)
bash scripts/demo_load_balancing.sh

# Live 45-check API trading, security & settlement verification
python3 scripts/e2e_trading_flow.py

# Live Chromium Playwright E2E + PostgreSQL verification (requires running stack + frontend on :5173)
cd ecogrid-frontend && npx playwright test
```

---

## Phase 2 Documentation & Postman Collection

- [Phase 2 Architecture & Diagrams](docs/phase-2/ARCHITECTURE.md)
- [Microservices & Discovery](docs/phase-2/MICROSERVICES_AND_DISCOVERY.md)
- [Centralized Configuration (Config Server)](docs/phase-2/CENTRALIZED_CONFIGURATION.md)
- [JWT Security Architecture](docs/phase-2/JWT_SECURITY.md)
- [API Gateway & Load Balancing](docs/phase-2/API_GATEWAY_AND_INTEGRATION.md)
- [Database, Trading Workflow & Transactional Outbox](docs/phase-2/DATABASE_AND_SETTLEMENT.md)
- [Testing Report](docs/phase-2/TESTING_REPORT.md) · [Contract Testing](docs/phase-2/CONTRACT_TESTING.md) · [JaCoCo Coverage](docs/phase-2/CODE_COVERAGE.md)
- [Security & Dependency Audit](docs/phase-2/SECURITY_AUDIT.md)
- [Review 1 Status (N/A) & Phase 1 Regression Matrix](docs/phase-2/REVIEW_1_TASK_TRACEABILITY.md) · [Review 2 Rubric Matrix](docs/phase-2/REVIEW_2_RUBRIC_MATRIX.md)
- [10-Minute Faculty Demo Script](docs/phase-2/TEN_MINUTE_DEMO_SCRIPT.md) · [Submission Checklist](docs/phase-2/SUBMISSION_CHECKLIST.md) · [Final Acceptance Report](docs/phase-2/FINAL_ACCEPTANCE_REPORT.md) · [Final Implementation Report](docs/phase-2/FINAL_IMPLEMENTATION_REPORT.md) · [Known Limitations](docs/phase-2/KNOWN_LIMITATIONS.md)
- [Postman Collection](docs/phase-2/postman/EcoGrid_Phase2.postman_collection.json) & [Local Environment](docs/phase-2/postman/EcoGrid_Local.postman_environment.json)

---

## Troubleshooting

- **Port already in use:** Run `bash scripts/stop_services.sh` to release ports `8888, 8761, 8080–8084, 8093`.
- **Multiple local PostgreSQL clusters (`5432` vs `5433`):** Run `python3 scripts/db_connectivity_diagnostic.py` to confirm which cluster holds `ecogrid_p2p`.
- **Service returns `503 SERVICE_UNAVAILABLE` right after restart:** Wait 10–15 seconds for Eureka registration and the Gateway's 10-second Caffeine LoadBalancer cache to refresh.
