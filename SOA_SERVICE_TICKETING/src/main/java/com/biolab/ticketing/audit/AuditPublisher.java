package com.biolab.ticketing.audit;

/**
 * Sends audit events. For now the only implementation logs them.
 * When Audit (gRPC) exists, add a gRPC implementation: if it throws inside a service
 * method, the transaction rolls back, so no ticket exists without its audit trail (fail closed).
 */
public interface AuditPublisher {
    void publish(String eventType, String userId, String resourceId, String detail);
}
