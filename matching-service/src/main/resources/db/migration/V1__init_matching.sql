-- Flyway migration for the docker/cloud profiles, where each service owns its own
-- database (see docker/init-db.sql). Mirrors supabase/migrations, minus foreign
-- keys that would cross service boundaries. The local default profile instead
-- uses one shared database built from supabase/migrations (Flyway disabled).
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- seller_id / buyer_id refer to prosumer-service's prosumers (no cross-database FK).
CREATE TABLE energy_listings (
    listing_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seller_id        UUID NOT NULL,
    energy_amount    NUMERIC(12,3) NOT NULL,
    remaining_energy NUMERIC(12,3) NOT NULL,
    price_per_kwh    NUMERIC(12,4) NOT NULL,
    listing_status   VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at       TIMESTAMP WITH TIME ZONE,
    CONSTRAINT energy_amount_positive CHECK (energy_amount > 0),
    CONSTRAINT remaining_energy_non_negative CHECK (remaining_energy >= 0),
    CONSTRAINT remaining_not_above_listed CHECK (remaining_energy <= energy_amount),
    CONSTRAINT price_positive CHECK (price_per_kwh > 0),
    CONSTRAINT listing_status_check CHECK (listing_status IN ('ACTIVE', 'PARTIALLY_FILLED', 'FILLED', 'PARTIALLY_MATCHED', 'MATCHED', 'CANCELLED', 'EXPIRED'))
);

CREATE INDEX idx_listings_seller ON energy_listings (seller_id);
CREATE INDEX idx_listings_status ON energy_listings (listing_status);

CREATE TABLE trades (
    trade_id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id      UUID REFERENCES energy_listings (listing_id) ON DELETE SET NULL,
    seller_id       UUID NOT NULL,
    buyer_id        UUID NOT NULL,
    energy_amount   NUMERIC(12,3) NOT NULL,
    clearing_price  NUMERIC(12,4) NOT NULL,
    trade_status    VARCHAR(30) NOT NULL DEFAULT 'MATCHED',
    idempotency_key VARCHAR(80),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT trade_energy_positive CHECK (energy_amount > 0),
    CONSTRAINT trade_price_positive CHECK (clearing_price > 0),
    CONSTRAINT seller_buyer_different CHECK (seller_id <> buyer_id),
    CONSTRAINT trade_status_check CHECK (trade_status IN ('PENDING', 'MATCHED', 'TRANSFER', 'SETTLED', 'CANCELLED', 'FAILED'))
);

CREATE INDEX idx_trades_seller ON trades (seller_id);
CREATE INDEX idx_trades_buyer ON trades (buyer_id);
CREATE INDEX idx_trades_status ON trades (trade_status);
CREATE UNIQUE INDEX uq_trades_buyer_idempotency ON trades (buyer_id, idempotency_key) WHERE idempotency_key IS NOT NULL;
