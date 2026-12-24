package com.microexpense.tracker.application.dto;

import java.math.BigDecimal;

public record NotificationIngestResult(
        NotificationIngestStatus status,
        String transactionId,
        BigDecimal baseAmountPen,
        String merchantOrCounterparty,
        String detail
) {
}
