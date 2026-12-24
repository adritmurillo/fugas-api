package com.microexpense.tracker.application.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record IngestMobileNotificationCommand(
        String appPackage,
        String title,
        String body,
        Instant receivedAt,
        String notificationId,
        BigDecimal defaultUsdExchangeRate
) {
}
