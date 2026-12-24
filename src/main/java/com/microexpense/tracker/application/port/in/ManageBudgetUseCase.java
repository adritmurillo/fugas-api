package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.domain.model.MonthlyBudget;
import com.microexpense.tracker.domain.model.UserAccount;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Optional;

public interface ManageBudgetUseCase {

    MonthlyBudget setMonthlyBudget(String userId, YearMonth yearMonth, BigDecimal limitAmount);

    Optional<MonthlyBudget> getMonthlyBudget(String userId, YearMonth yearMonth);

    MonthlyBudget setCurrentMonthBudget(String userId, BigDecimal limitAmount);

    Optional<MonthlyBudget> getCurrentMonthBudget(String userId);

    default MonthlyBudget setCurrentMonthBudget(BigDecimal limitAmount) {
        return setCurrentMonthBudget(UserAccount.DEFAULT_LOCAL_USER_ID, limitAmount);
    }

    default MonthlyBudget setMonthlyBudget(YearMonth yearMonth, BigDecimal limitAmount) {
        return setMonthlyBudget(UserAccount.DEFAULT_LOCAL_USER_ID, yearMonth, limitAmount);
    }

    default Optional<MonthlyBudget> getCurrentMonthBudget() {
        return getCurrentMonthBudget(UserAccount.DEFAULT_LOCAL_USER_ID);
    }

    default Optional<MonthlyBudget> getMonthlyBudget(YearMonth yearMonth) {
        return getMonthlyBudget(UserAccount.DEFAULT_LOCAL_USER_ID, yearMonth);
    }
}
