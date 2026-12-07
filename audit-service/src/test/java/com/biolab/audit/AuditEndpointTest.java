package com.biolab.audit;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;

import com.biolab.audit.v1.AuditEvent;
import com.biolab.audit.v1.AuditServiceGrpc;
import com.google.protobuf.Timestamp;
import com.google.rpc.ErrorInfo;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.protobuf.StatusProto;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.grpc.test.autoconfigure.LocalGrpcServerPort;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = {AuditApplication.class, AuditEndpointTest.TestDatabase.class},
        properties = "spring.grpc.server.port=0")
class AuditEndpointTest {
    @TestConfiguration(proxyBeanMethods = false)
    static class TestDatabase {
        @Bean(destroyMethod = "close")
        EmbeddedPostgres postgres() throws IOException {
            return EmbeddedPostgres.start();
        }

        @Bean
        DataSource dataSource(EmbeddedPostgres postgres) {
            return postgres.getPostgresDatabase();
        }
    }

    @Autowired JdbcTemplate db;
    @LocalGrpcServerPort int port;
    ManagedChannel channel;
    AuditServiceGrpc.AuditServiceBlockingStub client;

    @BeforeEach
    void connect() {
        channel = ManagedChannelBuilder.forAddress("localhost", port).usePlaintext().build();
        client = AuditServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void disconnect() throws InterruptedException {
        channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }

    private AuditEvent.Builder deniedTicket() {
        return AuditEvent.newBuilder().setService("ticketing-service").setEventType("TICKET_DENIED")
                .setTimestamp(Timestamp.newBuilder().setSeconds(1800000000).setNanos(123456789))
                .setResourceId("exp-42").setOutcome("denied").setReason("INVALID_IDENTITY_TOKEN");
    }

    @Test
    void concurrentCallsAppendOneContinuousChain() throws Exception {
        var pool = Executors.newFixedThreadPool(6);
        try {
            List<Callable<Void>> calls = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                var event = deniedTicket().setDetail("concurrency-sample-" + i).build();
                calls.add(() -> {
                    client.withDeadlineAfter(15, TimeUnit.SECONDS).recordEvent(event);
                    return null;
                });
            }
            for (var result : pool.invokeAll(calls)) {
                result.get();
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(12, db.queryForObject("""
                SELECT count(*) FROM audit.audit_entries WHERE detail LIKE 'concurrency-sample-%'
                    AND event_type = 'TICKET_DENIED' AND user_id = '' AND resource_id = 'exp-42'
                    AND outcome = 'denied' AND reason = 'INVALID_IDENTITY_TOKEN' AND event_nanos = 123456789
                """, Integer.class));
        assertEquals(Boolean.TRUE, db.queryForObject("SELECT is_valid FROM audit.verify_chain()", Boolean.class));
    }

    @Test
    @Transactional
    void reportsFirstChangedEntryOnAWritableCopy(@Autowired AuditJournal journal) {
        journal.append(deniedTicket().setDetail("demo-first").build());
        journal.append(deniedTicket().setDetail("demo-second").build());
        journal.append(deniedTicket().setDetail("demo-third").build());

        // Run the verifier against a disposable copy. The original keeps its append-only trigger.
        // The test transaction rolls back the copy and the rename together.
        db.execute("ALTER TABLE audit.audit_entries RENAME TO original_entries");
        db.execute("CREATE TABLE audit.audit_entries AS TABLE audit.original_entries");
        long secondId = db.queryForObject(
                "SELECT id FROM audit.audit_entries WHERE detail = 'demo-second'", Long.class);
        db.update("UPDATE audit.audit_entries SET outcome = 'changed' WHERE id >= ?", secondId);

        var result = db.queryForMap("SELECT * FROM audit.verify_chain()");
        assertEquals(false, result.get("is_valid"));
        assertEquals(secondId, result.get("first_broken_id"));

        db.execute("DELETE FROM audit.audit_entries");
        var empty = db.queryForMap("SELECT * FROM audit.verify_chain()");
        assertEquals(true, empty.get("is_valid"));
        assertNull(empty.get("first_broken_id"));
    }

    @Test
    void invalidEventsReturnStructuredErrors() throws Exception {
        for (var event : List.of(deniedTicket().clearService().build(), deniedTicket().setEventType(" ").build(),
                deniedTicket().clearTimestamp().build())) {
            var error = assertThrows(StatusRuntimeException.class, () -> client.recordEvent(event));
            assertEquals(Status.Code.INVALID_ARGUMENT, error.getStatus().getCode());
            var info = StatusProto.fromThrowable(error).getDetails(0).unpack(ErrorInfo.class);
            assertTrue(info.getMetadataMap().keySet().containsAll(
                    List.of("errorStatus", "errorCode", "errorMessage", "errorTimeStamp")));
        }
    }

    @Test
    void failedDatabaseCommitCannotProduceAnAcknowledgement() {
        // Defer the constraint to commit so the insert itself succeeds inside the transaction.
        db.execute("ALTER TABLE audit.audit_entries ADD CONSTRAINT test_unique_detail UNIQUE (detail) DEFERRABLE INITIALLY DEFERRED");
        try {
            var event = deniedTicket().setDetail("duplicate-for-commit-failure").build();
            client.recordEvent(event);
            var error = assertThrows(StatusRuntimeException.class, () -> client.recordEvent(event));
            assertEquals(Status.Code.UNAVAILABLE, error.getStatus().getCode());
            assertEquals(1, db.queryForObject(
                    "SELECT count(*) FROM audit.audit_entries WHERE detail = ?", Integer.class, event.getDetail()));
        } finally {
            db.execute("ALTER TABLE audit.audit_entries DROP CONSTRAINT test_unique_detail");
        }
    }

    @Test
    void existingEntriesAreAppendOnly() {
        for (String sql : List.of("UPDATE audit.audit_entries SET reason = ''", "DELETE FROM audit.audit_entries",
                "TRUNCATE audit.audit_entries")) {
            assertThrows(DataAccessException.class, () -> db.execute(sql));
        }
    }
}
