package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter;

import com.microexpense.tracker.application.dto.SyncDelta;
import com.microexpense.tracker.application.port.out.SavingsGoalRepositoryPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.SavingsGoal;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.SavingsGoalJpaEntity;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataSavingsGoalRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class JpaSavingsGoalPersistenceAdapter implements SavingsGoalRepositoryPort {

    private final SpringDataSavingsGoalRepository repository;
    private final Clock clock;

    public JpaSavingsGoalPersistenceAdapter(SpringDataSavingsGoalRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SavingsGoal> findAllByUserId(String userId) {
        return repository.findAllByUserIdAndDeletedAtIsNull(userId).stream()
                .map(SavingsGoalJpaEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SavingsGoal> findByIdAndUserId(String goalId, String userId) {
        return repository.findByIdAndUserIdAndDeletedAtIsNull(goalId, userId).map(SavingsGoalJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public void save(SavingsGoal goal) {
        Objects.requireNonNull(goal);
        Instant now = Instant.now(clock);

        Optional<SavingsGoalJpaEntity> existing = repository.findByIdAndUserIdAndDeletedAtIsNull(goal.id(), goal.userId());
        if (existing.isPresent()) {
            SavingsGoalJpaEntity managed = existing.get();
            managed.updateFromDomain(goal, now);
            repository.save(managed);
        } else {
            repository.save(SavingsGoalJpaEntity.fromDomain(goal, now));
        }
    }

    @Override
    @Transactional
    public void upsertForSync(SavingsGoal goal) {
        Objects.requireNonNull(goal);
        Instant now = Instant.now(clock);
        Optional<SavingsGoalJpaEntity> existing = repository.findById(goal.id());
        if (existing.isPresent()) {
            SavingsGoalJpaEntity managed = existing.get();
            if (!managed.getUserId().equals(goal.userId())) {
                throw new DomainValidationException("Savings goal sync ID belongs to another account.");
            }
            managed.updateFromDomain(goal, now);
            repository.save(managed);
        } else {
            repository.save(SavingsGoalJpaEntity.fromDomain(goal, now));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public SyncDelta<SavingsGoal> findSyncDeltaSince(String userId, Instant since) {
        List<SavingsGoalJpaEntity> changed = repository
                .findAllByUserIdAndUpdatedAtGreaterThanEqualOrderByUpdatedAtAscIdAsc(userId, since);
        List<SavingsGoal> upserted = new ArrayList<>();
        List<String> deletedIds = new ArrayList<>();
        for (SavingsGoalJpaEntity entity : changed) {
            if (entity.isDeleted()) {
                deletedIds.add(entity.getId());
            } else {
                upserted.add(entity.toDomain());
            }
        }
        return new SyncDelta<>(List.copyOf(upserted), List.copyOf(deletedIds));
    }

    @Override
    @Transactional
    public boolean deleteByIdAndUserId(String goalId, String userId) {
        return repository.softDeleteByIdAndUserId(goalId, userId, Instant.now(clock)) > 0;
    }

    @Override
    @Transactional
    public void deleteAllByUserId(String userId) {
        repository.deleteAllByUserId(userId);
    }
}
