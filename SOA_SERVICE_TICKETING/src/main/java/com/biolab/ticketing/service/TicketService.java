package com.biolab.ticketing.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.GregorianCalendar;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.xml.datatype.DatatypeConfigurationException;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.biolab.ticketing.audit.AuditPublisher;
import com.biolab.ticketing.domain.Ticket;
import com.biolab.ticketing.policy.ClearancePolicy;
import com.biolab.ticketing.repository.TicketRepository;
import com.biolab.ticketing.security.IdentityTokenVerifier;
import com.biolab.ticketing.security.IdentityTokenVerifier.Identity;
import com.biolab.ticketing.ws.DenyReason;
import com.biolab.ticketing.ws.IssueTicketRequest;
import com.biolab.ticketing.ws.IssueTicketResponse;
import com.biolab.ticketing.ws.Permission;
import com.biolab.ticketing.ws.RevokeTicketsRequest;
import com.biolab.ticketing.ws.RevokeTicketsResponse;
import com.biolab.ticketing.ws.VerifyTicketRequest;
import com.biolab.ticketing.ws.VerifyTicketResponse;

@RequiredArgsConstructor
@Service
public class TicketService {

    private static final DatatypeFactory XML_DATES;
    static {
        try {
            XML_DATES = DatatypeFactory.newInstance();
        } catch (DatatypeConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }
    //the SOAP response -> expiresAT -> XSD type is GregorianCalendar !!  (xs:dateTime)
    //but ticket -> Instant type , Must convert
    //only way to create an XML Gregorian type -> DataTypeFactory !

    private final TicketRepository repository;
    private final IdentityTokenVerifier verifier;
    private final AuditPublisher audit;
    private final Clock clock;



    // 1- Issue a new Ticket

    @Transactional
    public IssueTicketResponse issue(IssueTicketRequest request) {
        // 1. for WHO ? (signature + expiry of the identity JWT, checked locally)
        Optional<Identity> identity = verifier.verify(request.getIdentityToken());
        if (identity.isEmpty()) {
            return denyIssue(null, request.getResourceId(), DenyReason.INVALID_IDENTITY_TOKEN);
        }
        Identity who = identity.get();

        // 2. is the request well formed?
        String resourceId = request.getResourceId() == null ? "" : request.getResourceId().trim();
        if (resourceId.isEmpty()) {
            return denyIssue(who.userId(), resourceId, DenyReason.WRONG_RESOURCE);
        }
        Set<Permission> wanted = new LinkedHashSet<>(request.getPermission());
        //why linked hash set -> just remebers the order of the permissions, a hash would also work same way
        if (wanted.isEmpty()) {
            return denyIssue(who.userId(), resourceId, DenyReason.MISSING_PERMISSION);
        }

        // 3. may this clearance level have these permissions?
        for (Permission permission : wanted) {
            if (!ClearancePolicy.allows(who.clearance(), permission)) {
                return denyIssue(who.userId(), resourceId, DenyReason.CLEARANCE_TOO_LOW);
            }
        }

        // 4. how long? (clamped to the max allowed in policy)
        int minutes = ClearancePolicy.clampDuration(who.clearance(), request.getDurationMinutes());
        Instant now = clock.instant();
        Ticket ticket = new Ticket(who.userId(), who.sessionId(), resourceId, wanted,
                now, now.plus(Duration.ofMinutes(minutes)));
        repository.save(ticket);

        audit.publish("TICKET_ISSUED", who.userId(), resourceId,
                "permissions=" + wanted + " minutes=" + minutes + " ticket=" + ticket.getId());

        IssueTicketResponse response = new IssueTicketResponse();
        response.setGranted(true);
        response.setTicketId(ticket.getId().toString());
        response.getPermission().addAll(wanted);
        response.setExpiresAt(toXml(ticket.getExpiresAt()));
        return response;
    }

    private IssueTicketResponse denyIssue(String userId, String resourceId, DenyReason reason) {
        audit.publish("TICKET_DENIED", userId, resourceId, "reason=" + reason);
        IssueTicketResponse response = new IssueTicketResponse();
        response.setGranted(false);
        response.setReason(reason);
        return response;
    }

    // 2- verify a Ticket

    /** Called by Lab Data on EVERY request. NEVER cached  */

    @Transactional(readOnly = true)
    public VerifyTicketResponse verify(VerifyTicketRequest request) {
        Optional<Ticket> found = parseUuid(request.getTicketId()).flatMap(repository::findById);
        if (found.isEmpty()) {
            return denyVerify(DenyReason.UNKNOWN_TICKET);
        }
        Ticket ticket = found.get();

        // order matters: do not tell a stranger anything about somebody else's ticket
        if (!ticket.getUserId().equals(request.getUserId())) {
            return denyVerify(DenyReason.WRONG_USER);
        }
        if (ticket.isRevoked()) {
            return denyVerify(DenyReason.REVOKED);
        }
        if (!clock.instant().isBefore(ticket.getExpiresAt())) {
            return denyVerify(DenyReason.EXPIRED);
        }
        if (request.getResourceId() == null
                || !ticket.getResourceId().equalsIgnoreCase(request.getResourceId().trim())) {
            return denyVerify(DenyReason.WRONG_RESOURCE);
        }
        if (request.getRequiredPermission() == null
                || !ticket.getPermissions().contains(request.getRequiredPermission())) {
            return denyVerify(DenyReason.MISSING_PERMISSION);
        }

        VerifyTicketResponse response = new VerifyTicketResponse();
        response.setValid(true);
        response.getPermission().addAll(ticket.getPermissions());
        response.setExpiresAt(toXml(ticket.getExpiresAt()));
        return response;
    }

    private VerifyTicketResponse denyVerify(DenyReason reason) {
        VerifyTicketResponse response = new VerifyTicketResponse();
        response.setValid(false);
        response.setReason(reason);
        return response;
    }

    // 3 revoke a Ticket

    /** Called by Session Guarding on panic / logout */
    @Transactional
    public RevokeTicketsResponse revoke(RevokeTicketsRequest request) {
        Instant now = clock.instant();
        int revoked = 0;
        String target = "none";

        String sessionId = request.getSessionId();

        String ticketId = request.getTicketId();
        if (sessionId != null && !sessionId.isBlank()) {
            revoked = repository.revokeActiveBySession(sessionId.trim(), now);
            target = "session=" + sessionId.trim();
        } else if (ticketId != null && !ticketId.isBlank()) {
            Optional<UUID> id = parseUuid(ticketId);
            if (id.isPresent()) {
                revoked = repository.revokeActiveById(id.get(), now);
            }
            target = "ticket=" + ticketId.trim();
        }

        audit.publish("TICKETS_REVOKED", null, null, target + " revoked=" + revoked);

        RevokeTicketsResponse response = new RevokeTicketsResponse();
        response.setRevokedCount(revoked);
        return response;
    }

    //  helper methods

    private static Optional<UUID> parseUuid(String text) {
        if (text == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(text.trim()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static XMLGregorianCalendar toXml(Instant instant) {
        return XML_DATES.newXMLGregorianCalendar(GregorianCalendar.from(instant.atZone(ZoneOffset.UTC)));
    }
}
