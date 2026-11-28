-- =========================================================================
-- EcoGrid P2P Platform — PostgreSQL Schema Definition
-- Database: ecogrid_p2p
-- Host: localhost:5433
-- =========================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. PROSUMERS
CREATE TABLE IF NOT EXISTS prosumers (
    prosumer_id  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name         VARCHAR(150) NOT NULL,
    email        VARCHAR(255) NOT NULL UNIQUE,
    password     VARCHAR(255) NOT NULL,
    grid_node_id VARCHAR(100) NOT NULL,
    role         VARCHAR(30)  NOT NULL DEFAULT 'PROSUMER',
    status       VARCHAR(30)  NOT NULL DEFAULT 'ACTIVE',
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT prosumer_role_check CHECK (role IN ('ADMIN', 'PROSUMER', 'BUYER', 'OPERATOR')),
    CONSTRAINT prosumer_status_check CHECK (status IN ('ACTIVE', 'INACTIVE', 'SUSPENDED'))
);

CREATE INDEX IF NOT EXISTS idx_prosumers_email ON prosumers(email);
CREATE INDEX IF NOT EXISTS idx_prosumers_grid_node ON prosumers(grid_node_id);

-- 2. AUDIT LOGS
CREATE TABLE IF NOT EXISTS audit_logs (
    audit_id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_type        VARCHAR(40) NOT NULL,
    actor_email       VARCHAR(180),
    actor_prosumer_id UUID,
    target_type       VARCHAR(40),
    target_id         VARCHAR(40),
    details           VARCHAR(500),
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_created_at ON audit_logs(created_at);
CREATE INDEX IF NOT EXISTS idx_audit_event_type ON audit_logs(event_type);

-- 3. TELEMETRY
CREATE TABLE IF NOT EXISTS telemetry (
    reading_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    prosumer_id      UUID NOT NULL REFERENCES prosumers(prosumer_id) ON DELETE CASCADE,
    energy_generated NUMERIC(12,3) NOT NULL DEFAULT 0,
    energy_consumed  NUMERIC(12,3) NOT NULL DEFAULT 0,
    recorded_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT telemetry_generated_positive CHECK (energy_generated >= 0),
    CONSTRAINT telemetry_consumed_positive CHECK (energy_consumed >= 0)
);

CREATE INDEX IF NOT EXISTS idx_telemetry_prosumer_time ON telemetry(prosumer_id, recorded_at DESC);

-- 4. ENERGY LISTINGS
CREATE TABLE IF NOT EXISTS energy_listings (
    listing_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seller_id        UUID NOT NULL REFERENCES prosumers(prosumer_id) ON DELETE RESTRICT,
    energy_amount    NUMERIC(12,3) NOT NULL,
    remaining_energy NUMERIC(12,3) NOT NULL,
    price_per_kwh    NUMERIC(12,4) NOT NULL,
    listing_status   VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at       TIMESTAMP WITH TIME ZONE,
    CONSTRAINT energy_amount_positive CHECK (energy_amount > 0),
    CONSTRAINT remaining_energy_non_negative CHECK (remaining_energy >= 0),
    CONSTRAINT price_positive CHECK (price_per_kwh > 0),
    CONSTRAINT listing_status_check CHECK (listing_status IN ('ACTIVE', 'PARTIALLY_FILLED', 'FILLED', 'PARTIALLY_MATCHED', 'MATCHED', 'CANCELLED', 'EXPIRED'))
);

CREATE INDEX IF NOT EXISTS idx_listings_seller ON energy_listings(seller_id);
CREATE INDEX IF NOT EXISTS idx_listings_status ON energy_listings(listing_status);

-- 5. TRADES
CREATE TABLE IF NOT EXISTS trades (
    trade_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id     UUID REFERENCES energy_listings(listing_id) ON DELETE SET NULL,
    seller_id      UUID NOT NULL REFERENCES prosumers(prosumer_id) ON DELETE RESTRICT,
    buyer_id       UUID NOT NULL REFERENCES prosumers(prosumer_id) ON DELETE RESTRICT,
    energy_amount  NUMERIC(12,3) NOT NULL,
    clearing_price NUMERIC(12,4) NOT NULL,
    trade_status   VARCHAR(30) NOT NULL DEFAULT 'MATCHED',
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT trade_energy_positive CHECK (energy_amount > 0),
    CONSTRAINT trade_price_positive CHECK (clearing_price > 0),
    CONSTRAINT seller_buyer_different CHECK (seller_id <> buyer_id),
    CONSTRAINT trade_status_check CHECK (trade_status IN ('PENDING', 'MATCHED', 'TRANSFER', 'SETTLED', 'CANCELLED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_trades_seller ON trades(seller_id);
CREATE INDEX IF NOT EXISTS idx_trades_buyer ON trades(buyer_id);
CREATE INDEX IF NOT EXISTS idx_trades_status ON trades(trade_status);

-- 6. SETTLEMENTS
CREATE TABLE IF NOT EXISTS settlements (
    settlement_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trade_id          UUID NOT NULL UNIQUE REFERENCES trades(trade_id) ON DELETE RESTRICT,
    transfer_amount   NUMERIC(14,2) NOT NULL,
    settlement_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    transaction_hash  VARCHAR(128),
    completed_at      TIMESTAMP WITH TIME ZONE,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT transfer_amount_positive CHECK (transfer_amount >= 0),
    CONSTRAINT settlement_status_check CHECK (settlement_status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'SETTLED', 'FAILED', 'CANCELLED'))
);

CREATE INDEX IF NOT EXISTS idx_settlements_status ON settlements(settlement_status);
