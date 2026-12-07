package com.biolab.sessions;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.xml.parsers.DocumentBuilderFactory;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.w3c.dom.Element;

final class TicketingStub implements AutoCloseable {
    static final String NS = "http://biolab.maxima/ticketing";
    static final String SOAP = "http://schemas.xmlsoap.org/soap/envelope/";
    record Reply(int status, String content) {}
    final Map<UUID, Reply> replies = new ConcurrentHashMap<>();
    final Map<UUID, Integer> calls = new ConcurrentHashMap<>();
    private final HttpServer server;

    TicketingStub() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/services", this::handle);
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/services";
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            UUID sid;
            try {
                var parser = DocumentBuilderFactory.newNSInstance();
                parser.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                var doc = parser.newDocumentBuilder().parse(exchange.getRequestBody());
                var body = (Element) doc.getElementsByTagNameNS(SOAP, "Body").item(0);
                var request = (Element) body.getElementsByTagNameNS(NS, "revokeTicketsRequest").item(0);
                sid = UUID.fromString(request.getElementsByTagNameNS(NS, "sessionId").item(0).getTextContent());
            } catch (Exception ex) {
                exchange.sendResponseHeaders(400, -1);
                return;
            }
            var reply = replies.getOrDefault(sid, new Reply(200, "<t:revokedCount>2</t:revokedCount>"));
            calls.merge(sid, 1, Integer::sum);
            String envelope = """
                    <s:Envelope xmlns:s="%s" xmlns:t="%s"><s:Body>
                    <t:revokeTicketsResponse>%s</t:revokeTicketsResponse></s:Body></s:Envelope>
                    """.formatted(SOAP, NS, reply.content());
            byte[] bytes = envelope.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/xml; charset=utf-8");
            exchange.sendResponseHeaders(reply.status(), bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
