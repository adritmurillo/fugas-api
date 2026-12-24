package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.util.Objects;

/**
 * Categories for actual recorded income inflows (supports salaried workers, freelancers, and small businesses).
 */
public enum IncomeCategory {
    SALARY("Salary / Payroll"),
    BUSINESS_SALES("Business / Sales"),
    FREELANCE("Freelance / Services"),
    BONUS_EXTRA("Bonus / Extra"),
    OTHER("Other Income");

    private final String displayName;

    IncomeCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static IncomeCategory fromChoice(int choice) {
        IncomeCategory[] categories = values();
        if (choice < 1 || choice > categories.length) {
            throw new DomainValidationException(
                    "Income category choice must be between 1 and " + categories.length + "."
            );
        }
        return categories[choice - 1];
    }

    public static IncomeCategory fromStorageValue(String rawValue) {
        Objects.requireNonNull(rawValue, "Income category must not be null.");
        String normalized = rawValue.trim();
        if (normalized.isEmpty()) {
            throw new DomainValidationException("Income category must not be blank.");
        }
        for (IncomeCategory category : values()) {
            if (category.name().equalsIgnoreCase(normalized)
                    || category.displayName.equalsIgnoreCase(normalized)) {
                return category;
            }
        }
        throw new DomainValidationException("Unknown income category: " + rawValue);
    }
}
