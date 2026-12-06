package com.biolab.audit;

import com.biolab.audit.v1.AuditEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class AuditJournal {
    private final JdbcTemplate jdbc;

    public AuditJournal(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void append(AuditEvent event) {
        jdbc.update("""
                INSERT INTO audit.audit_entries
                    (service, event_type, event_seconds, event_nanos, user_id, session_id,
                     resource_id, ticket_id, outcome, reason, detail, action, permission)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                event.getService(), event.getEventType(),
                event.getTimestamp().getSeconds(), event.getTimestamp().getNanos(),
                event.getUserId(), event.getSessionId(), event.getResourceId(), event.getTicketId(),
                event.getOutcome(), event.getReason(), event.getDetail(), event.getAction(), event.getPermission());
    }
}
