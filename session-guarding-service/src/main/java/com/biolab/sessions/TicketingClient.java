package com.biolab.sessions;

import java.time.Duration;
import java.util.UUID;
import com.biolab.sessions.ticketing.ws.RevokeTicketsRequest;
import com.biolab.sessions.ticketing.ws.RevokeTicketsResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.oxm.UnmarshallingFailureException;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.transport.http.HttpUrlConnectionMessageSender;

@Component
public class TicketingClient {
    private final WebServiceTemplate soap;

    public TicketingClient(@Value("${sessions.ticketing-url}") String endpoint) throws Exception {
        var xml = new Jaxb2Marshaller();
        xml.setContextPath(RevokeTicketsRequest.class.getPackageName());
        xml.setSchema(new ClassPathResource("schemas/ticketing.xsd"));
        xml.afterPropertiesSet();
        var transport = new HttpUrlConnectionMessageSender();
        transport.setConnectionTimeout(Duration.ofSeconds(2));
        transport.setReadTimeout(Duration.ofSeconds(3));
        soap = new WebServiceTemplate(xml);
        soap.setDefaultUri(endpoint);
        soap.setMessageSender(transport);
    }

    public int revokeSession(UUID sid) {
        var request = new RevokeTicketsRequest();
        request.setSessionId(sid.toString());
        Object reply = soap.marshalSendAndReceive(request);
        if (!(reply instanceof RevokeTicketsResponse response) || response.getRevokedCount() < 0) {
            throw new UnmarshallingFailureException("Expected a revokeTicketsResponse with a nonnegative count.");
        }
        return response.getRevokedCount();
    }
}
