package com.queuemanagement.exception;

public class QueueNotFoundException extends RuntimeException {
    public QueueNotFoundException(Long queueId) {
        super("Queue not found with id: " + queueId);
    }
}