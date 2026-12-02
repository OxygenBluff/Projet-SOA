package com.example.lab_data.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LoggingAuditPublisher implements AuditPublisher {

    private static final Logger log = LoggerFactory.getLogger("AUDIT");

    @Override
    public void publish(AuditEvent e) {
        log.info("[AUDIT-STUB] {} user={} resource={} action={} permission={} reason={}",
                e.eventType(), e.userId(), e.resourceId(), e.action(), e.permission(), e.reason());
    }
}