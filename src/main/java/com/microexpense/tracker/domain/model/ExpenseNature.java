package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.util.Objects;

/**
 * Behavioral nature of an expense, used to prevent fixed monthly bills (e.g., rent, internet)
 * from triggering false spending-pace alarms early in the month.
 */
public enum ExpenseNature {
    FIXED("Fixed Bill"),
    REGULAR("Regular"),
    MICRO("Micro-Expense");

    private final String displayName;

    ExpenseNature(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static ExpenseNature fromChoice(int choice) {
        ExpenseNature[] values = values();
        if (choice < 1 || choice > values.length) {
            throw new DomainValidationException(
                    "Expense nature choice must be between 1 and " + values.length + "."
            );
        }
        return values[choice - 1];
    }

    public static ExpenseNature fromStorageValue(String rawValue) {
        Objects.requireNonNull(rawValue, "Expense nature must not be null.");
        String normalized = rawValue.trim();
        if (normalized.isEmpty()) {
            throw new DomainValidationException("Expense nature must not be blank.");
        }
        for (ExpenseNature nature : values()) {
            if (nature.name().equalsIgnoreCase(normalized)
                    || nature.displayName.equalsIgnoreCase(normalized)) {
                return nature;
            }
        }
        throw new DomainValidationException("Unknown expense nature: " + rawValue);
    }
}
