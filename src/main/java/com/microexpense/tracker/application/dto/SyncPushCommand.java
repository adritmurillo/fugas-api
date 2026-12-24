package com.microexpense.tracker.application.dto;

import java.util.List;

public record SyncPushCommand(
        List<SyncExpenseMutation> expenses,
        List<SyncIncomeMutation> incomes,
        List<SyncGoalMutation> goals
) {
    public SyncPushCommand {
        expenses = (expenses == null) ? List.of() : List.copyOf(expenses);
        incomes = (incomes == null) ? List.of() : List.copyOf(incomes);
        goals = (goals == null) ? List.of() : List.copyOf(goals);
    }
}
