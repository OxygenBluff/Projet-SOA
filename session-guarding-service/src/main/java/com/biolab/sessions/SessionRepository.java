package com.biolab.sessions;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface SessionRepository extends Repository<GuardedSession, UUID> {
    // Insert or refresh atomically. A concurrent heartbeat cannot revive a dead session.
    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO sessions.guarded_sessions AS s (sid, user_id, last_seen, status)
            VALUES (:sid, :userId, clock_timestamp(), 'ALIVE')
            ON CONFLICT (sid) DO UPDATE
                SET last_seen = greatest(s.last_seen, clock_timestamp())
                WHERE s.status = 'ALIVE' AND s.user_id = excluded.user_id
            """, nativeQuery = true)
    int heartbeat(@Param("sid") UUID sid, @Param("userId") String userId);

    // Use the database clock, as heartbeat() does. Recheck the row as part of the update.
    @Transactional
    @Modifying
    @Query(value = """
            UPDATE sessions.guarded_sessions SET status = 'DEAD', revocation_due_at = CURRENT_TIMESTAMP
            WHERE status = 'ALIVE' AND last_seen < CURRENT_TIMESTAMP - INTERVAL '6.5 seconds'
            """, nativeQuery = true)
    int expireInactiveSessions();

    // A short lease lets another worker retry after a crash. Commit before the network call.
    @Transactional
    @Query(value = """
            WITH candidate AS (
                SELECT sid FROM sessions.guarded_sessions
                WHERE status = 'DEAD' AND revoked_count IS NULL AND revocation_due_at <= CURRENT_TIMESTAMP
                ORDER BY revocation_due_at, sid LIMIT 1 FOR UPDATE SKIP LOCKED
            ), claimed AS (
                UPDATE sessions.guarded_sessions s SET revocation_due_at = CURRENT_TIMESTAMP + INTERVAL '10 seconds'
                FROM candidate WHERE s.sid = candidate.sid RETURNING s.sid
            ) SELECT sid FROM claimed
            """, nativeQuery = true)
    Optional<UUID> claimPendingRevocation();

    @Transactional
    @Modifying
    @Query(value = """
            UPDATE sessions.guarded_sessions
            SET revoked_count = :count, audit_event_at = CURRENT_TIMESTAMP, audit_due_at = CURRENT_TIMESTAMP
            WHERE sid = :sid AND status = 'DEAD' AND revoked_count IS NULL
            """, nativeQuery = true)
    void confirmRevocation(@Param("sid") UUID sid, @Param("count") int count);

    interface PendingPanic {
        UUID getSid();
        String getUserId();
        int getRevokedCount();
        Instant getEventTime();
    }

    @Transactional
    @Query(value = """
            WITH candidate AS (
                SELECT sid FROM sessions.guarded_sessions WHERE audit_due_at <= CURRENT_TIMESTAMP
                ORDER BY audit_due_at, sid LIMIT 1 FOR UPDATE SKIP LOCKED
            ), claimed AS (
                UPDATE sessions.guarded_sessions s SET audit_due_at = CURRENT_TIMESTAMP + INTERVAL '10 seconds'
                FROM candidate WHERE s.sid = candidate.sid
                RETURNING s.sid, s.user_id, s.revoked_count, s.audit_event_at
            )
            SELECT sid, user_id AS "userId", revoked_count AS "revokedCount", audit_event_at AS "eventTime"
            FROM claimed
            """, nativeQuery = true)
    Optional<PendingPanic> claimPendingPanic();

    @Modifying
    @Transactional
    @Query(value = "UPDATE sessions.guarded_sessions SET audit_due_at = NULL WHERE sid = :sid AND audit_due_at IS NOT NULL",
            nativeQuery = true)
    void confirmPanicRecorded(@Param("sid") UUID sid);
}
