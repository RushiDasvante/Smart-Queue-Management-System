package com.queuemanagement.exception;

public class QueueClosedException extends RuntimeException {
    public QueueClosedException(Long queueId) {
        super("Queue is not open for joining. Queue id: " + queueId);
    }
}