package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.application.dto.LogIncomeCommand;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.UserAccount;

import java.util.List;

public interface ManageIncomesUseCase {

    Income logIncome(String userId, LogIncomeCommand command);

    List<Income> getRecentIncomes(String userId, int limit);

    boolean deleteIncome(String userId, String rawIncomeId);

    default Income logIncome(LogIncomeCommand command) {
        return logIncome(UserAccount.DEFAULT_LOCAL_USER_ID, command);
    }

    default List<Income> getRecentIncomes(int limit) {
        return getRecentIncomes(UserAccount.DEFAULT_LOCAL_USER_ID, limit);
    }

    default boolean deleteIncome(String rawIncomeId) {
        return deleteIncome(UserAccount.DEFAULT_LOCAL_USER_ID, rawIncomeId);
    }
}
