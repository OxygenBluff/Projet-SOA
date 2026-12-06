package com.biolab.audit;

import java.time.Instant;
import java.util.Set;
import java.util.regex.Pattern;

import com.biolab.audit.v1.AuditAck;
import com.biolab.audit.v1.AuditEvent;
import com.biolab.audit.v1.AuditServiceGrpc;
import com.google.protobuf.Any;
import com.google.protobuf.util.Timestamps;
import com.google.rpc.ErrorInfo;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.protobuf.StatusProto;
import io.grpc.stub.StreamObserver;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;

@Service
public class AuditEndpoint extends AuditServiceGrpc.AuditServiceImplBase {
    private static final Set<String> SENDERS = Set.of(
            "auth-service", "ticketing-service", "lab-data-service", "session-guarding-service");
    private static final Pattern EVENT_TYPE = Pattern.compile("[A-Z][A-Z0-9_]*");
    private final AuditJournal journal;

    public AuditEndpoint(AuditJournal journal) {
        this.journal = journal;
    }

    @Override
    public void recordEvent(AuditEvent event, StreamObserver<AuditAck> response) {
        if (!SENDERS.contains(event.getService())) {
            response.onError(error(Status.Code.INVALID_ARGUMENT, "INVALID_SERVICE", "Unknown sending service."));
            return;
        }
        if (!EVENT_TYPE.matcher(event.getEventType()).matches()) {
            response.onError(error(Status.Code.INVALID_ARGUMENT, "INVALID_EVENT_TYPE",
                    "Use an uppercase event name such as TICKET_DENIED."));
            return;
        }
        if (!event.hasTimestamp() || !Timestamps.isValid(event.getTimestamp())) {
            response.onError(error(Status.Code.INVALID_ARGUMENT, "INVALID_TIMESTAMP", "A valid event timestamp is required."));
            return;
        }
        try {
            journal.append(event);
        } catch (DataAccessException | TransactionException ex) {
            response.onError(error(Status.Code.UNAVAILABLE, "AUDIT_WRITE_FAILED", "Audit could not confirm the database write."));
            return;
        }
        response.onNext(AuditAck.getDefaultInstance());
        response.onCompleted();
    }

    private static StatusRuntimeException error(Status.Code status, String code, String message) {
        ErrorInfo details = ErrorInfo.newBuilder()
                .setDomain("biolab.audit")
                .setReason(code)
                .putMetadata("errorStatus", status.name())
                .putMetadata("errorCode", code)
                .putMetadata("errorMessage", message)
                .putMetadata("errorTimeStamp", Instant.now().toString())
                .build();
        return StatusProto.toStatusRuntimeException(com.google.rpc.Status.newBuilder()
                .setCode(status.value()).setMessage(message).addDetails(Any.pack(details)).build());
    }
}
