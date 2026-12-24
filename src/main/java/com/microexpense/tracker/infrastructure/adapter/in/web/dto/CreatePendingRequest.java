package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.IncomeCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreatePendingRequest(
        EntryKind entryKind,
        LocalDate date,
        @NotNull(message = "Amount is required.")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero.")
        @Digits(integer = 12, fraction = 2, message = "Amount supports up to 2 decimal places.")
        BigDecimal amount,
        CurrencyCode currency,
        @DecimalMin(value = "0.0001", message = "Exchange rate must be greater than zero.")
        @Digits(integer = 8, fraction = 4, message = "Exchange rate supports up to 4 decimal places.")
        BigDecimal exchangeRateToPen,
        ExpenseCategory expenseCategory,
        ExpenseNature expenseNature,
        IncomeCategory incomeCategory,
        @Size(max = 120, message = "Description cannot exceed 120 characters.")
        String description,
        @Size(max = 32, message = "Source channel cannot exceed 32 characters.")
        String sourceChannel,
        @Size(max = 64, message = "External hash cannot exceed 64 characters.")
        String externalHash
) {
}
