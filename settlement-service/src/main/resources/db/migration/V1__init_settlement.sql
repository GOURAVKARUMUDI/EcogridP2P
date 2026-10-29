CREATE TABLE settlements (
    settlement_id     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trade_id          BIGINT NOT NULL,
    transfer_amount   DECIMAL(12,2) NOT NULL,
    settlement_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    transaction_hash  VARCHAR(64) NOT NULL,
    completed_at      TIMESTAMP NOT NULL
);

CREATE INDEX idx_settlement_trade ON settlements (trade_id);
