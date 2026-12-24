package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.TransactionSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record IncomeResponse(
        String id,
        LocalDate date,
        BigDecimal originalAmount,
        CurrencyCode originalCurrency,
        BigDecimal exchangeRateToPen,
        BigDecimal baseAmountPen,
        IncomeCategory category,
        String categoryLabel,
        String description,
        TransactionSource source,
        Instant createdAt
) {

    public static IncomeResponse fromDomain(Income income) {
        return new IncomeResponse(
                income.id(),
                income.date(),
                income.originalAmount().amount(),
                income.originalAmount().currency(),
                income.exchangeRateToPen(),
                income.baseAmountPen().amount(),
                income.category(),
                income.category().getDisplayName(),
                income.description(),
                income.source(),
                income.createdAt()
        );
    }
}
