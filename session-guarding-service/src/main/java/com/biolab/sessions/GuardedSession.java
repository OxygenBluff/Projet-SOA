package com.biolab.sessions;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(schema = "sessions", name = "guarded_sessions")
public class GuardedSession {
    @Id
    private UUID sid;
    private String userId;
    private Instant lastSeen;
    private String status;

    protected GuardedSession() {}
}
