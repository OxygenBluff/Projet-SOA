package com.biolab.sessions;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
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
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        classes = {SessionGuardingApplication.class, HeartbeatTest.Fixtures.class})
class HeartbeatTest {
    private static final KeyPair TEST_KEY = Jwts.SIG.RS256.keyPair().build();

    @TestConfiguration(proxyBeanMethods = false)
    static class Fixtures {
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
