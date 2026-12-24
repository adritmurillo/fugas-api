package com.microexpense.tracker.application.dto;

/**
 * Outcome summary of an idempotent bank/Yape statement import batch.
 */
public record StatementImportResult(
        int totalRowsProcessed,
        int expensesImported,
        int incomesImported,
        int duplicatesSkipped
) {
}
