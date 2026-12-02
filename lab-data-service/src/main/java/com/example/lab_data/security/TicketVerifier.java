package com.example.lab_data.security;

/**
 * Port towards the Ticketing Service (SOAP). Keep the filter and the controllers
 * ignorant of SOAP: only the implementation of this interface will change.
 */
public interface TicketVerifier {

    /**
     * @param resourceId id of the experiment targeted by the request, or null
     *                   when the request targets no specific resource (list / create)
     */
    TicketDecision verify(String ticketId, String userId, String resourceId, Permission permission);
}
