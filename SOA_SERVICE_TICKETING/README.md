# ticketing-service (SOAP, port 8082)

Issues, verifies and revokes access tickets for BioLab Maxima.
A ticket is a row in the `tickets` schema: user, session, experiment, permissions, expiry, revoked flag.

## Run

1. Postgres from the shared `docker-compose.yml` must be running (schema `tickets` created by `init.sql`).
2. `contracts/public.pem` must exist (Auth's PUBLIC key). Default path: `../contracts/public.pem`,
   so start the app from inside `ticketing-service/` (IntelliJ: set the working directory), or set `JWT_PUBLIC_KEY_PATH`.
3. `mvn package` then run `TicketingServiceApplication`.
   The first build generates the classes in `com.biolab.ticketing.ws` from `ticketing.xsd` (XJC).

WSDL: http://localhost:8082/services/ticketing.wsdl
Endpoint: `POST http://localhost:8082/services` (Content-Type: text/xml)

## Operations (contract: `src/main/resources/META-INF/schemas/ticketing.xsd`, master copy in `/contracts`)

| Operation | Caller | What it does |
|---|---|---|
| issueTicket | client | Verifies the identity JWT (public key), applies the clearance rules, saves a ticket |
| verifyTicket | Lab Data, on every request | Checks existence, user, revoked, expiry, resource, permission. Never cached |
| revokeTickets | Session Guarding | Revokes all active tickets of a session (or one ticket). Returns the count |

Clearance rules (`ClearancePolicy`): READ any level, WRITE level >= 2, EXPORT level >= 3.
Max duration 5 / 15 / 30 minutes for level 1 / 2 / 3. A longer request is clamped, not denied.

`verifyTicket` deny reasons: UNKNOWN_TICKET, WRONG_USER, REVOKED, EXPIRED, WRONG_RESOURCE, MISSING_PERMISSION.

## Try it (curl)

```
curl -s -H "Content-Type: text/xml" -d @samples/issueTicket.xml http://localhost:8082/services
curl -s -H "Content-Type: text/xml" -d @samples/verifyTicket.xml http://localhost:8082/services
curl -s -H "Content-Type: text/xml" -d @samples/revokeTickets.xml http://localhost:8082/services
```
Edit the placeholders in `samples/*.xml` first (access token from Auth login, ticket id, user id, sid).
The same files work in Postman (POST, raw, XML) or SoapUI.

## Not done yet

- WS-Security (callers authenticating to this service)
- gRPC audit client (a logging stub is used: `LoggingAuditPublisher`)
- Dockerfile
