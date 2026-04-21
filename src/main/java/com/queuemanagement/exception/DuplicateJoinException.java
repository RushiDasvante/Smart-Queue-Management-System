package com.queuemanagement.exception;

public class DuplicateJoinException extends RuntimeException {
    public DuplicateJoinException(Long queueId) {
        super("You are already in this queue. Queue id: " + queueId);
    }
}