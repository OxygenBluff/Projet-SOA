package com.biolab.audit;

import java.time.Instant;

import com.biolab.audit.v1.AuditEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(schema = "audit", name = "audit_entries")
public class AuditEntry {
    // PostgreSQL assigns these values while holding the lock on the hash chain.
    @Id
    @Generated
    private Long id;
    @Generated
    @Column(name = "received_at")
    private Instant receivedAt;
    @Generated
    @Column(name = "prev_hash")
    private byte[] previousHash;
    @Generated
    private byte[] hash;

    private String service;
    private String eventType;
    private long eventSeconds;
    private int eventNanos;
    private String userId;
    private String sessionId;
    private String resourceId;
    private String ticketId;
    private String outcome;
    private String reason;
    private String detail;
    private String action;
    private String permission;

    protected AuditEntry() {
        // Used by JPA when reading an existing row.
    }

    AuditEntry(AuditEvent event) {
        service = event.getService();
        eventType = event.getEventType();
        eventSeconds = event.getTimestamp().getSeconds();
        eventNanos = event.getTimestamp().getNanos();
        userId = event.getUserId();
        sessionId = event.getSessionId();
        resourceId = event.getResourceId();
        ticketId = event.getTicketId();
        outcome = event.getOutcome();
        reason = event.getReason();
        detail = event.getDetail();
        action = event.getAction();
        permission = event.getPermission();
    }
}
