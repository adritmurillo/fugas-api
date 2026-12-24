package com.microexpense.tracker.infrastructure.adapter.out.persistence.csv;

import com.microexpense.tracker.application.port.out.PendingTransactionRepositoryPort;
import com.microexpense.tracker.domain.model.PendingTransaction;
import com.microexpense.tracker.domain.model.PendingTransactionStatus;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight in-memory adapter active only under the legacy CLI/CSV profile.
 */
public class InMemoryPendingTransactionPersistenceAdapter implements PendingTransactionRepositoryPort {

    private final Map<String, PendingTransaction> store = new ConcurrentHashMap<>();

    @Override
    public List<PendingTransaction> findPendingByUserId(String userId) {
        return store.values().stream()
                .filter(p -> p.userId().equals(userId) && p.status() == PendingTransactionStatus.PENDING)
                .toList();
    }

    @Override
    public Optional<PendingTransaction> findByIdAndUserId(String pendingId, String userId) {
        PendingTransaction found = store.get(pendingId);
        if (found == null || !found.userId().equals(userId)) {
            return Optional.empty();
        }
        return Optional.of(found);
    }

    @Override
    public boolean existsByUserIdAndExternalHash(String userId, String externalHash) {
        return store.values().stream()
                .anyMatch(p -> p.userId().equals(userId) && externalHash.equals(p.externalHash()));
    }

    @Override
    public void save(PendingTransaction pendingTransaction) {
        store.put(pendingTransaction.id(), pendingTransaction);
    }

    @Override
    public void deleteAllByUserId(String userId) {
        store.entrySet().removeIf(e -> e.getValue().userId().equals(userId));
    }
}
