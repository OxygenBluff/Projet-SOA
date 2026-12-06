CREATE INDEX guarded_sessions_alive_last_seen_idx
    ON sessions.guarded_sessions (last_seen)
    WHERE status = 'ALIVE';
