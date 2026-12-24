package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter;

import com.microexpense.tracker.application.dto.SyncDelta;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.ExpenseJpaEntity;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataExpenseRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public class JpaExpensePersistenceAdapter implements ExpenseRepositoryPort {

    private final SpringDataExpenseRepository repository;
    private final Clock clock;

    public JpaExpensePersistenceAdapter(SpringDataExpenseRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> findAllByUserId(String userId) {
        return repository.findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(userId).stream()
                .map(ExpenseJpaEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public void save(Expense expense) {
        Objects.requireNonNull(expense);
        repository.save(ExpenseJpaEntity.fromDomain(expense, Instant.now(clock)));
    }

    @Override
    @Transactional
    public void saveAll(List<Expense> expenses) {
        Objects.requireNonNull(expenses);
        if (expenses.isEmpty()) {
            return;
        }
        Instant baseInstant = Instant.now(clock);
        List<ExpenseJpaEntity> entities = new ArrayList<>(expenses.size());
        for (int i = 0; i < expenses.size(); i++) {
            entities.add(ExpenseJpaEntity.fromDomain(expenses.get(i), baseInstant.plusNanos(i * 1_000L)));
        }
        repository.saveAll(entities);
    }

    @Override
    @Transactional
    public void upsertForSync(Expense expense) {
        Objects.requireNonNull(expense);
        Instant now = Instant.now(clock);
        Optional<ExpenseJpaEntity> existing = repository.findById(expense.id());
        if (existing.isPresent()) {
            ExpenseJpaEntity managed = existing.get();
            if (!managed.getUserId().equals(expense.userId())) {
                throw new DomainValidationException("Expense sync ID belongs to another account.");
            }
            managed.updateFromSync(expense, now);
            repository.save(managed);
        } else {
            repository.save(ExpenseJpaEntity.fromDomain(expense, now));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public SyncDelta<Expense> findSyncDeltaSince(String userId, Instant since) {
        List<ExpenseJpaEntity> changed = repository
                .findAllByUserIdAndUpdatedAtGreaterThanEqualOrderByUpdatedAtAscIdAsc(userId, since);
        List<Expense> upserted = new ArrayList<>();
        List<String> deletedIds = new ArrayList<>();
        for (ExpenseJpaEntity entity : changed) {
            if (entity.isDeleted()) {
                deletedIds.add(entity.getId());
            } else {
                upserted.add(entity.toDomain());
            }
        }
        return new SyncDelta<>(List.copyOf(upserted), List.copyOf(deletedIds));
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> findExistingExternalHashes(String userId, Set<String> candidateHashes) {
        Objects.requireNonNull(candidateHashes);
        if (candidateHashes.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(repository.findExistingExternalHashes(userId, candidateHashes));
    }

    @Override
    @Transactional
    public boolean deleteByIdAndUserId(String expenseId, String userId) {
        return repository.softDeleteByIdAndUserId(expenseId, userId, Instant.now(clock)) > 0;
    }

    @Override
    @Transactional
    public void deleteAllByUserId(String userId) {
        repository.deleteAllByUserId(userId);
    }
}
