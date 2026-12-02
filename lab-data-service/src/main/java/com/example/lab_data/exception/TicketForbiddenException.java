package com.example.lab_data.exception;

public class TicketForbiddenException extends RuntimeException {
    public TicketForbiddenException(String message) {
        super(message);
    }
}