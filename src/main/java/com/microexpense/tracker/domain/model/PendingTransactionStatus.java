package com.microexpense.tracker.domain.model;

/**
 * Lifecycle state of an auto-detected transaction awaiting user confirmation in the Inbox.
 */
public enum PendingTransactionStatus {
    PENDING,
    CONFIRMED,
    DISMISSED
}
