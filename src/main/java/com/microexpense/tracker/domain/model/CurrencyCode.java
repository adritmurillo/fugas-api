package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.util.Objects;

/**
 * Supported currencies for recording cash flow transactions.
 * PEN is the base accounting currency for monthly budgets and summaries.
 */
public enum CurrencyCode {
    PEN("S/", "Peruvian Sol"),
    USD("$", "US Dollar");

    private final String symbol;
    private final String displayName;

    CurrencyCode(String symbol, String displayName) {
        this.symbol = symbol;
        this.displayName = displayName;
    }

    public String getSymbol() {
        return symbol;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static CurrencyCode fromChoice(int choice) {
        CurrencyCode[] currencies = values();
        if (choice < 1 || choice > currencies.length) {
            throw new DomainValidationException(
                    "Currency choice must be between 1 and " + currencies.length + "."
            );
        }
        return currencies[choice - 1];
    }

    public static CurrencyCode fromStorageValue(String rawValue) {
        Objects.requireNonNull(rawValue, "Currency code must not be null.");
        String normalized = rawValue.trim();
        if (normalized.isEmpty()) {
            throw new DomainValidationException("Currency code must not be blank.");
        }
        for (CurrencyCode code : values()) {
            if (code.name().equalsIgnoreCase(normalized)) {
                return code;
            }
        }
        throw new DomainValidationException("Unsupported currency code: " + rawValue);
    }
}
