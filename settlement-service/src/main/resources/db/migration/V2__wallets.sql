-- Flyway migration for the docker/cloud profiles, where each service owns its own
-- database (see docker/init-db.sql). Mirrors supabase/migrations, minus foreign
-- keys that would cross service boundaries. The local default profile instead
-- uses one shared database built from supabase/migrations (Flyway disabled).
-- Simulated wallets and the append-only ledger. Wallet money is NOT real.
-- One wallet per user. owner_id is the prosumer_id from prosumer-service;
-- deliberately no cross-service foreign key (each service owns its tables).
CREATE TABLE wallets (
    wallet_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id    UUID NOT NULL UNIQUE,
    balance     NUMERIC(14,2) NOT NULL DEFAULT 0,
    version     BIGINT NOT NULL DEFAULT 0,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT wallet_balance_non_negative CHECK (balance >= 0)
);

-- Append-only: the API never updates or deletes ledger rows.
CREATE TABLE wallet_transactions (
    transaction_id   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    wallet_id        UUID NOT NULL REFERENCES wallets(wallet_id) ON DELETE RESTRICT,
    trade_id         UUID,
    settlement_id    UUID,
    transaction_type VARCHAR(20) NOT NULL,
    amount           NUMERIC(14,2) NOT NULL,
    balance_after    NUMERIC(14,2) NOT NULL,
    description      VARCHAR(255),
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT wallet_tx_type_check CHECK (transaction_type IN ('DEPOSIT', 'DEBIT', 'CREDIT')),
    CONSTRAINT wallet_tx_amount_positive CHECK (amount > 0),
    CONSTRAINT wallet_tx_balance_non_negative CHECK (balance_after >= 0)
);

CREATE INDEX idx_wallet_tx_wallet_time ON wallet_transactions (wallet_id, created_at DESC);
-- A trade can debit the buyer once and credit the seller once — never twice.
CREATE UNIQUE INDEX uq_wallet_tx_trade_type
    ON wallet_transactions (wallet_id, trade_id, transaction_type) WHERE trade_id IS NOT NULL;
