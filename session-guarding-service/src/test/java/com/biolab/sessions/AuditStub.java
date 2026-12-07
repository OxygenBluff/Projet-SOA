package com.biolab.sessions;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import com.biolab.audit.v1.AuditAck;
import com.biolab.audit.v1.AuditEvent;
import com.biolab.audit.v1.AuditServiceGrpc;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;

final class AuditStub extends AuditServiceGrpc.AuditServiceImplBase implements AutoCloseable {
    final Set<UUID> unavailable = ConcurrentHashMap.newKeySet();
    final Map<UUID, List<AuditEvent>> attempts = new ConcurrentHashMap<>();
    private final Server server;

    AuditStub() throws IOException {
        server = ServerBuilder.forPort(0).addService(this).build().start();
    }

    String address() {
        return "localhost:" + server.getPort();
    }

    @Override
    public void recordEvent(AuditEvent event, StreamObserver<AuditAck> response) {
        UUID sid = UUID.fromString(event.getSessionId());
        attempts.computeIfAbsent(sid, ignored -> new CopyOnWriteArrayList<>()).add(event);
        if (unavailable.contains(sid)) {
            response.onError(Status.UNAVAILABLE.asRuntimeException());
            return;
        }
        response.onNext(AuditAck.getDefaultInstance());
        response.onCompleted();
    }

    @Override
    public void close() {
        server.shutdownNow();
    }
}
