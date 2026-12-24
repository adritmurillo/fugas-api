package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity;

import com.microexpense.tracker.domain.model.MonthlyBudget;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;

@Entity
@Table(name = "monthly_budgets")
public class MonthlyBudgetJpaEntity {

    @EmbeddedId
    private MonthlyBudgetId id;

    @Column(name = "limit_amount_pen", precision = 14, scale = 2, nullable = false)
    private BigDecimal limitAmountPen;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MonthlyBudgetJpaEntity() {
    }

    public static MonthlyBudgetJpaEntity fromDomain(MonthlyBudget budget, Instant now) {
        MonthlyBudgetJpaEntity entity = new MonthlyBudgetJpaEntity();
        entity.id = new MonthlyBudgetId(budget.userId(), budget.yearMonth().toString());
        entity.limitAmountPen = budget.limitAmount();
        entity.updatedAt = now;
        return entity;
    }

    public void updateLimit(BigDecimal newLimitAmountPen, Instant now) {
        this.limitAmountPen = newLimitAmountPen;
        this.updatedAt = now;
    }

    public MonthlyBudget toDomain() {
        return MonthlyBudget.pen(id.getUserId(), YearMonth.parse(id.getYearMonth()), limitAmountPen);
    }

    public MonthlyBudgetId getId() {
        return id;
    }

    public Long getVersion() {
        return version;
    }
}
