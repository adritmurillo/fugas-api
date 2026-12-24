package com.microexpense.tracker.domain.exception;

/**
 * Raised when authentication credentials are invalid (mapped to HTTP 401 without user enumeration).
 */
public class AuthenticationFailedException extends RuntimeException {

    public AuthenticationFailedException(String message) {
        super(message);
    }
}
