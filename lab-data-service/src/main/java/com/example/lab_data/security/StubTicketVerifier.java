package com.example.lab_data.security;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Development stub. Behaviour:
 *  - any ticket id is valid ...
 *  - ... except "EXPIRED" / "REVOKED"  -> INVALID_TICKET (401)
 *  - "READONLY" only grants READ        -> INSUFFICIENT_PERMISSION (403) otherwise
 * Replace by the real SOAP client once the Ticketing WSDL is agreed.
 */
@Component
@ConditionalOnProperty(name = "biolab.ticketing.mode", havingValue = "stub", matchIfMissing = true)
public class StubTicketVerifier implements TicketVerifier {

    private static final Logger log = LoggerFactory.getLogger(StubTicketVerifier.class);

    @PostConstruct
    void warn() {
        log.warn("*** StubTicketVerifier active: tickets are NOT really verified. Do not use in production. ***");
    }

    @Override
    public TicketDecision verify(String ticketId, String userId, String resourceId, Permission permission) {
        if ("EXPIRED".equals(ticketId) || "REVOKED".equals(ticketId)) {
            return TicketDecision.invalid("Ticket " + ticketId.toLowerCase());
        }
        if ("READONLY".equals(ticketId) && permission != Permission.READ) {
            return TicketDecision.forbidden("Ticket does not grant " + permission);
        }
        return TicketDecision.valid();
    }
}
