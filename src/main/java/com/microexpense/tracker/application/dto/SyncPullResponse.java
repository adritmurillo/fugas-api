package com.microexpense.tracker.application.dto;

import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.SavingsGoal;

import java.time.Instant;
import java.util.List;

public record SyncPullResponse(
        Instant serverTimestamp,
        List<Expense> upsertedExpenses,
        List<String> deletedExpenseIds,
        List<Income> upsertedIncomes,
        List<String> deletedIncomeIds,
        List<SavingsGoal> upsertedGoals,
        List<String> deletedGoalIds
) {
}
