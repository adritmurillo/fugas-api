package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.application.dto.CreateSavingsGoalCommand;
import com.microexpense.tracker.application.dto.SavingsGoalProgress;
import com.microexpense.tracker.domain.model.SavingsGoal;
import com.microexpense.tracker.domain.model.UserAccount;

import java.math.BigDecimal;
import java.util.List;

public interface ManageSavingsGoalsUseCase {

    SavingsGoal createGoal(String userId, CreateSavingsGoalCommand command);

    SavingsGoal contributeToGoal(String userId, String rawGoalId, BigDecimal amountPen);

    SavingsGoal withdrawFromGoal(String userId, String rawGoalId, BigDecimal amountPen);

    List<SavingsGoalProgress> listGoalsWithImpact(String userId);

    boolean deleteGoal(String userId, String rawGoalId);

    default SavingsGoal createGoal(CreateSavingsGoalCommand command) {
        return createGoal(UserAccount.DEFAULT_LOCAL_USER_ID, command);
    }

    default SavingsGoal contributeToGoal(String rawGoalId, BigDecimal amountPen) {
        return contributeToGoal(UserAccount.DEFAULT_LOCAL_USER_ID, rawGoalId, amountPen);
    }

    default SavingsGoal withdrawFromGoal(String rawGoalId, BigDecimal amountPen) {
        return withdrawFromGoal(UserAccount.DEFAULT_LOCAL_USER_ID, rawGoalId, amountPen);
    }

    default List<SavingsGoalProgress> listGoalsWithImpact() {
        return listGoalsWithImpact(UserAccount.DEFAULT_LOCAL_USER_ID);
    }

    default boolean deleteGoal(String rawGoalId) {
        return deleteGoal(UserAccount.DEFAULT_LOCAL_USER_ID, rawGoalId);
    }
}
