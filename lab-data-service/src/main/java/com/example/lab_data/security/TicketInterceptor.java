package com.example.lab_data.security;

import com.example.lab_data.audit.AuditEvent;
import com.example.lab_data.audit.AuditPublisher;
import com.example.lab_data.exception.TicketForbiddenException;
import com.example.lab_data.exception.TicketInvalidException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class TicketInterceptor implements HandlerInterceptor {

    public static final String TICKET_HEADER = "X-Ticket-Id";

    private static final Pattern EXPERIMENT_PATH = Pattern.compile("^/experiments/([^/]+).*$");

    private final TicketVerifier verifier;
    private final AuditPublisher audit;

    public TicketInterceptor(TicketVerifier verifier, AuditPublisher audit) {
        this.verifier = verifier;
        this.audit = audit;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String path = request.getRequestURI();
        String action = request.getMethod() + " " + path;
        Permission permission = requiredPermission(request.getMethod(), path);

        Matcher m = EXPERIMENT_PATH.matcher(path);
        String resourceId = m.matches() ? m.group(1) : null;

        // The user is the "sub" of the JWT already validated by Spring Security
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String userId = (auth != null) ? auth.getName() : "anonymous";

        String ticketId = request.getHeader(TICKET_HEADER);
        if (ticketId == null || ticketId.isBlank()) {
            record("ACCESS_DENIED", userId, resourceId, action, permission, "missing ticket");
            throw new TicketInvalidException("Missing " + TICKET_HEADER + " header");
        }

        TicketDecision decision = verifier.verify(ticketId, userId, resourceId, permission);

        switch (decision.outcome()) {
            case INVALID_TICKET -> {
                record("ACCESS_DENIED", userId, resourceId, action, permission, decision.reason());
                throw new TicketInvalidException(decision.reason());
            }
            case INSUFFICIENT_PERMISSION -> {
                record("ACCESS_DENIED", userId, resourceId, action, permission, decision.reason());
                throw new TicketForbiddenException(decision.reason());
            }
            case VALID -> record("ACCESS_GRANTED", userId, resourceId, action, permission, null);
        }
        return true;
    }

    private Permission requiredPermission(String method, String path) {
        if ("GET".equals(method) && path.endsWith("/export")) {
            return Permission.EXPORT;
        }
        if ("GET".equals(method)) {
            return Permission.READ;
        }
        return Permission.WRITE;
    }

    private void record(String type, String userId, String resourceId, String action,
                        Permission permission, String reason) {
        audit.publish(new AuditEvent("lab-data-service", type, userId, resourceId, action,
                permission.name(), reason, Instant.now()));
    }
}