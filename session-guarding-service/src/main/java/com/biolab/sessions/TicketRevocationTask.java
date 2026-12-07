package com.biolab.sessions;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.oxm.XmlMappingException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.ws.WebServiceException;

@Component
public class TicketRevocationTask {
    private static final Logger log = LoggerFactory.getLogger(TicketRevocationTask.class);
    private final SessionRepository sessions;
    private final TicketingClient ticketing;

    public TicketRevocationTask(SessionRepository sessions, TicketingClient ticketing) {
        this.sessions = sessions;
        this.ticketing = ticketing;
    }

    @Scheduled(fixedDelay = 250)
    public void revokePendingTickets() {
        var pending = sessions.claimPendingRevocation();
        if (pending.isEmpty()) {
            return;
        }
        var sid = pending.get();
        try {
            int revoked = ticketing.revokeSession(sid);
            sessions.confirmRevocation(sid, revoked);
        } catch (WebServiceException | XmlMappingException ex) {
            log.warn("Ticket revocation for session {} is pending after {}", sid, ex.getClass().getSimpleName());
        }
    }
}
