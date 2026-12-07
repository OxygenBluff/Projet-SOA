CREATE TABLE audit.audit_entries (
    id bigint PRIMARY KEY,
    received_at timestamptz NOT NULL,
    service text NOT NULL,
    event_type text NOT NULL,
    -- Preserve the sender's protobuf timestamp at its original nanosecond precision.
    event_seconds bigint NOT NULL,
    event_nanos integer NOT NULL CHECK (event_nanos BETWEEN 0 AND 999999999),
    user_id text NOT NULL,
    session_id text NOT NULL,
    resource_id text NOT NULL,
    ticket_id text NOT NULL,
    outcome text NOT NULL,
    reason text NOT NULL,
    detail text NOT NULL,
    action text NOT NULL,
    permission text NOT NULL,
    prev_hash bytea NOT NULL UNIQUE,
    hash bytea NOT NULL
);

CREATE FUNCTION audit.link_entry() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    last_id bigint;
    last_hash bytea;
BEGIN
    -- A single transaction owns the head of the chain, including when the table is empty.
    PERFORM pg_advisory_xact_lock(8085, 1);
    SELECT id, hash INTO last_id, last_hash FROM audit.audit_entries ORDER BY id DESC LIMIT 1;
    NEW.id := coalesce(last_id, 0) + 1;
    NEW.prev_hash := coalesce(last_hash, decode(repeat('00', 32), 'hex'));
    NEW.received_at := clock_timestamp();
    -- record_send encodes field types, lengths and values, avoiding ambiguous concatenations.
    NEW.hash := sha256(NEW.prev_hash || record_send(ROW(
        NEW.id, NEW.received_at, NEW.service, NEW.event_type, NEW.event_seconds, NEW.event_nanos,
        NEW.user_id, NEW.session_id, NEW.resource_id, NEW.ticket_id, NEW.outcome, NEW.reason,
        NEW.detail, NEW.action, NEW.permission
    )));
    RETURN NEW;
END;
$$;

CREATE TRIGGER link_entry BEFORE INSERT ON audit.audit_entries
    FOR EACH ROW EXECUTE FUNCTION audit.link_entry();

CREATE FUNCTION audit.reject_entry_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Audit entries are append-only';
END;
$$;

CREATE TRIGGER reject_entry_change BEFORE UPDATE OR DELETE OR TRUNCATE ON audit.audit_entries
    FOR EACH STATEMENT EXECUTE FUNCTION audit.reject_entry_change();
