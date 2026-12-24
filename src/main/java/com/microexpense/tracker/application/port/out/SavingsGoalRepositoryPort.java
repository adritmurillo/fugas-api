package com.microexpense.tracker.application.port.out;

import com.microexpense.tracker.application.dto.SyncDelta;
import com.microexpense.tracker.domain.model.SavingsGoal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Tenant-scoped outbound port for savings goal persistence with offline-first sync & tombstone support.
 */
public interface SavingsGoalRepositoryPort {

    List<SavingsGoal> findAllByUserId(String userId);

    Optional<SavingsGoal> findByIdAndUserId(String goalId, String userId);

    void save(SavingsGoal goal);

    boolean deleteByIdAndUserId(String goalId, String userId);

    void deleteAllByUserId(String userId);

    default void upsertForSync(SavingsGoal goal) {
        save(goal);
    }

    default SyncDelta<SavingsGoal> findSyncDeltaSince(String userId, Instant since) {
        return new SyncDelta<>(findAllByUserId(userId), List.of());
    }
}
