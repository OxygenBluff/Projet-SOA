package com.example.lab_data.exception;

public class TicketInvalidException extends RuntimeException {
    public TicketInvalidException(String message) {
        super(message);
    }
}