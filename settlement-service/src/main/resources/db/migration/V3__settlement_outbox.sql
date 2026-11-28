-- Transactional outbox for settlement -> matching synchronization (HIGH-01)
CREATE TABLE IF NOT EXISTS settlement_outbox (
    outbox_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    settlement_id UUID NOT NULL UNIQUE REFERENCES settlements(settlement_id) ON DELETE RESTRICT,
    trade_id UUID NOT NULL UNIQUE,
    event_type VARCHAR(40) NOT NULL DEFAULT 'MARK_TRADE_SETTLED',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'DELIVERED', 'FAILED')),
    attempts INTEGER NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    max_attempts INTEGER NOT NULL DEFAULT 8 CHECK (max_attempts > 0),
    next_retry_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_error VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_settlement_outbox_pending
    ON settlement_outbox (status, next_retry_at);
