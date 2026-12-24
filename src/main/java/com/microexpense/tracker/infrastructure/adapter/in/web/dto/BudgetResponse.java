package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import com.microexpense.tracker.domain.model.MonthlyBudget;

import java.math.BigDecimal;

public record BudgetResponse(
        String yearMonth,
        BigDecimal limitAmountPen,
        String currency
) {

    public static BudgetResponse fromDomain(MonthlyBudget budget) {
        return new BudgetResponse(
                budget.yearMonth().toString(),
                budget.limitAmount(),
                budget.limit().currency().name()
        );
    }
}
