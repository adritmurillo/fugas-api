package com.microexpense.tracker.application.dto;

import java.time.Instant;

public record SyncPushResult(
        Instant serverTimestamp,
        int expensesUpserted,
        int expensesDeleted,
        int incomesUpserted,
        int incomesDeleted,
        int goalsUpserted,
        int goalsDeleted
) {
}
