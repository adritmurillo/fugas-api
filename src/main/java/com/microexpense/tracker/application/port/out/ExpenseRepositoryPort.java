package com.microexpense.tracker.application.port.out;

import com.microexpense.tracker.application.dto.SyncDelta;
import com.microexpense.tracker.domain.model.Expense;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Tenant-scoped outbound port for expense persistence with offline-first sync & tombstone support.
 */
public interface ExpenseRepositoryPort {

    List<Expense> findAllByUserId(String userId);

    void save(Expense expense);

    void saveAll(List<Expense> expenses);

    Set<String> findExistingExternalHashes(String userId, Set<String> candidateHashes);

    boolean deleteByIdAndUserId(String expenseId, String userId);

    void deleteAllByUserId(String userId);

    default void upsertForSync(Expense expense) {
        save(expense);
    }

    default SyncDelta<Expense> findSyncDeltaSince(String userId, Instant since) {
        return new SyncDelta<>(findAllByUserId(userId), List.of());
    }
}
