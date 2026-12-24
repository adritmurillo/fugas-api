package com.microexpense.tracker.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Input command DTO for creating a new savings goal / envelope.
 */
public record CreateSavingsGoalCommand(
        String name,
        BigDecimal targetAmountPen,
        LocalDate targetDate
) {
}
