# EcoGrid Architecture

## 1. System overview

```mermaid
flowchart LR
    UI["React frontend<br/>(Vite, :5173)"] -->|HTTPS + Bearer JWT| GW["API Gateway<br/>:8080"]
    GW -->|lb://PROSUMER-SERVICE| PS["prosumer-service<br/>:8081"]
    GW -->|lb://TELEMETRY-SERVICE| TS["telemetry-service<br/>:8082"]
    GW -->|lb://MATCHING-SERVICE| MS["matching-service<br/>:8083"]
    GW -->|lb://SETTLEMENT-SERVICE| SS["settlement-service<br/>:8084"]
    SS -->|"http://MATCHING-SERVICE<br/>+ X-Internal-Token"| MS
    PS & TS & MS & SS & GW -. register / heartbeat .-> EU["Eureka<br/>:8761"]
    GW -. fetch registry .-> EU
    SS -. fetch registry .-> EU
    PS --- DB1[("prosumers<br/>audit_logs")]
    TS --- DB2[("telemetry")]
    MS --- DB3[("energy_listings<br/>trades")]
    SS --- DB4[("settlements<br/>wallets<br/>wallet_transactions")]
```

Each business service owns its tables. Locally all tables live in one PostgreSQL database (`ecogrid_p2p`) for convenience; in the Docker/cloud profiles each service has its own database and no foreign key crosses a service boundary.

| Concern | How it is done | Where |
|---|---|---|
| Service discovery | Eureka server; every service is a Eureka client with a unique `spring.application.name` | `eureka-server/`, each `application.properties` |
| Routing | Spring Cloud Gateway routes `lb://SERVICE-NAME` by path prefix | `api-gateway/src/main/resources/application.properties` |
| Service-to-service calls | `@LoadBalanced RestClient` to `http://MATCHING-SERVICE`, 2 s connect / 5 s read timeout | `settlement-service/.../config/LoadBalancerConfig.java`, `client/MatchingServiceClient.java` |
| Failure handling | Matching unreachable → `503 SERVICE_UNAVAILABLE`, settlement + wallet changes roll back | `MatchingServiceClient`, `SettlementService` |
| Health | Spring Boot Actuator `/actuator/health` on every service; Gateway aggregates live status at `/api/admin/services/health` | `AdminHealthController.java` |
| Correlation | Gateway adds `X-Correlation-Id` to every request and response | `CorrelationIdFilter.java` |
| Configuration | Environment variables with dev-only defaults; profiles `default` (local), `docker`, `cloud` | `application*.properties`, `.env.example` |
| API docs | springdoc OpenAPI per service, aggregated in the Gateway's Swagger UI | `OpenApiConfig.java` in each service |

Not implemented, by choice: circuit breakers (Resilience4j) and automatic retries. With a single synchronous call (settlement → matching) the timeout plus transactional rollback already gives a defined failure; automatic retry of "mark trade SETTLED" was judged riskier than letting the client retry the idempotent settlement call. Rate limiting is also not implemented.

## 2. Service discovery workflow

```mermaid
sequenceDiagram
    participant S as matching-service
    participant E as Eureka
    participant G as API Gateway
    participant C as Client
    S->>E: register MATCHING-SERVICE (host, port), then heartbeat every 10 s
    G->>E: fetch registry (cached, refreshed periodically)
    C->>G: GET /api/matching/listings
    G->>G: route matches /api/matching/** → lb://MATCHING-SERVICE
    G->>S: forward to a live instance chosen by Spring Cloud LoadBalancer
    S-->>G: 200
    G-->>C: 200 + X-Correlation-Id
    Note over E: an instance that stops heartbeating is evicted (eviction every 5 s, self-preservation off for the demo)
```

Running a second instance of a service (e.g. `PORT=8093 java -jar matching-service/target/matching-service-1.0.0.jar`) registers it under the same name; the Gateway then load-balances across both without any configuration change.

## 3. Use cases

```mermaid
flowchart LR
    P([Prosumer]) --- U1[Record generation / consumption]
    P --- U2[List surplus energy]
    P --- U3[Change price / withdraw listing]
    P --- U4[Buy energy]
    B([Buyer]) --- U4
    P --- U5[Mark energy transfer, settle, verify hash]
    B --- U5
    P --- U6[Top up simulated wallet, view ledger]
    B --- U6
    O([Operator]) --- U7[Monitor telemetry, trades, settlements, service health]
    A([Admin]) --- U7
    A --- U8[Manage users and roles, audit log]
```

## 4. Peer-to-peer trading sequence

```mermaid
sequenceDiagram
    autonumber
    actor Seller as Prosumer (seller)
    actor Buyer
    participant G as Gateway
    participant M as matching-service
    participant S as settlement-service
    Seller->>G: POST /api/matching/list {sellerId, kWh, price}
    G->>M: JWT verified, forwarded
    M-->>Seller: 201 listing ACTIVE
    Buyer->>G: POST /api/matching/match {buyerId, kWh, maxPrice} + Idempotency-Key
    G->>M: forwarded
    M->>M: candidates by price-time priority (excluding buyer's own listings)
    M->>M: SELECT … FOR UPDATE on best listing, re-check, reserve kWh
    M-->>Buyer: 200 trade MATCHED (clearing price = listing price)
    Seller->>G: PATCH /api/matching/trades/{id}/status TRANSFER
    Note over Seller,M: simulated hand-off of energy; no physical dispatch
    Buyer->>G: POST /api/settlement {tradeId}
    G->>S: forwarded
    S->>M: GET /api/matching/trades/{id} (X-Internal-Token)
    S->>S: amount = kWh × price (server-side), lock both wallets
    S->>S: debit buyer, credit seller, write 2 ledger rows, save settlement + SHA-256 hash
    S->>M: PATCH status SETTLED (X-Internal-Token)
    S-->>Buyer: 201 settlement (hash)
```

## 5. Trade state machine

```mermaid
stateDiagram-v2
    [*] --> MATCHED: buy order filled (kWh reserved on listing)
    MATCHED --> TRANSFER: party marks energy transfer
    MATCHED --> SETTLED: settlement-service only
    TRANSFER --> SETTLED: settlement-service only
    MATCHED --> CANCELLED: party / admin (kWh returned to listing)
    TRANSFER --> CANCELLED: party / admin (kWh returned to listing)
    SETTLED --> [*]
    CANCELLED --> [*]
```

`SETTLED` and `CANCELLED` are final. Only a request carrying the internal service token can set `SETTLED`, so a trade cannot be closed without a settlement and payment. Listings move `ACTIVE → PARTIALLY_FILLED → FILLED`, or to `CANCELLED` when the seller withdraws them.

## 6. Consistency across services (settlement)

There is no distributed transaction. The settlement is ordered so that every failure leaves a consistent state:

```mermaid
flowchart TD
    A[Fetch trade from matching] -->|not found / down| X1[404 / 503 — nothing written]
    A --> B{Party or admin? Already settled? Cancelled?}
    B -->|no| X2[403 / 409 — nothing written]
    B --> C[Local DB transaction in settlement-service:<br/>insert settlement, lock wallets,<br/>debit buyer, credit seller, 2 ledger rows]
    C -->|insufficient balance| X3[409 INSUFFICIENT_BALANCE — rolled back]
    C --> D[PATCH trade SETTLED in matching]
    D -->|fails or times out| X4[503 — local transaction rolled back:<br/>no settlement, no money moved]
    D --> E[Commit local transaction → 201]
```

Remaining gap (documented, not hidden): if the PATCH to matching succeeds and the settlement database then fails to commit, the trade is `SETTLED` in matching without a settlement row. This needs a database failure in a window of milliseconds; the admin "Retry settlement" action and the `verify` endpoint exist to detect and repair such records. A production system would use an outbox/saga for this step.

Within one service, `@Transactional` plus row locks give atomicity: listing reservation and trade creation in matching; wallet debits, credits and ledger rows in settlement. Idempotency: a repeated buy order with the same `Idempotency-Key` returns the original trade; a trade can only ever have one settlement (`UNIQUE(trade_id)`), and a wallet can only be debited/credited once per trade (`UNIQUE(wallet_id, trade_id, transaction_type)`).

## 7. Deployment

```mermaid
flowchart LR
    subgraph Vercel
        FE[Static React build]
    end
    subgraph Render["Render (render.yaml) or docker-compose.yml"]
        EU[eureka-server] --- GW[api-gateway]
        GW --- PS[prosumer] & TS[telemetry] & MS[matching] & SS[settlement]
    end
    subgraph Postgres["PostgreSQL (Neon / Supabase / container)"]
        D1[(ecogrid_prosumer)] & D2[(ecogrid_telemetry)] & D3[(ecogrid_matching)] & D4[(ecogrid_settlement)]
    end
    FE -->|VITE_API_BASE_URL| GW
    PS --- D1
    TS --- D2
    MS --- D3
    SS --- D4
```

## 8. What is and is not decentralised

| Term | In EcoGrid |
|---|---|
| Peer-to-peer trading | Yes, at the business level: a seller's listing is bought by a specific buyer; the platform matches and records it. |
| Distributed system | Yes: independent services, discovery, per-service data. |
| Decentralised infrastructure / blockchain | No. All services are run by one operator. The settlement hash is SHA-256 over the trade fields and lets anyone with the data detect tampering with that record, but there is no chain of blocks, no consensus and no independent nodes. It is called a "micro-ledger" throughout for that reason. |

The project brief does not require a blockchain, and one was not added for appearance. A credible extension would anchor periodic hashes of the settlement table on a public test network.
