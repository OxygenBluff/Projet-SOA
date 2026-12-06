package com.biolab.sessions;

import java.time.Instant;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HeartbeatController {
    record ApiError(int errorStatus, String errorCode, String errorMessage, Instant errorTimeStamp) {}

    private final IdentityTokenVerifier verifier;
    private final SessionRepository sessions;

    public HeartbeatController(IdentityTokenVerifier verifier, SessionRepository sessions) {
        this.verifier = verifier;
        this.sessions = sessions;
    }

    @PostMapping("/sessions/heartbeat")
    public ResponseEntity<?> heartbeat(@RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String token) {
        var identity = verifier.verifyBearer(token);
        if (identity.isEmpty()) {
            return error(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "A valid access token is required.");
        }
        var caller = identity.get();
        if (sessions.heartbeat(caller.sid(), caller.userId()) == 0) {
            return error(HttpStatus.UNAUTHORIZED, "SESSION_REJECTED", "This session cannot receive heartbeats.");
        }
        return ResponseEntity.ok().build();
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ResponseEntity<ApiError> storageUnavailable() {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "SESSION_STORE_UNAVAILABLE", "Could not record the heartbeat.");
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiError(status.value(), code, message, Instant.now()));
    }
}
