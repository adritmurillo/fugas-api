package com.microexpense.tracker.domain.exception;

/**
 * Raised when a unique resource constraint (such as user email) already exists (mapped to HTTP 409).
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
