package com.microexpense.tracker.infrastructure.adapter.out.persistence.csv;

/**
 * Infrastructure exception thrown when local CSV storage cannot be initialized, read, or written safely.
 */
public class StorageException extends RuntimeException {

    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
