package com.microexpense.tracker.application.dto;

public record ConfirmInboxBatchResult(
        int confirmedCount,
        int dismissedCount,
        int rulesLearnedCount
) {
}
