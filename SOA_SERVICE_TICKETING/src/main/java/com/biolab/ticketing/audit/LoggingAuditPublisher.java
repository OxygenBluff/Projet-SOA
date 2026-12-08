package com.biolab.ticketing.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Stub until the gRPC Audit Service is built. Never log lab data or tokens here. */
@Component
public class LoggingAuditPublisher implements AuditPublisher {

    private static final Logger log = LoggerFactory.getLogger("AUDIT");

    @Override
    public void publish(String eventType, String userId, String resourceId, String detail) {
        log.info("event={} user={} resource={} detail={}", eventType, userId, resourceId, detail);
    }
}
