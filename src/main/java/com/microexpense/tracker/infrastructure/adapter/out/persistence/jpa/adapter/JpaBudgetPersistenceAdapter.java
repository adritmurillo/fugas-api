package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.adapter;

import com.microexpense.tracker.application.port.out.BudgetRepositoryPort;
import com.microexpense.tracker.domain.model.MonthlyBudget;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.MonthlyBudgetId;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.MonthlyBudgetJpaEntity;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository.SpringDataBudgetRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Objects;
import java.util.Optional;

public class JpaBudgetPersistenceAdapter implements BudgetRepositoryPort {

    private final SpringDataBudgetRepository repository;
    private final Clock clock;

    public JpaBudgetPersistenceAdapter(SpringDataBudgetRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<MonthlyBudget> findByUserIdAndMonth(String userId, YearMonth yearMonth) {
        Objects.requireNonNull(yearMonth);
        MonthlyBudgetId key = new MonthlyBudgetId(userId, yearMonth.toString());
        return repository.findById(key).map(MonthlyBudgetJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public void save(MonthlyBudget budget) {
        Objects.requireNonNull(budget);
        MonthlyBudgetId key = new MonthlyBudgetId(budget.userId(), budget.yearMonth().toString());
        Instant now = Instant.now(clock);

        Optional<MonthlyBudgetJpaEntity> existing = repository.findById(key);
        if (existing.isPresent()) {
            MonthlyBudgetJpaEntity managed = existing.get();
            managed.updateLimit(budget.limitAmount(), now);
            repository.save(managed);
        } else {
            repository.save(MonthlyBudgetJpaEntity.fromDomain(budget, now));
        }
    }

    @Override
    @Transactional
    public void deleteAllByUserId(String userId) {
        repository.deleteAllByUserId(userId);
    }
}
