package com.example.lab_data.audit;
import java.time.Instant;
public record AuditEvent(String service, String eventType, String userId, String resourceId, String action, String permission, String reason , Instant timestamp) {

}
