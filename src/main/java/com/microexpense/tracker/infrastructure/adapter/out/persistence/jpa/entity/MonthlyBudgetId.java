package com.microexpense.tracker.infrastructure.adapter.out.persistence.jpa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

/**
 * Composite primary key (user_id, year_month) isolating monthly budgets per user.
 */
@Embeddable
public class MonthlyBudgetId implements Serializable {

    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "year_month", length = 7, nullable = false)
    private String yearMonth;

    protected MonthlyBudgetId() {
    }

    public MonthlyBudgetId(String userId, String yearMonth) {
        this.userId = userId;
        this.yearMonth = yearMonth;
    }

    public String getUserId() {
        return userId;
    }

    public String getYearMonth() {
        return yearMonth;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MonthlyBudgetId that)) return false;
        return Objects.equals(userId, that.userId) && Objects.equals(yearMonth, that.yearMonth);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, yearMonth);
    }
}
