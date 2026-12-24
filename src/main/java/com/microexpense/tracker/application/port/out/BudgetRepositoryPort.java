package com.microexpense.tracker.application.port.out;

import com.microexpense.tracker.domain.model.MonthlyBudget;

import java.time.YearMonth;
import java.util.Optional;

/**
 * Tenant-scoped outbound port for monthly budget persistence.
 */
public interface BudgetRepositoryPort {

    Optional<MonthlyBudget> findByUserIdAndMonth(String userId, YearMonth yearMonth);

    void save(MonthlyBudget budget);

    void deleteAllByUserId(String userId);
}
