ALTER TABLE sessions.guarded_sessions
    ADD COLUMN revocation_due_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN revoked_count integer CHECK (revoked_count >= 0);

-- NULL means outstanding, including DEAD sessions created before this migration.
CREATE INDEX guarded_sessions_pending_revocation_idx
    ON sessions.guarded_sessions (revocation_due_at, sid)
    WHERE status = 'DEAD' AND revoked_count IS NULL;
