package com.microexpense.tracker.application.dto;

import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.IncomeCategory;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Input command DTO for logging an actual income inflow (variable salary, freelance, or business sales).
 */
public record LogIncomeCommand(
        LocalDate date,
        BigDecimal amount,
        CurrencyCode currency,
        BigDecimal exchangeRateToPen,
        IncomeCategory category,
        String description
) {

    public static LogIncomeCommand inPen(
            LocalDate date,
            BigDecimal amountPen,
            IncomeCategory category,
            String description
    ) {
        return new LogIncomeCommand(date, amountPen, CurrencyCode.PEN, BigDecimal.ONE, category, description);
    }
}
