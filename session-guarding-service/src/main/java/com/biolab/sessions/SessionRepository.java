package com.biolab.sessions;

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
            UPDATE sessions.guarded_sessions SET status = 'DEAD'
            WHERE status = 'ALIVE' AND last_seen < CURRENT_TIMESTAMP - INTERVAL '6.5 seconds'
            """, nativeQuery = true)
    int expireInactiveSessions();
}
