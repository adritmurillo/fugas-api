package com.microexpense.tracker.application.dto;

import com.microexpense.tracker.domain.model.CurrencyCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Normalized row parsed from an external bank/Yape statement CSV before deduplication and classification.
 */
public record StatementImportRow(
        int rowNumber,
        LocalDate date,
        boolean isIncome,
        BigDecimal amount,
        CurrencyCode currency,
        BigDecimal exchangeRateToPen,
        String description,
        String operationId
) {
}
