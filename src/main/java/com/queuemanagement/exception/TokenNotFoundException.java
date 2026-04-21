package com.queuemanagement.exception;

public class TokenNotFoundException extends RuntimeException {
    public TokenNotFoundException(Long tokenId) {
        super("Token not found with id: " + tokenId);
    }
}