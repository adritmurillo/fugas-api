package com.microexpense.tracker.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Read-model DTO showing savings goal progress and how fast redirecting current-month micro-expenses would finish it.
 */
public record SavingsGoalProgress(
        String id,
        String name,
        BigDecimal targetAmountPen,
        BigDecimal savedAmountPen,
        BigDecimal remainingAmountPen,
        BigDecimal progressPercentage,
        LocalDate targetDate,
        boolean completed,
        Optional<Integer> estimatedMonthsIfRedirectingMicroExpenses
) {
}
