CREATE TABLE telemetry (
    reading_id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    prosumer_id       BIGINT NOT NULL,
    energy_generated  DECIMAL(10,3) NOT NULL,
    energy_consumed   DECIMAL(10,3) NOT NULL,
    recorded_at       TIMESTAMP NOT NULL
);

CREATE INDEX idx_telemetry_prosumer_recorded ON telemetry (prosumer_id, recorded_at DESC);
