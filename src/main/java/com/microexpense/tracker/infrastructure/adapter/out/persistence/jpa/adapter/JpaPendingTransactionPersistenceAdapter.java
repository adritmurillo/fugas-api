package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter;

import com.microexpense.tracker.application.port.out.PendingTransactionRepositoryPort;
import com.microexpense.tracker.domain.model.PendingTransaction;
import com.microexpense.tracker.domain.model.PendingTransactionStatus;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.PendingTransactionJpaEntity;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataPendingTransactionRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class JpaPendingTransactionPersistenceAdapter implements PendingTransactionRepositoryPort {

    private final SpringDataPendingTransactionRepository repository;

    public JpaPendingTransactionPersistenceAdapter(SpringDataPendingTransactionRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PendingTransaction> findPendingByUserId(String userId) {
        return repository.findAllByUserIdAndStatusOrderByCreatedAtDesc(userId, PendingTransactionStatus.PENDING)
                .stream()
                .map(PendingTransactionJpaEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PendingTransaction> findByIdAndUserId(String pendingId, String userId) {
        return repository.findByIdAndUserId(pendingId, userId)
                .map(PendingTransactionJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByUserIdAndExternalHash(String userId, String externalHash) {
        return repository.existsByUserIdAndExternalHash(userId, externalHash);
    }

    @Override
    @Transactional
    public void save(PendingTransaction pendingTransaction) {
        Objects.requireNonNull(pendingTransaction);
        Optional<PendingTransactionJpaEntity> existing = repository.findByIdAndUserId(
                pendingTransaction.id(), pendingTransaction.userId()
        );
        if (existing.isPresent()) {
            existing.get().updateResolution(pendingTransaction.status(), pendingTransaction.resolvedAt());
            repository.save(existing.get());
        } else {
            repository.save(PendingTransactionJpaEntity.fromDomain(pendingTransaction));
        }
    }

    @Override
    @Transactional
    public void deleteAllByUserId(String userId) {
        repository.deleteAllByUserId(userId);
    }
}
