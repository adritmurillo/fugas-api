package com.microexpense.tracker.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Read-model DTO describing an active recurring monthly subscription detected from expense history.
 */
public record DetectedSubscription(
        String merchantKey,
        String displayName,
        BigDecimal estimatedMonthlyAmountPen,
        int occurrencesDetected,
        LocalDate lastChargeDate,
        LocalDate nextExpectedDate,
        long daysUntilNextCharge,
        boolean dueSoon
) {
}
