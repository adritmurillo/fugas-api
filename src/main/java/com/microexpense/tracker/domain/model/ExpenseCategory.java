package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.util.Objects;

/**
 * Supported spending categories for classifying expenses.
 */
public enum ExpenseCategory {
    FOOD_SNACKS("Food / Snacks"),
    TRANSPORT("Transport"),
    ONLINE_SHOPPING("Online Shopping"),
    BILLS_SERVICES("Bills / Services"),
    OTHER("Other");

    private final String displayName;

    ExpenseCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static ExpenseCategory fromChoice(int choice) {
        ExpenseCategory[] categories = values();
        if (choice < 1 || choice > categories.length) {
            throw new DomainValidationException(
                    "Category choice must be between 1 and " + categories.length + "."
            );
        }
        return categories[choice - 1];
    }

    public static ExpenseCategory fromStorageValue(String rawValue) {
        Objects.requireNonNull(rawValue, "Category value must not be null.");
        String normalized = rawValue.trim();
        if (normalized.isEmpty()) {
            throw new DomainValidationException("Category value must not be blank.");
        }

        for (ExpenseCategory category : values()) {
            if (category.name().equalsIgnoreCase(normalized)
                    || category.displayName.equalsIgnoreCase(normalized)) {
                return category;
            }
        }
        throw new DomainValidationException("Unknown expense category: " + rawValue);
    }
}
