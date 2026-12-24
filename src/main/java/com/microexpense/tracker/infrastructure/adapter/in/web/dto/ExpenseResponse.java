package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.TransactionSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ExpenseResponse(
        String id,
        LocalDate date,
        BigDecimal originalAmount,
        CurrencyCode originalCurrency,
        BigDecimal exchangeRateToPen,
        BigDecimal baseAmountPen,
        ExpenseCategory category,
        String categoryLabel,
        ExpenseNature nature,
        String natureLabel,
        String description,
        TransactionSource source,
        Instant createdAt
) {

    public static ExpenseResponse fromDomain(Expense expense) {
        return new ExpenseResponse(
                expense.id(),
                expense.date(),
                expense.originalAmount().amount(),
                expense.originalAmount().currency(),
                expense.exchangeRateToPen(),
                expense.baseAmountPen().amount(),
                expense.category(),
                expense.category().getDisplayName(),
                expense.nature(),
                expense.nature().getDisplayName(),
                expense.description(),
                expense.source(),
                expense.createdAt()
        );
    }
}
