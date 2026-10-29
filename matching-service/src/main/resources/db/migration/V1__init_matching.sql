CREATE TABLE listings (
    listing_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    seller_id        BIGINT NOT NULL,
    energy_amount    DECIMAL(10,3) NOT NULL,
    available_amount DECIMAL(10,3) NOT NULL,
    price_per_unit   DECIMAL(10,2) NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_listing_status_price ON listings (status, price_per_unit);

CREATE TABLE trades (
    trade_id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    listing_id     BIGINT,
    seller_id      BIGINT NOT NULL,
    buyer_id       BIGINT NOT NULL,
    energy_amount  DECIMAL(10,3) NOT NULL,
    clearing_price DECIMAL(10,2) NOT NULL,
    trade_status   VARCHAR(20) NOT NULL DEFAULT 'MATCHED',
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_trade_status ON trades (trade_status);
