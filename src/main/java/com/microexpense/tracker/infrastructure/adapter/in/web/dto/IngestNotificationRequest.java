package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record IngestNotificationRequest(
        @Size(max = 100, message = "App package name is too long.")
        String appPackage,
        @Size(max = 120, message = "Notification title is too long.")
        String title,
        @NotBlank(message = "Notification body is required.")
        @Size(max = 500, message = "Notification body cannot exceed 500 characters.")
        String body,
        Instant receivedAt,
        @Size(max = 80, message = "Notification ID is too long.")
        String notificationId,
        @DecimalMin(value = "0.0001", message = "Exchange rate must be greater than zero.")
        @Digits(integer = 8, fraction = 4, message = "Exchange rate can have at most 4 decimal places.")
        BigDecimal defaultUsdExchangeRate
) {
}
