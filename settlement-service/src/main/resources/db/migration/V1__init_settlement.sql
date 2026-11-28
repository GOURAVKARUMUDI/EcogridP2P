-- Flyway migration for the docker/cloud profiles, where each service owns its own
-- database (see docker/init-db.sql). Mirrors supabase/migrations, minus foreign
-- keys that would cross service boundaries. The local default profile instead
-- uses one shared database built from supabase/migrations (Flyway disabled).
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- trade_id refers to matching-service's trades (no cross-database FK); UNIQUE
-- guarantees one settlement per trade even under concurrent requests.
CREATE TABLE settlements (
    settlement_id     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    trade_id          UUID NOT NULL UNIQUE,
    transfer_amount   NUMERIC(14,2) NOT NULL,
    settlement_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    transaction_hash  VARCHAR(128),
    completed_at      TIMESTAMP WITH TIME ZONE,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT transfer_amount_positive CHECK (transfer_amount >= 0),
    CONSTRAINT settlement_status_check CHECK (settlement_status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'SETTLED', 'FAILED', 'CANCELLED'))
);

CREATE INDEX idx_settlements_status ON settlements (settlement_status);
