package com.microexpense.tracker.application.dto;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Input command DTO for logging a new expense with currency and behavioral nature (FIXED / REGULAR / MICRO).
 */
public record LogExpenseCommand(
        LocalDate date,
        BigDecimal amount,
        CurrencyCode currency,
        BigDecimal exchangeRateToPen,
        ExpenseCategory category,
        ExpenseNature nature,
        String description
) {

    public static LogExpenseCommand inPen(
            LocalDate date,
            BigDecimal amountPen,
            ExpenseCategory category,
            ExpenseNature nature,
            String description
    ) {
        return new LogExpenseCommand(date, amountPen, CurrencyCode.PEN, BigDecimal.ONE, category, nature, description);
    }
}
