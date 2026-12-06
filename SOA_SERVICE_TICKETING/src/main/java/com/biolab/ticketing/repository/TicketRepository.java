package com.biolab.ticketing.repository;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.biolab.ticketing.domain.Ticket;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {

    /** Panic / logout: revoke every still-active ticket of a session. Returns how many were revoked. */
    @Modifying(clearAutomatically = true)
    @Query("update Ticket t set t.revoked = true "
         + "where t.sessionId = :sid and t.revoked = false and t.expiresAt > :now")
    int revokeActiveBySession(@Param("sid") String sid, @Param("now") Instant now);

    /** Revoke one ticket (if it is still active). Returns 1 or 0. */
    @Modifying(clearAutomatically = true)
    @Query("update Ticket t set t.revoked = true "
         + "where t.id = :id and t.revoked = false and t.expiresAt > :now")
    int revokeActiveById(@Param("id") UUID id, @Param("now") Instant now);
}
