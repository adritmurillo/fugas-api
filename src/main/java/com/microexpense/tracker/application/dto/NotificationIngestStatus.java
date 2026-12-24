package com.microexpense.tracker.application.dto;

public enum NotificationIngestStatus {
    IMPORTED_EXPENSE,
    IMPORTED_INCOME,
    QUEUED_PENDING,
    DUPLICATE_SKIPPED,
    IGNORED_NON_TRANSACTIONAL
}
