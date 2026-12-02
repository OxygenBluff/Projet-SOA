package com.example.lab_data.audit;

public interface AuditPublisher {
    void publish(AuditEvent event);
}
