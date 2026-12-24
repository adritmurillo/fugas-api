package com.microexpense.tracker.application.dto;

import com.microexpense.tracker.domain.model.ExpenseCategory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Aggregated spending metrics for a single category within a calendar month.
 */
public record CategoryBreakdown(
        ExpenseCategory category,
        BigDecimal totalSpent,
        int transactionCount,
        BigDecimal percentageOfTotalSpent
) {

    private static final int SCALE = 2;

    public CategoryBreakdown {
        Objects.requireNonNull(category, "Category must not be null.");
        Objects.requireNonNull(totalSpent, "Total spent must not be null.");
        Objects.requireNonNull(percentageOfTotalSpent, "Percentage must not be null.");

        if (totalSpent.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Total spent cannot be negative.");
        }
        if (transactionCount < 0) {
            throw new IllegalArgumentException("Transaction count cannot be negative.");
        }

        totalSpent = totalSpent.setScale(SCALE, RoundingMode.HALF_UP);
        percentageOfTotalSpent = percentageOfTotalSpent.setScale(SCALE, RoundingMode.HALF_UP);
    }
}
