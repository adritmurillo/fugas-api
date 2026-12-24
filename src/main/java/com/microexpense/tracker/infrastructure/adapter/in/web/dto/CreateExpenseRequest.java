package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateExpenseRequest(
        LocalDate date,
        @NotNull(message = "Amount is required.")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero.")
        @Digits(integer = 12, fraction = 2, message = "Amount can have at most 2 decimal places.")
        BigDecimal amount,
        CurrencyCode currency,
        @DecimalMin(value = "0.0001", message = "Exchange rate must be greater than zero.")
        @Digits(integer = 8, fraction = 4, message = "Exchange rate can have at most 4 decimal places.")
        BigDecimal exchangeRateToPen,
        @NotNull(message = "Category is required.")
        ExpenseCategory category,
        @NotNull(message = "Expense nature (FIXED, REGULAR, MICRO) is required.")
        ExpenseNature nature,
        @Size(max = 120, message = "Description cannot exceed 120 characters.")
        String description
) {
}
