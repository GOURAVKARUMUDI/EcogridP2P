-- Flyway migration for the docker/cloud profiles, where each service owns its own
-- database (see docker/init-db.sql). Mirrors supabase/migrations, minus foreign
-- keys that would cross service boundaries. The local default profile instead
-- uses one shared database built from supabase/migrations (Flyway disabled).
-- Platform audit trail: authentication events and admin actions. Read-only
-- from the API surface (ADMIN GET /api/prosumers/admin/audit-logs).
CREATE TABLE audit_logs (
    audit_id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_type        VARCHAR(40) NOT NULL,
    actor_email       VARCHAR(180),
    actor_prosumer_id UUID,
    target_type       VARCHAR(40),
    target_id         VARCHAR(40),
    details           VARCHAR(500),
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_audit_created_at ON audit_logs (created_at);
CREATE INDEX idx_audit_event_type ON audit_logs (event_type);
