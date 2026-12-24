package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Pure domain record representing the spending limit for a specific user and calendar month in base currency (PEN).
 */
public record MonthlyBudget(String userId, YearMonth yearMonth, Money limit) {

    public MonthlyBudget {
        userId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(yearMonth, "YearMonth must not be null.");
        Objects.requireNonNull(limit, "Budget limit must not be null.");

        if (limit.currency() != CurrencyCode.PEN) {
            throw new DomainValidationException("Monthly budget must be configured in base currency (PEN).");
        }
        if (!limit.isPositive()) {
            throw new DomainValidationException("Budget limit must be greater than zero.");
        }
    }

    public static MonthlyBudget pen(String userId, YearMonth yearMonth, BigDecimal limitAmount) {
        Objects.requireNonNull(limitAmount, "Budget limit must not be null.");
        return new MonthlyBudget(userId, yearMonth, Money.pen(limitAmount));
    }

    public static MonthlyBudget pen(YearMonth yearMonth, BigDecimal limitAmount) {
        return pen(UserAccount.DEFAULT_LOCAL_USER_ID, yearMonth, limitAmount);
    }

    public BigDecimal limitAmount() {
        return limit.amount();
    }
}
