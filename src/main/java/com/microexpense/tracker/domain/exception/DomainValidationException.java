package com.microexpense.tracker.domain.exception;

/**
 * Domain-level validation exception raised whenever an entity or value object invariant is violated.
 */
public class DomainValidationException extends IllegalArgumentException {

    public DomainValidationException(String message) {
        super(message);
    }
}
