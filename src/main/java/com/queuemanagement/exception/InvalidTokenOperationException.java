package com.queuemanagement.exception;

// Thrown when a status transition is illegal —
// e.g. trying to leave a token that is already DONE
public class InvalidTokenOperationException extends RuntimeException {
    public InvalidTokenOperationException(String message) {
        super(message);
    }
}