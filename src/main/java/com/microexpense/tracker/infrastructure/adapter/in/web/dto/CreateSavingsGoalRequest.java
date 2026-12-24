package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateSavingsGoalRequest(
        @NotBlank(message = "Goal name is required.")
        @Size(max = 60, message = "Goal name cannot exceed 60 characters.")
        String name,
        @NotNull(message = "Target amount is required.")
        @DecimalMin(value = "0.01", message = "Target amount must be greater than zero.")
        @Digits(integer = 12, fraction = 2, message = "Target amount can have at most 2 decimal places.")
        BigDecimal targetAmountPen,
        LocalDate targetDate
) {
}
