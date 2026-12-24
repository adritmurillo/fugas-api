package com.microexpense.tracker.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SyncGoalMutation(
        String clientId,
        boolean deleted,
        String name,
        BigDecimal targetAmountPen,
        BigDecimal savedAmountPen,
        LocalDate targetDate
) {
}
