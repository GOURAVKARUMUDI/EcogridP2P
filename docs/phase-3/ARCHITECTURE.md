# EcoGrid P2P — Phase 3 System Architecture & Diagrams

All diagrams below reflect the verified implemented architecture on branch `phase3_master_implementation`.

---

## 1. System Architecture Diagram

```mermaid
flowchart TB
    User["User Browser (ADMIN / PROSUMER / BUYER / OPERATOR)"]
    Proxy["Nginx Reverse Proxy (:80 / :443, prod)"]
    FE["React + Vite SPA (ecogrid-frontend)"]
    GW["Spring Cloud API Gateway (:8080)<br/>JWT Auth + Rate Limiting + Correlation ID + Security Headers"]
    Config["Spring Cloud Config Server (:8888)<br/>HTTP Basic Protected"]
    Eureka["Eureka Discovery Server (:8761)"]

    PS["Prosumer Service (:8081)<br/>Auth, JWT Issuance, Profiles, Audit"]
    TS["Telemetry Service (:8082)<br/>Smart Meter Readings"]
    MS["Matching Service (:8083)<br/>Listings, MatchingEngine, Smart Energy Optimizer"]
    SS["Settlement Service (:8084)<br/>Simulated Wallets, SHA-256 Ledger, Outbox"]
    PG[("PostgreSQL 16<br/>4 Logical DBs (Docker) / ecogrid_p2p (Local)")]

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

## 2. Microservice Communication Diagram

```mermaid
flowchart LR
    GW["API Gateway"] -->|"REST (lb://) + X-Auth-* headers"| PS["Prosumer Service"]
    GW -->|"REST (lb://) + X-Auth-* headers"| TS["Telemetry Service"]
    GW -->|"REST (lb://) + X-Auth-* headers"| MS["Matching Service"]
    GW -->|"REST (lb://) + X-Auth-* headers"| SS["Settlement Service"]
    SS -->|"GET /api/matching/trades/{id}<br/>PATCH /api/matching/trades/{id}/status<br/>(X-Internal-Token)"| MS
    MS -->|"GET /api/settlement/trade/{id}<br/>(X-Internal-Token, stale lease heal)"| SS
```

---

## 3. End-to-End Energy Trading & Settlement Sequence

```mermaid
sequenceDiagram
    actor Seller as Prosumer (Seller)
    actor Buyer as Buyer
    participant GW as API Gateway
    participant PS as Prosumer Service
    participant TS as Telemetry Service
    participant MS as Matching Service
    participant SS as Settlement Service

    Seller->>GW: POST /api/auth/login
    GW->>PS: Authenticate & issue HS256 JWT
    Seller->>GW: POST /api/telemetry (generation/consumption)
    GW->>TS: Persist reading
    Seller->>GW: POST /api/matching/list (kWh, price/kWh)
    GW->>MS: Create ACTIVE listing
    Buyer->>GW: POST /api/wallet/deposit (simulated INR)
    GW->>SS: Credit buyer wallet
    Buyer->>GW: POST /api/matching/recommendations/energy & /execute
    GW->>MS: Lock listings, create MATCHED trade(s)
    Buyer->>GW: PATCH /api/matching/trades/{id}/status (TRANSFER)
    GW->>MS: Transition MATCHED -> TRANSFER
    Seller->>GW: POST /api/settlement (tradeId)
    GW->>SS: Lock trade SETTLING, debit buyer, credit seller, SHA-256 hash, outbox
    SS->>MS: Outbox delivers PATCH status -> SETTLED (X-Internal-Token)
```

---

## 4. Smart Energy Optimizer Sequence Diagram

```mermaid
sequenceDiagram
    actor Buyer
    participant FE as BuyerOptimizerPage
    participant GW as API Gateway
    participant MS as RecommendationController / Service
    participant DB as PostgreSQL

    Buyer->>FE: Submit kWh, maxPrice, budget, strategy
    FE->>GW: POST /api/matching/recommendations/energy
    GW->>GW: RateLimitingFilter + JwtAuthenticationFilter
    GW->>MS: Authorize via AccessGuard
    MS->>DB: Query open listings (ACTIVE, PARTIALLY_FILLED)
    MS->>MS: Filter -> Rank (LOWEST_COST / BEST_AVAILABILITY / BALANCED) -> Allocate
    MS-->>FE: 200 OK (allocations, cost, explanations, warnings)
    Buyer->>FE: Confirm atomic execution
    FE->>GW: POST /api/matching/recommendations/execute (Idempotency-Key)
    GW->>MS: Forward
    MS->>DB: SELECT ... FOR UPDATE (UUID-sorted) -> Revalidate -> Save Trades
    MS-->>FE: 200 OK (created trades)
```

---

## 5. Database Entity-Relationship Diagram

```mermaid
erDiagram
    PROSUMERS {
        uuid prosumer_id PK
        varchar name
        varchar email UK
        varchar password_hash
        varchar grid_node_id
        varchar role
        varchar status
    }
    AUDIT_LOGS {
        uuid audit_id PK
        varchar event_type
        varchar actor_email
        uuid actor_prosumer_id
        timestamp created_at
    }
    TELEMETRY {
        uuid reading_id PK
        uuid prosumer_id
        numeric energy_generated
        numeric energy_consumed
        numeric net_surplus
        timestamp recorded_at
    }
    ENERGY_LISTINGS {
        uuid listing_id PK
        uuid seller_id
        numeric energy_amount
        numeric remaining_energy
        numeric price_per_kwh
        varchar listing_status
        timestamp expires_at
    }
    TRADES {
        uuid trade_id PK
        uuid listing_id FK
        uuid seller_id
        uuid buyer_id
        numeric energy_amount
        numeric clearing_price
        varchar trade_status
        varchar idempotency_key
    }
    SETTLEMENTS {
        uuid settlement_id PK
        uuid trade_id UK
        numeric transfer_amount
        varchar settlement_status
        varchar transaction_hash
    }
    SETTLEMENT_OUTBOX {
        uuid outbox_id PK
        uuid trade_id
        varchar status
        int retry_count
    }
    WALLETS {
        uuid wallet_id PK
        uuid owner_id UK
        numeric balance
        varchar currency
    }
    WALLET_TRANSACTIONS {
        uuid transaction_id PK
        uuid wallet_id FK
        varchar type
        numeric amount
        numeric balance_after
        uuid trade_id
    }

    ENERGY_LISTINGS ||--o{ TRADES : "fills"
    WALLETS ||--o{ WALLET_TRANSACTIONS : "records"
```

---

## 6. Cloud Deployment Diagram (AWS Terraform + Production Docker Compose)

```mermaid
flowchart TB
    Internet["Public Internet"]
    subgraph AWS["AWS VPC (10.0.0.0/16) — Terraform Managed"]
        IGW["Internet Gateway"]
        subgraph PublicSubnet["Public Subnet (10.0.1.0/24)"]
            SG["Security Group<br/>Inbound: 80, 443 ONLY<br/>Admin: AWS SSM Session Manager"]
            subgraph EC2["EC2 Host (t3.medium, Amazon Linux 2023, 30GB GP3 Encrypted)"]
                RP["Nginx Reverse Proxy (:80/:443)"]
                subgraph DockerNet["Internal Docker Bridge (ecogrid-internal — No Public Ports)"]
                    FE2["ecogrid-frontend"]
                    GW2["api-gateway (:8080)"]
                    CS2["config-server (:8888)"]
                    EU2["eureka-server (:8761)"]
                    SVCS["prosumer / telemetry / matching / settlement"]
                    PG2[("postgres:16-alpine<br/>Persistent EBS Volume (pgdata)")]
                end
            end
        end
    end

    Internet --> IGW --> SG --> RP
    RP --> FE2
    RP --> GW2
    GW2 --> SVCS
    SVCS --> PG2
    SVCS -.-> CS2
    SVCS -.-> EU2
```

---

## 7. CI/CD Pipeline Diagram (`.github/workflows/ci.yml`)

```mermaid
flowchart LR
    Push["Git Push / Pull Request"] --> BE["Job 1: Backend<br/>Maven 8 modules + Contracts + JaCoCo"]
    Push --> FE["Job 2: Frontend<br/>ESLint + Unit Tests + Vite Build + npm audit"]
    Push --> INFRA["Job 4: Infrastructure<br/>Docker Compose Config + Terraform fmt/init/validate"]
    BE --> E2E["Job 3: End-to-End<br/>Live Stack + API E2E + Playwright Chromium"]
    FE --> E2E
```
