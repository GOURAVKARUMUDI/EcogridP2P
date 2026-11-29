-- =============================================================================
-- EcoGrid P2P — Safe Read-Only Database Verification Queries (Azure PostgreSQL)
-- Never selects password_hash or secrets. Run per logical database:
--   ecogrid_prosumer | ecogrid_telemetry | ecogrid_matching | ecogrid_settlement
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Database: ecogrid_prosumer (Users, Roles, Audit Logs)
-- -----------------------------------------------------------------------------
-- All registered users (sanitized — password_hash excluded; shows hash prefix length only)
SELECT prosumer_id, name, email, grid_node_id, role, status,
       left(password, 4) AS hash_prefix, length(password) AS hash_len,
       created_at, updated_at
FROM prosumers
ORDER BY created_at DESC
LIMIT 25;

-- Filter by synthetic test email prefix (replace 'accept-%' as needed)
SELECT prosumer_id, name, email, role, status, created_at
FROM prosumers
WHERE email LIKE 'accept-%'
ORDER BY created_at DESC;

-- Role distribution summary
SELECT role, status, count(*) AS user_count
FROM prosumers
GROUP BY role, status
ORDER BY role, status;

-- Recent authentication & security audit trail
SELECT audit_id, event_type, actor_email, actor_prosumer_id, target_type, details, created_at
FROM audit_logs
ORDER BY created_at DESC
LIMIT 20;

-- -----------------------------------------------------------------------------
-- 2. Database: ecogrid_telemetry (Smart Meter Readings)
-- -----------------------------------------------------------------------------
SELECT reading_id, prosumer_id, energy_generated, energy_consumed, net_surplus, recorded_at
FROM telemetry
ORDER BY recorded_at DESC
LIMIT 20;

-- -----------------------------------------------------------------------------
-- 3. Database: ecogrid_matching (Energy Listings & Trades)
-- -----------------------------------------------------------------------------
SELECT listing_id, seller_id, energy_amount, remaining_energy, price_per_kwh,
       listing_status, created_at, expires_at
FROM energy_listings
ORDER BY created_at DESC
LIMIT 20;

SELECT trade_id, listing_id, seller_id, buyer_id, energy_amount, clearing_price,
       trade_status, idempotency_key, created_at, updated_at
FROM trades
ORDER BY created_at DESC
LIMIT 20;

-- Listing-to-Trade relationship join
SELECT t.trade_id, t.trade_status, t.energy_amount AS traded_kwh, t.clearing_price,
       l.listing_status, l.energy_amount AS listed_kwh, l.remaining_energy
FROM trades t
LEFT JOIN energy_listings l ON t.listing_id = l.listing_id
ORDER BY t.created_at DESC
LIMIT 20;

-- -----------------------------------------------------------------------------
-- 4. Database: ecogrid_settlement (Simulated Wallets, Settlements & Outbox)
-- -----------------------------------------------------------------------------
SELECT wallet_id, owner_id, balance, currency, updated_at
FROM wallets
ORDER BY updated_at DESC
LIMIT 20;

SELECT settlement_id, trade_id, transfer_amount, settlement_status,
       left(transaction_hash, 16) || '...' AS tx_hash_preview, completed_at
FROM settlements
ORDER BY completed_at DESC
LIMIT 20;

SELECT wt.transaction_id, w.owner_id, wt.type, wt.amount, wt.balance_after,
       wt.trade_id, wt.settlement_id, wt.created_at
FROM wallet_transactions wt
JOIN wallets w ON wt.wallet_id = w.wallet_id
ORDER BY wt.created_at DESC
LIMIT 25;

SELECT outbox_id, trade_id, status, retry_count, created_at, updated_at
FROM settlement_outbox
ORDER BY created_at DESC
LIMIT 20;
