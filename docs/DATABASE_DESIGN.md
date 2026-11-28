# EcoGrid P2P — Database Design

## 1. Architecture & Isolation
- **Engine:** PostgreSQL 16 (`postgres:16-alpine`), backed by persistent Docker volume `pgdata`.
- **Per-Service Logical Databases (Docker):** Initialized automatically by `docker/init-db.sql`: `ecogrid_prosumer`, `ecogrid_telemetry`, `ecogrid_matching`, and `ecogrid_settlement`, each managed by forward-only Flyway migrations (`V1..V3`).
- **Numeric Precision:** Energy (`NUMERIC(12,3)` kWh), Unit Prices (`NUMERIC(12,4)` INR/kWh), Wallets & Settlements (`NUMERIC(12,2)` INR, `BigDecimal` `HALF_UP`).

## 2. Entity-Relationship Diagram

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

## 3. Concurrency & Consistency Controls
- **Pessimistic Row Locking:** `ListingRepository.findByIdWithLock()` uses `SELECT ... FOR UPDATE` to prevent overselling. `EnergyRecommendationService.execute()` locks target listings in ascending UUID string order to eliminate circular wait between concurrent multi-seller batches.
- **Idempotency:** Unique partial index `uq_trades_buyer_idempotency (buyer_id, idempotency_key)` prevents duplicate trades on retried orders or batch executions (`<key>:<index>`).
- **Transactional Outbox:** `settlement-service` commits settlement, wallet debit/credit, and `settlement_outbox` atomically, with `SettlementOutboxProcessor` reliably updating `matching-service` to `SETTLED`.
