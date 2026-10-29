-- Platform audit trail: authentication events and admin actions. Read-only
-- from the API surface (ADMIN GET /api/prosumers/admin/audit-logs) — nothing
-- ever updates or deletes a row, so it stays a trustworthy activity record.
CREATE TABLE audit_logs (
    audit_id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_type      VARCHAR(40)  NOT NULL,
    actor_email     VARCHAR(180),
    actor_prosumer_id BIGINT,
    target_type     VARCHAR(40),
    target_id       VARCHAR(40),
    details         VARCHAR(500),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_audit_created_at ON audit_logs (created_at);
CREATE INDEX idx_audit_event_type ON audit_logs (event_type);
