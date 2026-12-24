package com.microexpense.tracker.application.port.out;

import com.microexpense.tracker.domain.model.PendingTransaction;

import java.util.List;
import java.util.Optional;

/**
 * Tenant-scoped outbound port for the "Por confirmar" pending transaction inbox.
 */
public interface PendingTransactionRepositoryPort {

    List<PendingTransaction> findPendingByUserId(String userId);

    Optional<PendingTransaction> findByIdAndUserId(String pendingId, String userId);

    boolean existsByUserIdAndExternalHash(String userId, String externalHash);

    void save(PendingTransaction pendingTransaction);

    void deleteAllByUserId(String userId);
}
