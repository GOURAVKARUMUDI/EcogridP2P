# Database Architecture, Trading Workflow & Transactional Outbox Consistency

## 1. Database & Migration Strategy

- **Local Development & CI:** Single PostgreSQL database (`ecogrid_p2p`) initialized from `supabase/migrations/*.sql` + `supabase/seed.sql` (UUID primary keys, `NUMERIC(12,3)` energy quantities, `NUMERIC(10,4)` prices, `NUMERIC(12,2)` money amounts, CHECK constraints, foreign keys, and partial/composite indexes).
- **Docker Compose (`docker` profile):** Per-service isolated PostgreSQL databases (`ecogrid_prosumer`, `ecogrid_telemetry`, `ecogrid_matching`, `ecogrid_settlement`) created by `docker/init-db.sql` and migrated automatically via Flyway (`*/src/main/resources/db/migration/`).
- **Zero Destructive Test Interference:** Automated tests target isolated test UUIDs with explicit cleanup (`@AfterEach`) against local/CI PostgreSQL only — never production Supabase.

## 2. Complete P2P Energy Trading Sequence Diagram

```mermaid
sequenceDiagram
    actor Prosumer
    actor Buyer
    participant GW as API Gateway
    participant TS as Telemetry (:8082)
    participant MS as Matching (:8083)
    participant SS as Settlement (:8084)
    participant DB as PostgreSQL

    Prosumer->>GW: POST /api/telemetry (gen=25, cons=6.5)
    GW->>TS: Save reading -> netSurplus=18.5 kWh
    TS->>DB: INSERT telemetry

    Prosumer->>GW: POST /api/matching/list (100 kWh @ 0.10)
    GW->>MS: Create ACTIVE listing
    MS->>DB: INSERT energy_listings

    Buyer->>GW: POST /api/wallet/deposit (10.00 INR simulated)
    GW->>SS: Lock wallet FOR UPDATE, credit balance + ledger row
    SS->>DB: UPDATE wallets + INSERT wallet_transactions

    Buyer->>GW: POST /api/matching/match (40 kWh, Idempotency-Key)
    GW->>MS: SELECT listing FOR UPDATE (price-time priority, no self-trade)
    MS->>DB: UPDATE energy_listings (avail=60, PARTIALLY_FILLED) + INSERT trades (MATCHED)

    Prosumer->>GW: PATCH /api/matching/trades/{id}/status -> TRANSFER
    GW->>MS: Validate state machine MATCHED -> TRANSFER
    MS->>DB: UPDATE trades SET status=TRANSFER

    Prosumer->>GW: POST /api/settlement {tradeId}
    GW->>SS: Orchestrate atomic settlement + outbox
```

## 3. Transactional Outbox & Race-Condition Protection Sequence

```mermaid
sequenceDiagram
    participant SS as Settlement Service (:8084)
    participant DB as PostgreSQL
    participant OB as SettlementOutboxProcessor
    participant MS as Matching Service (:8083)

    SS->>MS: GET /api/matching/trades/{id} (X-Internal-Token)
    MS-->>SS: 200 OK (sellerId, buyerId, kWh, price, status=TRANSFER)
    SS->>SS: Compute transferAmount = kWh * price on server
    SS->>MS: PATCH /trades/{id}/status -> SETTLING (lock against cancel)

    rect rgb(235, 248, 235)
        Note over SS,DB: Single Atomic Local Transaction (NO HTTP calls inside)
        SS->>DB: INSERT settlements (status=PROCESSING, UNIQUE trade_id, SHA-256 hash)
        SS->>DB: Lock buyer & seller wallets in deterministic UUID order (deadlock-free)
        SS->>DB: Debit buyer, Credit seller + 2 wallet_transactions rows
        SS->>DB: INSERT settlement_outbox (status=PENDING, attempts=0)
    end

    alt Concurrent duplicate POST /api/settlement hits UNIQUE(trade_id)
        SS->>DB: Check findByTradeId -> EXISTS!
        SS-->>SS: DO NOT revert SETTLING lock; return 409 SETTLEMENT_CONFLICT
    else Insufficient balance rolls back local tx
        SS->>MS: Best-effort revert SETTLING -> TRANSFER/MATCHED
    end

    SS->>OB: Post-commit immediate delivery
    OB->>MS: PATCH /trades/{id}/status -> SETTLED (idempotent)
    alt Matching UP
        MS-->>OB: 200 OK
        OB->>DB: Mark outbox=DELIVERED & settlement=SETTLED
    else Matching temporarily DOWN
        OB->>DB: Increment attempts, exponential backoff min(2^n, 60s), keep PROCESSING
        Note over OB,MS: Scheduled poller (5s) heals automatically upon restart
    end

    Note over MS,SS: Stale SETTLING Lease Sweep Guard (Split-Brain Fix)
    MS->>SS: GET /api/settlement/internal/trade/{id}/status (X-Internal-Token)
    alt 200 COMMITTED
        MS->>DB: Heal trade directly to SETTLED (NEVER reopen to TRANSFER)
    else 404 NOT_FOUND
        MS->>DB: Safe crash recovery: revert SETTLING -> TRANSFER
    else Settlement UNAVAILABLE
        MS->>MS: Hold SETTLING lock safely until next sweep
    end
```

## 4. Documented Consistency Guarantees

- **Atomicity (within Settlement DB):** Settlement record, buyer wallet debit, seller wallet credit, append-only `wallet_transactions` rows, and `settlement_outbox` event commit or roll back together in one PostgreSQL transaction.
- **No Double-Spending under Concurrency:** Verified with a 4-thread simultaneous PostgreSQL race test (`SettlementConsistencyPostgresTest.concurrentSettlementAttempts_preventDoubleSpend_andDoNotRevertLock`): exactly 1 thread succeeds, 3 receive `SettlementConflictException` (409), buyer is debited once, and the `SETTLING` lock is never reverted by losing threads.
- **At-Least-Once Outbox Delivery + Idempotent Receiver:** Outbox events survive crashes and temporary Matching outages with bounded exponential backoff (`min(2^attempts, 60s)`). Duplicate `SETTLED` deliveries are idempotent in `TradeService`.
- **No Split-Brain Reopening of Settled Trades:** `TradeService.releaseStaleSettlingTrades()` verifies with `SettlementVerificationClient` before releasing any stale `SETTLING` trade; committed settlements heal directly to `SETTLED` and unavailable Settlement Service holds the lock safely.
- **Explicit Limitation:** EcoGrid provides **eventual cross-service consistency via transactional outbox with idempotent delivery** — not distributed 2PC or global exactly-once execution.
