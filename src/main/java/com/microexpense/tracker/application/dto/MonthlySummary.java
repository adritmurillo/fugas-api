package com.microexpense.tracker.application.dto;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;
import java.util.Optional;

/**
 * Read-model DTO summarizing monthly cashflow (incomes vs. outflows), fixed vs. variable/micro spending,
 * discretionary spending pace, and savings rate (all monetary values normalized to base PEN).
 */
public record MonthlySummary(
        YearMonth month,
        BigDecimal totalIncome,
        Optional<BigDecimal> budgetLimit,
        BigDecimal totalSpent,
        BigDecimal fixedSpent,
        BigDecimal regularSpent,
        BigDecimal microSpent,
        BigDecimal variableSpent,
        Optional<BigDecimal> remainingBalance,
        Optional<BigDecimal> budgetUsedPercentage,
        Optional<BigDecimal> discretionaryBudget,
        Optional<BigDecimal> discretionaryUsedPercentage,
        BigDecimal microExpenseSharePercentage,
        BigDecimal netCashFlow,
        Optional<BigDecimal> savingsRatePercentage,
        int elapsedDaysInMonth,
        int totalDaysInMonth,
        BigDecimal expectedPacePercentage,
        boolean paceWarningTriggered,
        boolean overBudget
) {

    public MonthlySummary {
        Objects.requireNonNull(month, "Month must not be null.");
        Objects.requireNonNull(totalIncome, "Total income must not be null.");
        Objects.requireNonNull(budgetLimit, "Budget limit Optional must not be null.");
        Objects.requireNonNull(totalSpent, "Total spent must not be null.");
        Objects.requireNonNull(fixedSpent, "Fixed spent must not be null.");
        Objects.requireNonNull(regularSpent, "Regular spent must not be null.");
        Objects.requireNonNull(microSpent, "Micro spent must not be null.");
        Objects.requireNonNull(variableSpent, "Variable spent must not be null.");
        Objects.requireNonNull(remainingBalance, "Remaining balance Optional must not be null.");
        Objects.requireNonNull(budgetUsedPercentage, "Budget used percentage Optional must not be null.");
        Objects.requireNonNull(discretionaryBudget, "Discretionary budget Optional must not be null.");
        Objects.requireNonNull(discretionaryUsedPercentage, "Discretionary used percentage Optional must not be null.");
        Objects.requireNonNull(microExpenseSharePercentage, "Micro expense share must not be null.");
        Objects.requireNonNull(netCashFlow, "Net cashflow must not be null.");
        Objects.requireNonNull(savingsRatePercentage, "Savings rate Optional must not be null.");
        Objects.requireNonNull(expectedPacePercentage, "Expected pace percentage must not be null.");
    }

    public boolean hasBudgetConfigured() {
        return budgetLimit.isPresent();
    }
}
