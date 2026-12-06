-- Run SELECT * FROM audit.verify_chain(); to check a consistent snapshot of the journal.
CREATE FUNCTION audit.verify_chain()
RETURNS TABLE (is_valid boolean, first_broken_id bigint)
LANGUAGE sql STABLE AS $$
    WITH ordered_entries AS (
        SELECT e.*,
               row_number() OVER journal_order AS expected_id,
               lag(hash, 1, decode(repeat('00', 32), 'hex')) OVER journal_order AS expected_prev_hash
        FROM audit.audit_entries e
        WINDOW journal_order AS (ORDER BY id)
    ),
    broken_entries AS (
        SELECT id
        FROM ordered_entries
        WHERE id <> expected_id
           OR prev_hash <> expected_prev_hash
           OR hash <> sha256(prev_hash || record_send(ROW(
                id, received_at, service, event_type, event_seconds, event_nanos,
                user_id, session_id, resource_id, ticket_id, outcome, reason,
                detail, action, permission
           )))
    )
    SELECT min(id) IS NULL, min(id) FROM broken_entries;
$$;
