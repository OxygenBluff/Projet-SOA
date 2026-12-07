package com.biolab.sessions;

import java.time.Instant;
import java.util.concurrent.TimeUnit;
import com.biolab.audit.v1.AuditEvent;
import com.biolab.audit.v1.AuditServiceGrpc;
import com.google.protobuf.Timestamp;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PanicAuditTask {
    private static final Logger log = LoggerFactory.getLogger(PanicAuditTask.class);
    private final SessionRepository sessions;
    private final ManagedChannel channel;
    private final AuditServiceGrpc.AuditServiceBlockingStub audit;

    public PanicAuditTask(SessionRepository sessions, @Value("${sessions.audit-address}") String address) {
        this.sessions = sessions;
        channel = ManagedChannelBuilder.forTarget(address).usePlaintext().disableRetry().build();
        audit = AuditServiceGrpc.newBlockingStub(channel);
    }

    @Scheduled(fixedDelay = 250)
    public void recordPendingPanic() {
        var pending = sessions.claimPendingPanic();
        if (pending.isEmpty()) {
            return;
        }
        var panic = pending.get();
        Instant created = panic.getEventTime();
        var event = AuditEvent.newBuilder()
                .setService("session-guarding-service").setEventType("PANIC_TRIGGERED")
                .setUserId(panic.getUserId()).setSessionId(panic.getSid().toString())
                .setTimestamp(Timestamp.newBuilder().setSeconds(created.getEpochSecond()).setNanos(created.getNano()))
                .setReason("HEARTBEAT_TIMEOUT").setDetail("revoked=" + panic.getRevokedCount()).build();
        try {
            audit.withDeadlineAfter(3, TimeUnit.SECONDS).recordEvent(event);
        } catch (StatusRuntimeException ex) {
            log.warn("Panic event for session {} is pending after {}", panic.getSid(), ex.getStatus().getCode());
            return;
        }
        sessions.confirmPanicRecorded(panic.getSid());
    }

    @PreDestroy
    void close() {
        channel.shutdownNow();
    }
}
