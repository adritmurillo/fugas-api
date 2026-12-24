package com.microexpense.tracker.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Closed domain hierarchy representing any real cashflow entry scoped to a specific tenant ({@code userId}).
 */
public sealed interface CashFlowEntry permits Expense, Income {

    String id();

    String userId();

    LocalDate date();

    Money originalAmount();

    BigDecimal exchangeRateToPen();

    Money baseAmountPen();

    String description();

    TransactionSource source();

    String externalHash();

    Instant createdAt();

    default boolean isInMonth(YearMonth targetMonth) {
        Objects.requireNonNull(targetMonth, "Target month must not be null.");
        return YearMonth.from(date()).equals(targetMonth);
    }
}
