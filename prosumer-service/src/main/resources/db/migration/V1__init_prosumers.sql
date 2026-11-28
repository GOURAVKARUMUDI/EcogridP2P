-- Flyway migration for the docker/cloud profiles, where each service owns its own
-- database (see docker/init-db.sql). Mirrors supabase/migrations, minus foreign
-- keys that would cross service boundaries. The local default profile instead
-- uses one shared database built from supabase/migrations (Flyway disabled).
CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE prosumers (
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

CREATE INDEX idx_prosumers_email ON prosumers (email);
CREATE INDEX idx_prosumers_grid_node ON prosumers (grid_node_id);
