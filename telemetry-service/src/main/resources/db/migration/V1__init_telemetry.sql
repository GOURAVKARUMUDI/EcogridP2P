-- Flyway migration for the docker/cloud profiles, where each service owns its own
-- database (see docker/init-db.sql). Mirrors supabase/migrations, minus foreign
-- keys that would cross service boundaries. The local default profile instead
-- uses one shared database built from supabase/migrations (Flyway disabled).
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- prosumer_id refers to prosumer-service's prosumers table (no cross-database FK).
CREATE TABLE telemetry (
    reading_id       UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    prosumer_id      UUID NOT NULL,
    energy_generated NUMERIC(12,3) NOT NULL DEFAULT 0,
    energy_consumed  NUMERIC(12,3) NOT NULL DEFAULT 0,
    recorded_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT telemetry_generated_positive CHECK (energy_generated >= 0),
    CONSTRAINT telemetry_consumed_positive CHECK (energy_consumed >= 0)
);

CREATE INDEX idx_telemetry_prosumer_time ON telemetry (prosumer_id, recorded_at DESC);
