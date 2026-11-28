# EcoGrid P2P — Phase 3 Database Documentation

## Architecture
- **Engine:** PostgreSQL 16 (`postgres:16-alpine` in Docker Compose & CI).
- **Logical Isolation (Docker/Cloud):** Four independent databases initialized by `docker/init-db.sql`: `ecogrid_prosumer`, `ecogrid_telemetry`, `ecogrid_matching`, `ecogrid_settlement`, each managed by forward-only Flyway migrations (`V1..V3`).
- **Local/CI Shared Mode:** Single database `ecogrid_p2p` initialized from `supabase/migrations/*.sql` + `supabase/seed.sql`.
- **Phase 3 Schema Impact:** Zero destructive migrations required. The Smart Energy Optimizer reuses existing `energy_listings` (including `expires_at` and `remaining_energy`) and `trades` (including `uq_trades_buyer_idempotency` on `(buyer_id, idempotency_key)` for batch `<key>:<index>` replay protection) with 100% backward compatibility.

## Concurrency & Precision Guarantees
- Energy quantities: `NUMERIC(12,3)` (kWh).
- Unit prices: `NUMERIC(12,4)` (INR/kWh).
- Wallet/settlement amounts: `NUMERIC(12,2)` (INR, `BigDecimal` `HALF_UP`).
- Row-level locking: `SELECT ... FOR UPDATE` (`PESSIMISTIC_WRITE`) in deterministic ascending UUID order during multi-seller optimizer execution to eliminate deadlocks and prevent overselling.
