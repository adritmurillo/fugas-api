package com.microexpense.tracker.infrastructure.adapter.in.web.dto;

import com.microexpense.tracker.domain.model.SavingsGoal;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SavingsGoalResponse(
        String id,
        String name,
        BigDecimal targetAmountPen,
        BigDecimal savedAmountPen,
        BigDecimal remainingAmountPen,
        BigDecimal progressPercentage,
        LocalDate targetDate,
        boolean completed
) {

    public static SavingsGoalResponse fromDomain(SavingsGoal goal) {
        return new SavingsGoalResponse(
                goal.id(),
                goal.name(),
                goal.targetAmount().amount(),
                goal.savedAmount().amount(),
                goal.remainingAmount().amount(),
                goal.progressPercentage(),
                goal.targetDate(),
                goal.isCompleted()
        );
    }
}
