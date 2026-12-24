package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.repository;

import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.MonthlyBudgetId;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity.MonthlyBudgetJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataBudgetRepository extends JpaRepository<MonthlyBudgetJpaEntity, MonthlyBudgetId> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM MonthlyBudgetJpaEntity b WHERE b.id.userId = :userId")
    void deleteAllByUserId(@Param("userId") String userId);
}
