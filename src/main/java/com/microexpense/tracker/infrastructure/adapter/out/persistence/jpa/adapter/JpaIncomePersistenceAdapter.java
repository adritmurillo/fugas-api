package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter;

import com.microexpense.tracker.application.dto.SyncDelta;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.IncomeJpaEntity;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataIncomeRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public class JpaIncomePersistenceAdapter implements IncomeRepositoryPort {

    private final SpringDataIncomeRepository repository;
    private final Clock clock;

    public JpaIncomePersistenceAdapter(SpringDataIncomeRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Income> findAllByUserId(String userId) {
        return repository.findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(userId).stream()
                .map(IncomeJpaEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public void save(Income income) {
        Objects.requireNonNull(income);
        repository.save(IncomeJpaEntity.fromDomain(income, Instant.now(clock)));
    }

    @Override
    @Transactional
    public void saveAll(List<Income> incomes) {
        Objects.requireNonNull(incomes);
        if (incomes.isEmpty()) {
            return;
        }
        Instant baseInstant = Instant.now(clock);
        List<IncomeJpaEntity> entities = new ArrayList<>(incomes.size());
        for (int i = 0; i < incomes.size(); i++) {
            entities.add(IncomeJpaEntity.fromDomain(incomes.get(i), baseInstant.plusNanos(i * 1_000L)));
        }
        repository.saveAll(entities);
    }

    @Override
    @Transactional
    public void upsertForSync(Income income) {
        Objects.requireNonNull(income);
        Instant now = Instant.now(clock);
        Optional<IncomeJpaEntity> existing = repository.findById(income.id());
        if (existing.isPresent()) {
            IncomeJpaEntity managed = existing.get();
            if (!managed.getUserId().equals(income.userId())) {
                throw new DomainValidationException("Income sync ID belongs to another account.");
            }
            managed.updateFromSync(income, now);
            repository.save(managed);
        } else {
            repository.save(IncomeJpaEntity.fromDomain(income, now));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public SyncDelta<Income> findSyncDeltaSince(String userId, Instant since) {
        List<IncomeJpaEntity> changed = repository
                .findAllByUserIdAndUpdatedAtGreaterThanEqualOrderByUpdatedAtAscIdAsc(userId, since);
        List<Income> upserted = new ArrayList<>();
        List<String> deletedIds = new ArrayList<>();
        for (IncomeJpaEntity entity : changed) {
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
    public boolean deleteByIdAndUserId(String incomeId, String userId) {
        return repository.softDeleteByIdAndUserId(incomeId, userId, Instant.now(clock)) > 0;
    }

    @Override
    @Transactional
    public void deleteAllByUserId(String userId) {
        repository.deleteAllByUserId(userId);
    }
}
