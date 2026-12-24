package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.util.Objects;

/**
 * Origin channel of a recorded transaction (enables idempotent imports and future mobile sync).
 */
public enum TransactionSource {
    MANUAL("Manual"),
    YAPE_IMPORT("Yape Import"),
    BANK_IMPORT("Bank Import"),
    NOTIFICATION_SYNC("Mobile Notification");

    private final String displayName;

    TransactionSource(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static TransactionSource fromStorageValue(String rawValue) {
        Objects.requireNonNull(rawValue, "Transaction source must not be null.");
        String normalized = rawValue.trim();
        if (normalized.isEmpty()) {
            return MANUAL;
        }
        for (TransactionSource source : values()) {
            if (source.name().equalsIgnoreCase(normalized)
                    || source.displayName.equalsIgnoreCase(normalized)) {
                return source;
            }
        }
        throw new DomainValidationException("Unknown transaction source: " + rawValue);
    }
}
