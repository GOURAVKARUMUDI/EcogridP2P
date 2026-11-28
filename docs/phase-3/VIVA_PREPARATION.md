# EcoGrid P2P — Phase 3 Individual Viva Preparation Guide

Concise, technically accurate answers referencing actual repository classes, files, and verified metrics.

---

## 1. SOA & Microservices
- **Why SOA/Microservices?** EcoGrid separates identity/auth (`prosumer-service`), high-frequency meter ingestion (`telemetry-service`), order book & optimization (`matching-service`), and financial ledger/outbox (`settlement-service`) so each domain owns its schema (`docker/init-db.sql`) and scales/deploys independently.
- **Inter-service communication:** External clients call `api-gateway` (`:8080`), which routes via Eureka `lb://` load balancing. Internal `settlement-service <-> matching-service` calls use REST authenticated by a constant-time verified `X-Internal-Token` (`MessageDigest.isEqual`).

## 2. Spring Boot & Spring Cloud
- **Spring Cloud Gateway (`api-gateway`):** Reactive WebFlux edge router enforcing `CorrelationIdFilter`, `RateLimitingFilter`, `JwtAuthenticationFilter`, and `SecurityHeadersFilter` before forwarding requests.
- **Eureka (`eureka-server`):** Service registry (`:8761`) enabling `lb://MATCHING-SERVICE` dynamic discovery without hardcoded IPs.
- **Config Server (`config-server`):** Centralized HTTP-Basic-protected configuration repository (`config-repo/`) serving profile overrides (`dev`, `docker`, `cloud`).

## 3. Database & Consistency
- **PostgreSQL 16 + Flyway:** Docker uses 4 logical databases (`ecogrid_prosumer`, `ecogrid_telemetry`, `ecogrid_matching`, `ecogrid_settlement`) with forward-only Flyway migrations (`V1..V3`).
- **Overselling Prevention:** Both `MatchingEngine.match()` and `EnergyRecommendationService.execute()` lock target `energy_listings` rows with `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE`). Multi-seller execution sorts `listingId`s in ascending UUID order before locking to eliminate deadlocks.
- **Transactional Outbox:** `settlement-service` writes settlement + wallet debits/credits + `settlement_outbox` row in one ACID transaction; `SettlementOutboxProcessor` reliably delivers `SETTLED` status to `matching-service`.

## 4. Security
- **JWT (`JwtValidator.java`):** Enforces exact `HS256`, `iss=ecogrid-prosumer-service`, `aud=ecogrid-api`, 256-bit key minimum, and expiry. Gateway strips untrusted client `X-Auth-*` and `X-Internal-Token` headers.
- **Rate Limiting (`RateLimitingFilter.java`):** Per-IP 60s fixed-window quotas (`30/min` auth, `60/min` optimizer, `240/min` general API) returning `HTTP 429` + `Retry-After`.
- **Production Secret Guard (`ProductionSecretGuard.java`):** Fails fast under `prod`/`cloud` profiles if `JWT_SECRET` is blank or uses a dev/template placeholder.

## 5. Smart Energy Optimizer (Phase 3 Innovation)
- **Why introduced?** Phase 2 `MatchingEngine` only filled from one listing per call. Buyers needing larger energy blocks lacked multi-seller cost optimization, budget caps, and transparent explanations.
- **Algorithms (`EnergyRecommendationService.java`):** $O(N \log N)$ deterministic ranking across `LOWEST_COST` (greedy lowest unit price), `BEST_AVAILABILITY` (single-fill priority or largest-first), and `BALANCED` (60% normalized price + 40% capped supply adequacy). Uses `BigDecimal` throughout.
- **Stale Quote Protection:** Recommendations are non-binding quotes. `POST /api/matching/recommendations/execute` revalidates status, expiry, price (`<= expectedPricePerUnit`), available kWh, and `maxTotalBudget` under row locks, returning `HTTP 409 STALE_RECOMMENDATION` if anything drifted.

## 6. Testing & Coverage
- **Unit, Controller, Integration, Contract, E2E:** JUnit 5 + Mockito, `@WebMvcTest` MockMvc, Spring Cloud Contract (14 contracts), Node test runner (`ecogrid-frontend/src/tests/`), Playwright Chromium (`ecogrid-frontend/e2e/`).
- **Verified Phase 3 Results:** **287/287** backend tests + **22/22** frontend unit tests = **309 automated tests PASS**; JaCoCo aggregate **90.2% LINE** (`2592/2873`) and **79.9% BRANCH** (`649/812`).

## 7. Docker, Terraform & CI/CD
- **Production Docker (`compose.prod.yaml`):** Isolates Postgres, Config, Eureka, and all 4 microservices on `ecogrid-internal` with zero host ports; exposes only `nginx:1.27-alpine` on `80`/`443`.
- **Terraform (`infrastructure/terraform/`):** Declarative Google Cloud Platform VPC, subnet (`10.10.0.0/24`), least-privilege Cloud Firewall (`80`/`443` public + `22` IAP-only `35.235.240.0/20`), Compute Engine `e2-standard-2` VM (8 GiB RAM, Shielded VM, 35 GB `pd-balanced`), and static external IP. Validated with `terraform fmt -check`, `init`, and `validate`.
- **CI/CD (`.github/workflows/ci.yml`):** 4 jobs (`backend`, `frontend`, `e2e`, `infrastructure`) running Maven + JaCoCo, ESLint + Vite + `npm audit`, live Playwright E2E, and Docker Compose + Terraform validation.
