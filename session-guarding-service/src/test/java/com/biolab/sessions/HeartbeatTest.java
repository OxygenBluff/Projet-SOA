package com.biolab.sessions;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;

import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.DynamicPropertyRegistrar;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        classes = {SessionGuardingApplication.class, HeartbeatTest.Fixtures.class})
class HeartbeatTest {
    private static final KeyPair TEST_KEY = Jwts.SIG.RS256.keyPair().build();

    @TestConfiguration(proxyBeanMethods = false)
    static class Fixtures {
        @Bean(destroyMethod = "close")
        AuditStub auditStub() throws IOException {
            return new AuditStub();
        }

        @Bean
        DynamicPropertyRegistrar auditAddress(AuditStub audit) {
            return registry -> registry.add("sessions.audit-address", audit::address);
        }

        @Bean(destroyMethod = "close")
        TicketingStub ticketingStub() throws IOException {
            return new TicketingStub();
        }

        @Bean
        DynamicPropertyRegistrar ticketingAddress(TicketingStub ticketing) {
            return registry -> registry.add("sessions.ticketing-url", ticketing::url);
        }

        @Bean(destroyMethod = "close")
        EmbeddedPostgres postgres() throws IOException {
            return EmbeddedPostgres.start();
        }

        @Bean
        DataSource dataSource(EmbeddedPostgres postgres) {
            return postgres.getPostgresDatabase();
        }

        @Bean
        @Primary
        IdentityTokenVerifier testVerifier() {
            String pem = Base64.getEncoder().encodeToString(TEST_KEY.getPublic().getEncoded());
            return new IdentityTokenVerifier(new ByteArrayResource(pem.getBytes(StandardCharsets.US_ASCII)));
        }
    }

    @LocalServerPort int port;
    @Autowired EntityManager db;
    @Autowired TransactionTemplate tx;
    @Autowired ObjectMapper json;
    @Autowired TicketingStub ticketing;
    @Autowired AuditStub audit;
    private final HttpClient browser = HttpClient.newHttpClient();

    private JwtBuilder access(UUID sid) {
        return Jwts.builder().subject("researcher-42").claim("sid", sid.toString())
                .claim("clearance", 1).claim("roles", List.of("ROLE_RESEARCHER"))
                .expiration(Date.from(Instant.now().plusSeconds(900))).signWith(TEST_KEY.getPrivate(), Jwts.SIG.RS256);
    }

    private HttpResponse<String> ping(String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/sessions/heartbeat"))
                .POST(HttpRequest.BodyPublishers.noBody());
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return browser.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    record State(String userId, Instant lastSeen, String status) {}

    private State state(UUID sid) {
        return db.createQuery("""
                select s.userId, s.lastSeen, s.status from GuardedSession s where s.sid = :sid
                """, State.class).setParameter("sid", sid).getSingleResultOrNull();
    }

    private void assertUnauthorized(HttpResponse<String> response, String code) {
        assertEquals(401, response.statusCode());
        var body = json.readTree(response.body());
        assertEquals(401, body.get("errorStatus").asInt());
        assertEquals(code, body.get("errorCode").asString());
        assertFalse(body.get("errorMessage").asString().isBlank());
        Instant.parse(body.get("errorTimeStamp").asString());
    }

    @Test
    void aSecondHeartbeatRefreshesTheSameSession() throws Exception {
        UUID sid = UUID.randomUUID();
        String token = access(sid).compact();
        assertEquals(200, ping(token).statusCode());
        State first = state(sid);
        assertEquals("ALIVE", first.status());
        assertEquals("researcher-42", first.userId());
        assertEquals(200, ping(token).statusCode());
        assertTrue(state(sid).lastSeen().isAfter(first.lastSeen()));
    }

    @Test
    void schedulerExpiresOnlyTheSilentSession() throws Exception {
        UUID silent = UUID.randomUUID();
        UUID active = UUID.randomUUID();
        String silentToken = access(silent).compact();
        String activeToken = access(active).compact();
        assertEquals(200, ping(silentToken).statusCode());
        State initial = state(silent);
        assertEquals(200, ping(activeToken).statusCode());

        // Both sessions belong to the same user. Only the second browser keeps pinging.
        await().pollInterval(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            assertEquals(200, ping(activeToken).statusCode());
            assertEquals("DEAD", state(silent).status());
        });
        assertUnauthorized(ping(silentToken), "SESSION_REJECTED");
        assertEquals(initial.lastSeen(), state(silent).lastSeen());
        assertEquals("ALIVE", state(active).status());
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertEquals(2, revokedCount(silent)));
        assertFalse(ticketing.calls.containsKey(active));
    }

    private Integer revokedCount(UUID sid) {
        return (Integer) db.createNativeQuery("SELECT revoked_count FROM sessions.guarded_sessions WHERE sid = :sid")
                .setParameter("sid", sid).getSingleResult();
    }

    @Test
    void anotherWorkerRecoversAnAbandonedClaim(@Autowired SessionRepository sessions) {
        UUID sid = UUID.randomUUID();
        tx.executeWithoutResult(ignored -> {
            sessions.heartbeat(sid, "restart-test");
            db.createNativeQuery("""
                    UPDATE sessions.guarded_sessions SET status = 'DEAD', revocation_due_at = '-infinity'
                    WHERE sid = :sid
                    """).setParameter("sid", sid).executeUpdate();
            assertEquals(sid, sessions.claimPendingRevocation().orElseThrow());
        });
        // The first worker stops here. Only its committed claim survives.
        assertNull(revokedCount(sid));
        assertFalse(audit.attempts.containsKey(sid));
        assertFalse(ticketing.calls.containsKey(sid));
        await().atMost(Duration.ofSeconds(16)).untilAsserted(() -> assertEquals(2, revokedCount(sid)));
        assertEquals(1, ticketing.calls.get(sid));
    }

    @Test
    void retriesUnconfirmedRevocationsAndAcceptsZeroAfterRecovery() throws Exception {
        UUID sid = UUID.randomUUID();
        ticketing.replies.put(sid, new TicketingStub.Reply(503, ""));
        String token = access(sid).compact();
        assertEquals(200, ping(token).statusCode());
        tx.executeWithoutResult(ignored -> db.createNativeQuery("""
                UPDATE sessions.guarded_sessions SET last_seen = CURRENT_TIMESTAMP - INTERVAL '1 minute'
                WHERE sid = :sid
                """).setParameter("sid", sid).executeUpdate());
        await().atMost(Duration.ofSeconds(6)).until(() -> ticketing.calls.getOrDefault(sid, 0) >= 1);
        assertUnauthorized(ping(token), "SESSION_REJECTED");
        assertNull(revokedCount(sid));
        assertFalse(audit.attempts.containsKey(sid));

        // An HTTP 200 without the required count is still an unconfirmed write.
        ticketing.replies.put(sid, new TicketingStub.Reply(200, ""));
        await().atMost(Duration.ofSeconds(16)).until(() -> ticketing.calls.get(sid) >= 2);
        ticketing.replies.put(sid, new TicketingStub.Reply(200, "<t:revokedCount>0</t:revokedCount>"));
        await().atMost(Duration.ofSeconds(16)).untilAsserted(() -> assertEquals(0, revokedCount(sid)));
        assertTrue(ticketing.calls.get(sid) >= 3);
        assertEquals("DEAD", state(sid).status());
        await().atMost(Duration.ofSeconds(5)).until(() -> audit.attempts.containsKey(sid)
                && !audit.attempts.get(sid).isEmpty());
        assertEquals("revoked=0", audit.attempts.get(sid).get(0).getDetail());
    }

    @Test
    void retriesTheSamePanicEventWithoutRevokingTwice() throws Exception {
        UUID sid = UUID.randomUUID();
        audit.unavailable.add(sid);
        assertEquals(200, ping(access(sid).compact()).statusCode());
        tx.executeWithoutResult(ignored -> db.createNativeQuery("""
                UPDATE sessions.guarded_sessions SET last_seen = CURRENT_TIMESTAMP - INTERVAL '1 minute'
                WHERE sid = :sid
                """).setParameter("sid", sid).executeUpdate());

        await().atMost(Duration.ofSeconds(6)).until(() -> !audit.attempts.getOrDefault(sid, List.of()).isEmpty());
        assertEquals(2, revokedCount(sid));
        var first = audit.attempts.get(sid).get(0);
        assertEquals("PANIC_TRIGGERED", first.getEventType());
        assertEquals("session-guarding-service", first.getService());
        assertEquals("researcher-42", first.getUserId());
        assertEquals("HEARTBEAT_TIMEOUT", first.getReason());
        assertEquals("revoked=2", first.getDetail());
        assertTrue(first.hasTimestamp());
        audit.unavailable.remove(sid);
        await().atMost(Duration.ofSeconds(16)).until(() -> (Boolean) db.createNativeQuery("""
                SELECT audit_event_at IS NOT NULL AND audit_due_at IS NULL
                FROM sessions.guarded_sessions WHERE sid = :sid
                """).setParameter("sid", sid).getSingleResult());
        assertEquals(List.of(first, first), audit.attempts.get(sid));
        assertEquals(1, ticketing.calls.get(sid));
    }

    @Test
    void expiresOnlyAfterTheSixAndAHalfSecondBoundary(@Autowired SessionRepository sessions) {
        UUID sid = UUID.randomUUID();
        tx.executeWithoutResult(transaction -> {
            sessions.heartbeat(sid, "boundary-test");
            // CURRENT_TIMESTAMP stays fixed for this transaction, so both boundary checks are exact.
            db.createNativeQuery("""
                    UPDATE sessions.guarded_sessions SET last_seen = CURRENT_TIMESTAMP - INTERVAL '6.5 seconds'
                    WHERE sid = :sid
                    """).setParameter("sid", sid).executeUpdate();
            sessions.expireInactiveSessions();
            assertEquals("ALIVE", state(sid).status());
            db.createNativeQuery("""
                    UPDATE sessions.guarded_sessions SET last_seen = last_seen - INTERVAL '1 microsecond'
                    WHERE sid = :sid
                    """).setParameter("sid", sid).executeUpdate();
            sessions.expireInactiveSessions();
            assertEquals("DEAD", state(sid).status());
            transaction.setRollbackOnly();
        });
    }

    @Test
    void missingExpiredRefreshAndUntrustedTokensCannotRegisterSessions() throws Exception {
        UUID sid = UUID.randomUUID();
        assertUnauthorized(ping(null), "INVALID_TOKEN");
        for (String token : List.of("invalid", access(sid).claim("type", "refresh").compact(),
                access(sid).expiration(Date.from(Instant.now().minusSeconds(30))).compact(),
                access(sid).expiration(null).compact(), access(sid).claim("sid", "invalid").compact(),
                access(sid).signWith(Jwts.SIG.RS256.keyPair().build().getPrivate(), Jwts.SIG.RS256).compact(),
                access(sid).signWith(TEST_KEY.getPrivate(), Jwts.SIG.PS256).compact())) {
            assertUnauthorized(ping(token), "INVALID_TOKEN");
        }
        assertNull(state(sid));
    }

    @Test
    void anotherUserCannotTakeOverTheSessionAndDeadSessionsStayDead() throws Exception {
        UUID sid = UUID.randomUUID();
        String token = access(sid).compact();
        assertEquals(200, ping(token).statusCode());
        State initial = state(sid);
        assertUnauthorized(ping(access(sid).subject("other-user").compact()), "SESSION_REJECTED");
        assertEquals(initial, state(sid));
        tx.executeWithoutResult(ignored -> db.createQuery("update GuardedSession s set s.status = 'DEAD' where s.sid = :sid")
                .setParameter("sid", sid).executeUpdate());
        assertUnauthorized(ping(token), "SESSION_REJECTED");
        assertEquals(new State(initial.userId(), initial.lastSeen(), "DEAD"), state(sid));
        assertEquals(200, ping(access(UUID.randomUUID()).compact()).statusCode());
    }
}
