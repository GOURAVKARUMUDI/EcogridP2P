# EcoGrid P2P — Phase 3 Verified Test & Performance Results

**Execution Date:** 2026-11-29 (local suites re-run on commit `eaeb4c4`; cloud suites run against the live Azure URL)  
**Branch:** `phase3_master_implementation`  
**Environment:** macOS (Apple Silicon `arm64`), OpenJDK 21 (target Java 17), Maven 3.9.14, Node.js v24.4.1, Docker 29.9.3, PostgreSQL 16 (`postgres:16-alpine`)

---

## 1. Automated Test Suite Summary (Zero Double Counting)

| Suite | Command | Total | Passed | Failed | Skipped |
| --- | --- | ---: | ---: | ---: | ---: |
| **Backend Maven Reactor (unit + controller + integration + 14 contract tests)** | `mvn -B verify` | 293 | **293** | 0 | 0 |
| **Frontend Unit Tests** | `cd ecogrid-frontend && npm test` | 22 | **22** | 0 | 0 |
| **Playwright Chromium Browser E2E (Live 10-Container Stack)** | `FRONTEND_URL=http://localhost:8088 ... npx playwright test` | 7 | **7** | 0 | 0 |
| **Total Unique Automated Tests Executed** | — | **322** | **322** | **0** | **0** |
| **Existing Live API Verification (via Nginx `:8088`)** | `GATEWAY=http://localhost:8088 SKIP_DIRECT_CHECKS=true python3 scripts/e2e_trading_flow.py` | 42 | **42** | 0 | 0 |
| **Phase 3 Optimizer, Atomicity, Concurrency & Rate-Limit Suite** | `BASE_URL=http://localhost:8088 python3 scripts/verify_phase3_optimizer_live.py` | 15 | **15** | 0 | 0 |
| **Frontend Lint, Build & Security Audit** | `npm run lint && npm run build && npm audit` | — | **PASS (0 lint errors, 0 vulnerabilities)** | 0 | — |

## 2. Code Coverage (JaCoCo Aggregate)

- **Line Coverage:** **90.6%** (`2676 / 2954` lines — up from 89.6% Phase 2 baseline)
- **Branch Coverage:** **81.1%** (`709 / 874` branches — up from 80.3% Phase 2 baseline)

## 3. Measured Local Performance & Resource Benchmarks (`http://localhost:8088`)

| Endpoint / Metric | Measured Result (Apple Silicon `arm64`, Docker Desktop) |
| --- | --- |
| `POST /api/auth/login` (BCrypt + HS256 JWT) | `89.0 ms` |
| `GET /actuator/health` (n = 10) | avg `2.4 ms` (min `1.9 ms`, max `3.9 ms`) |
| `GET /api/matching/listings` (n = 10) | avg `6.7 ms` (min `5.7 ms`, max `8.5 ms`) |
| `POST /api/matching/recommendations/energy` (n = 10) | avg **`7.6 ms`** (min `5.5 ms`, max `16.9 ms`) |
| Total Container RAM (10 containers post-workload) | **3,109.7 MiB (~3.04 GiB)** (steady-state CPU `< 3%` total) |
| Restart Recovery & PostgreSQL Persistence | `ecogrid-postgres` + `ecogrid-matching-service` restarted -> recovered healthy, `prosumers 21->21`, `trades 8->8` |

## 4. Live Azure Deployment Results (https://ecogrid-p2p-gourav.southindia.cloudapp.azure.com)

Executed from a separate machine over the public internet against the Terraform-provisioned Azure VM (South India, `Standard_D2as_v5`, Ubuntu 24.04, Docker 29.10.1), deployed commit `668d476` (application code identical to `eaeb4c4`).

| Suite / check | Command or method | Result |
| --- | --- | --- |
| Playwright Chromium E2E (incl. Smart Optimizer UI) | `FRONTEND_URL=<url> SAME_ORIGIN=true PG_DOCKER_CONTAINER=ecogrid-postgres DOCKER_SPLIT_DBS=true PROSUMER_DB_NAME=ecogrid_prosumer DOCKER_HOST=ssh://azureuser@<host> npx playwright test` | **7 / 7 passed** (45.5 s); DB assertions ran inside the VM's PostgreSQL container |
| Live trading flow (register, login, JWT, RBAC, listings, purchase, matching, transfer, settlement, ledger hash, wallet, 403 ownership checks) | `GATEWAY=<url> SKIP_DIRECT_CHECKS=true python3 scripts/e2e_trading_flow.py` | **42 / 42 passed** |
| Smart Optimizer, atomicity, concurrency, idempotency, settlement, wallet conservation | `BASE_URL=<url> python3 scripts/verify_phase3_optimizer_live.py` | **14 / 15 passed** — all optimizer, execution, stale-listing (409 + rollback), concurrency (1×200, 1×409, no oversell) and idempotency checks passed |
| Rate limiting behind Nginx (spoofed `X-Forwarded-For`) | script check #15 above | **Failed in the script**: its 35 sequential requests straddled a fixed 60 s window over WAN latency, so no single window exceeded 30. **Re-verified directly**: 35 parallel requests with 35 different spoofed `X-Forwarded-For` values → **30 × 401, 4 × 429**, 1 client timeout. The limiter keys on the real client IP. |
| TLS | `openssl s_client`, `curl` | Let's Encrypt `CN=ecogrid-p2p-gourav.southindia.cloudapp.azure.com`, chain verified (`ssl_verify_result=0`), valid to 26 Feb 2027 |
| HTTP → HTTPS, SPA deep links, auth | `curl` | `http://…/marketplace` → 301 https; `https://…/marketplace` 200; no/invalid JWT → 401; `/actuator/env` → 404; `/actuator/health` UP |
| Network exposure (from the internet) | `nc -z 20.219.110.32 <port>` | 5432, 8080, 8083, 8761, 8888 **closed**; 80/443 open; 22 reachable only from the admin IP (NSG) |
| Service discovery | Eureka `/eureka/apps` inside the VM | API-GATEWAY, PROSUMER, MATCHING, TELEMETRY, SETTLEMENT registered |
| Persistence across container restart | restart postgres + 3 services | `prosumers 17→17`, `trades 8→8` |
| Recovery after full VM reboot | `sudo systemctl reboot` | public URL healthy **137 s** after the reboot command; data unchanged (`17/8`); data disk re-mounted by UUID; all 10 containers healthy (Java services restarted 2–3 times while Config Server came up, then stayed healthy) |

### Cloud resource usage (VM, after reboot, idle)

| Container | RAM |
| --- | ---: |
| api-gateway | 348 MiB |
| matching-service | 343 MiB |
| eureka | 334 MiB |
| prosumer-service | 311 MiB |
| config-server | 298 MiB |
| telemetry-service | 294 MiB |
| settlement-service | 273 MiB |
| postgres | 126 MiB |
| frontend / reverse-proxy | 12 / 4 MiB |

Host: 2.9 GiB of 7.7 GiB RAM used, swap unused; OS disk 8.9 GiB of 30 GiB; data disk holds the `ecogrid_pgdata` volume. First deployment (clone → build 8 images → healthy → certificate) took 418 s. Response times from India over HTTPS: `/actuator/health` 0.12 s, `/api/matching/listings` (401 path) 0.09 s, SPA shell 1.2 s cold.
