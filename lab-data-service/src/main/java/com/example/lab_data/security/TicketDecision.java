package com.example.lab_data.security;

public record TicketDecision(Outcome outcome, String reason) {

    public enum Outcome {
        VALID,
        INVALID_TICKET,          // missing / expired / revoked / unknown  -> 401
        INSUFFICIENT_PERMISSION  // wrong resource or permission           -> 403
    }

    public static TicketDecision valid() {
        return new TicketDecision(Outcome.VALID, null);
    }

    public static TicketDecision invalid(String reason) {
        return new TicketDecision(Outcome.INVALID_TICKET, reason);
    }

    public static TicketDecision forbidden(String reason) {
        return new TicketDecision(Outcome.INSUFFICIENT_PERMISSION, reason);
    }

    public boolean isValid() {
        return outcome == Outcome.VALID;
    }
}
