package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Standardized JSON error payload returned by {@code GlobalExceptionHandler}.
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors
) {
}
