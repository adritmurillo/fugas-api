package com.microexpense.tracker.application.port.out;

import com.microexpense.tracker.application.dto.SyncDelta;
import com.microexpense.tracker.domain.model.Income;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Tenant-scoped outbound port for income persistence with offline-first sync & tombstone support.
 */
public interface IncomeRepositoryPort {

    List<Income> findAllByUserId(String userId);

    void save(Income income);

    void saveAll(List<Income> incomes);

    Set<String> findExistingExternalHashes(String userId, Set<String> candidateHashes);

    boolean deleteByIdAndUserId(String incomeId, String userId);

    void deleteAllByUserId(String userId);

    default void upsertForSync(Income income) {
        save(income);
    }

    default SyncDelta<Income> findSyncDeltaSince(String userId, Instant since) {
        return new SyncDelta<>(findAllByUserId(userId), List.of());
    }
}
