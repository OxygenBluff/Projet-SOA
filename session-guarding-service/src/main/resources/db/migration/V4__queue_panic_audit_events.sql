ALTER TABLE sessions.guarded_sessions
    ADD COLUMN audit_event_at timestamptz,
    ADD COLUMN audit_due_at timestamptz;

-- Queue events for revocations already confirmed before this sender was installed.
UPDATE sessions.guarded_sessions
SET audit_event_at = CURRENT_TIMESTAMP, audit_due_at = CURRENT_TIMESTAMP
WHERE status = 'DEAD' AND revoked_count IS NOT NULL;

CREATE INDEX guarded_sessions_pending_audit_idx
    ON sessions.guarded_sessions (audit_due_at, sid) WHERE audit_due_at IS NOT NULL;
