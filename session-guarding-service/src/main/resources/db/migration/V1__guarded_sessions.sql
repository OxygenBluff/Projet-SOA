CREATE TABLE sessions.guarded_sessions (
    sid uuid PRIMARY KEY,
    user_id text NOT NULL,
    last_seen timestamptz NOT NULL,
    status text NOT NULL CHECK (status IN ('ALIVE', 'DEAD'))
);
