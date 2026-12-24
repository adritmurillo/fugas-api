package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.application.dto.LogExpenseCommand;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.UserAccount;

import java.util.List;

public interface ManageExpensesUseCase {

    Expense logExpense(String userId, LogExpenseCommand command);

    List<Expense> getRecentExpenses(String userId, int limit);

    boolean deleteExpense(String userId, String rawExpenseId);

    default Expense logExpense(LogExpenseCommand command) {
        return logExpense(UserAccount.DEFAULT_LOCAL_USER_ID, command);
    }

    default List<Expense> getRecentExpenses(int limit) {
        return getRecentExpenses(UserAccount.DEFAULT_LOCAL_USER_ID, limit);
    }

    default boolean deleteExpense(String rawExpenseId) {
        return deleteExpense(UserAccount.DEFAULT_LOCAL_USER_ID, rawExpenseId);
    }
}
