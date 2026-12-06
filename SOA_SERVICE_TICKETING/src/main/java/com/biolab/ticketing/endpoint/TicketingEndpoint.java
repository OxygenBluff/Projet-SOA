package com.biolab.ticketing.endpoint;

import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

import com.biolab.ticketing.config.WebServiceConfig;
import com.biolab.ticketing.service.TicketService;
import com.biolab.ticketing.ws.IssueTicketRequest;
import com.biolab.ticketing.ws.IssueTicketResponse;
import com.biolab.ticketing.ws.RevokeTicketsRequest;
import com.biolab.ticketing.ws.RevokeTicketsResponse;
import com.biolab.ticketing.ws.VerifyTicketRequest;
import com.biolab.ticketing.ws.VerifyTicketResponse;

/** The SOAP entry points. Spring WS picks the method from the root element of the message body. */
@Endpoint
public class TicketingEndpoint {

    private static final String NS = WebServiceConfig.NAMESPACE;

    private final TicketService service;

    public TicketingEndpoint(TicketService service) {
        this.service = service;
    }



    @PayloadRoot(namespace = NS, localPart = "issueTicketRequest")
    @ResponsePayload
    public IssueTicketResponse issueTicket(@RequestPayload IssueTicketRequest request) {
        return service.issue(request);
    }

    @PayloadRoot(namespace = NS, localPart = "verifyTicketRequest")
    @ResponsePayload
    public VerifyTicketResponse verifyTicket(@RequestPayload VerifyTicketRequest request) {
        return service.verify(request);
    }

    @PayloadRoot(namespace = NS, localPart = "revokeTicketsRequest")
    @ResponsePayload
    public RevokeTicketsResponse revokeTickets(@RequestPayload RevokeTicketsRequest request) {
        return service.revoke(request);
    }
}
