# EcoGrid P2P — System Architecture (Phase 3 — Final Review)

**Deployment:** EcoGrid runs on Microsoft Azure at https://ecogrid-p2p-gourav.southindia.cloudapp.azure.com (single `Standard_D2as_v5` VM in South India, provisioned by Terraform, Docker Compose, Let's Encrypt TLS); see [AZURE_DEPLOYMENT.md](AZURE_DEPLOYMENT.md) for the cloud topology. The same `compose.prod.yaml` also runs locally on macOS (Apple Silicon `arm64`) for development. Port numbers below are container ports on the private Docker network; on Azure only Nginx publishes 80/443.

---

## 1. System Architecture Diagram

```mermaid
flowchart TB
    User["User Browser (ADMIN / PROSUMER / BUYER / OPERATOR)"]
    Proxy["Nginx Reverse Proxy (compose.prod.yaml, :8088 -> :80)"]
    FE["React 18 + Vite SPA (ecogrid-frontend)"]
    GW["Spring Cloud API Gateway (:8080)<br/>HS256 JWT + Proxy-Aware Rate Limiting + Correlation IDs + Security Headers"]
    Config["Spring Cloud Config Server (:8888)<br/>HTTP Basic Auth + ProductionSecretGuard"]
    Eureka["Netflix Eureka Discovery Server (:8761)"]

    PS["Prosumer Service (:8081)<br/>Auth, JWT Issuance, Profiles, Audit Logs"]
    TS["Telemetry Service (:8082)<br/>Smart Meter Generation/Consumption Readings"]
    MS["Matching Service (:8083)<br/>Listings, Order Clearing, Smart Energy Optimizer, Trade Lifecycle"]
    SS["Settlement Service (:8084)<br/>Simulated INR Wallets, SHA-256 Ledger, Transactional Outbox"]
    PG[("PostgreSQL 16 (postgres:16-alpine)<br/>4 Logical DBs: prosumer, telemetry, matching, settlement")]

    User --> Proxy
    Proxy -->|"/"| FE
    Proxy -->|"/api/**, /swagger-ui/**"| GW
    FE -->|"REST + Bearer JWT"| GW

    GW -->|"lb://PROSUMER-SERVICE"| PS
    GW -->|"lb://TELEMETRY-SERVICE"| TS
    GW -->|"lb://MATCHING-SERVICE"| MS
    GW -->|"lb://SETTLEMENT-SERVICE"| SS

    GW -.-> Eureka
    PS -.-> Eureka
    TS -.-> Eureka
    MS -.-> Eureka
    SS -.-> Eureka

    GW -.-> Config
    PS -.-> Config
    TS -.-> Config
    MS -.-> Config
    SS -.-> Config

    SS <-->|"X-Internal-Token"| MS
    PS --> PG
    TS --> PG
    MS --> PG
    SS --> PG
```

---

## 2. Microservice Responsibilities

| Container / Service | Internal Port | Responsibility | Logical Database |
| --- | ---: | --- | --- |
| `ecogrid-reverse-proxy` | `80` (mapped `8088` locally) | Unified same-origin Nginx ingress (`/`, `/api/**`, `/swagger-ui/**`, `/healthz`) | None |
| `ecogrid-frontend` | `80` (`4173` in dev compose) | Role-based React 18 + TypeScript + Tailwind SPA (`ADMIN`, `PROSUMER`, `BUYER`, `OPERATOR`) | None |
| `ecogrid-api-gateway` | `8080` | Central edge routing (`lb://`), HS256 JWT validation, per-IP rate limiting, security headers | None |
| `ecogrid-config-server` | `8888` | Centralized non-sensitive configuration (`native` repo, HTTP Basic protected) | None |
| `ecogrid-eureka` | `8761` | Service registry and dynamic instance discovery | None |
| `ecogrid-prosumer-service` | `8081` | Registration, BCrypt login, HS256 JWT issuance, RBAC profiles, audit trail | `ecogrid_prosumer` |
| `ecogrid-telemetry-service` | `8082` | Smart-meter energy generation, consumption, and net surplus readings | `ecogrid_telemetry` |
| `ecogrid-matching-service` | `8083` | Energy listings, single-listing order matching, **Smart Energy Optimizer**, trade lifecycle | `ecogrid_matching` |
| `ecogrid-settlement-service` | `8084` | Simulated INR wallets, SHA-256 settlement ledger, transactional outbox delivery | `ecogrid_settlement` |
| `ecogrid-postgres` | `5432` | Persistent relational storage (`pgdata` Docker volume) | 4 logical DBs |

---

## 3. End-to-End Trading & Smart Optimizer Sequence

```mermaid
sequenceDiagram
    actor Seller as Prosumer (Seller)
    actor Buyer as Buyer
    participant Proxy as Nginx (:8088)
    participant GW as API Gateway
    participant MS as Matching Service (Optimizer)
    participant SS as Settlement Service

    Seller->>Proxy: POST /api/matching/list (kWh, INR/kWh)
    Proxy->>GW: Forward + X-Real-IP
    GW->>MS: Create ACTIVE listing
    Buyer->>Proxy: POST /api/matching/recommendations/energy (kWh, strategy, budget)
    Proxy->>GW: RateLimit + JWT Verify
    GW->>MS: Filter -> Rank O(N log N) -> Allocate BigDecimal -> Explain
    MS-->>Buyer: 200 OK (multi-seller allocations, totalCost, explanations, warnings)
    Buyer->>Proxy: POST /api/matching/recommendations/execute (Idempotency-Key)
    GW->>MS: SELECT ... FOR UPDATE (UUID-sorted) -> Revalidate -> Create MATCHED Trades
    Buyer->>Proxy: PATCH /api/matching/trades/{id}/status (TRANSFER)
    Seller->>Proxy: POST /api/settlement (tradeId)
    GW->>SS: Debit buyer, credit seller, SHA-256 hash, outbox -> SETTLED
```

---

## 4. CI/CD Pipeline Diagram (`.github/workflows/ci.yml`)

```mermaid
flowchart LR
    Push["Git Push / Pull Request"] --> BE["Job 1: Backend<br/>Maven 9 modules + 14 Contracts + JaCoCo"]
    Push --> FE["Job 2: Frontend<br/>ESLint + Unit Tests + Vite Build + npm audit"]
    Push --> DOC["Job 4: Docker Validation<br/>docker-compose.yml & compose.prod.yaml config"]
    BE --> E2E["Job 3: End-to-End<br/>Live Microservices + API E2E + Playwright Chromium"]
    FE --> E2E
```
