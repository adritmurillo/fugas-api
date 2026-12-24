package com.microexpense.tracker.application.dto;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.TransactionSource;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SyncIncomeMutation(
        String clientId,
        boolean deleted,
        LocalDate date,
        BigDecimal amount,
        CurrencyCode currency,
        BigDecimal exchangeRateToPen,
        IncomeCategory category,
        String description,
        TransactionSource source,
        String externalHash
) {
}
