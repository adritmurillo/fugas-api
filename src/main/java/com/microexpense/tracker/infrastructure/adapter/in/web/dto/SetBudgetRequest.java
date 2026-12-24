package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record SetBudgetRequest(
        @NotNull(message = "Budget limit is required.")
        @DecimalMin(value = "0.01", message = "Budget limit must be greater than zero.")
        @Digits(integer = 12, fraction = 2, message = "Budget limit can have at most 2 decimal places.")
        BigDecimal limitAmountPen
) {
}
