package com.microexpense.tracker.application.dto;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.TransactionSource;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SyncExpenseMutation(
        String clientId,
        boolean deleted,
        LocalDate date,
        BigDecimal amount,
        CurrencyCode currency,
        BigDecimal exchangeRateToPen,
        ExpenseCategory category,
        ExpenseNature nature,
        String description,
        TransactionSource source,
        String externalHash
) {
}
