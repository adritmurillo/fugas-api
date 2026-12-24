package com.microexpense.tracker.application.usecase;

import com.microexpense.tracker.application.dto.CreateSavingsGoalCommand;
import com.microexpense.tracker.application.dto.MonthlySummary;
import com.microexpense.tracker.application.dto.SavingsGoalProgress;
import com.microexpense.tracker.application.port.in.GetAnalyticsUseCase;
import com.microexpense.tracker.application.port.in.ManageSavingsGoalsUseCase;
import com.microexpense.tracker.application.port.out.SavingsGoalRepositoryPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.Money;
import com.microexpense.tracker.domain.model.SavingsGoal;
import com.microexpense.tracker.domain.model.UserAccount;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public class SavingsGoalApplicationService implements ManageSavingsGoalsUseCase {

    private final SavingsGoalRepositoryPort savingsGoalRepositoryPort;
    private final GetAnalyticsUseCase getAnalyticsUseCase;

    public SavingsGoalApplicationService(
            SavingsGoalRepositoryPort savingsGoalRepositoryPort,
            GetAnalyticsUseCase getAnalyticsUseCase
    ) {
        this.savingsGoalRepositoryPort = Objects.requireNonNull(savingsGoalRepositoryPort);
        this.getAnalyticsUseCase = Objects.requireNonNull(getAnalyticsUseCase);
    }

    @Override
    public SavingsGoal createGoal(String userId, CreateSavingsGoalCommand command) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(command, "CreateSavingsGoalCommand must not be null.");
        SavingsGoal goal = SavingsGoal.create(validUserId, command.name(), command.targetAmountPen(), command.targetDate());
        savingsGoalRepositoryPort.save(goal);
        return goal;
    }

    @Override
    public SavingsGoal contributeToGoal(String userId, String rawGoalId, BigDecimal amountPen) {
        String validUserId = UserAccount.requireValidUserId(userId);
        String normalizedId = normalizeRequiredId(rawGoalId);
        Objects.requireNonNull(amountPen, "Contribution amount must not be null.");

        SavingsGoal existing = savingsGoalRepositoryPort.findByIdAndUserId(normalizedId, validUserId)
                .orElseThrow(() -> new DomainValidationException("Savings goal not found: " + normalizedId));

        SavingsGoal updated = existing.contribute(Money.pen(amountPen));
        savingsGoalRepositoryPort.save(updated);
        return updated;
    }

    @Override
    public SavingsGoal withdrawFromGoal(String userId, String rawGoalId, BigDecimal amountPen) {
        String validUserId = UserAccount.requireValidUserId(userId);
        String normalizedId = normalizeRequiredId(rawGoalId);
        Objects.requireNonNull(amountPen, "Withdrawal amount must not be null.");

        SavingsGoal existing = savingsGoalRepositoryPort.findByIdAndUserId(normalizedId, validUserId)
                .orElseThrow(() -> new DomainValidationException("Savings goal not found: " + normalizedId));

        SavingsGoal updated = existing.withdraw(Money.pen(amountPen));
        savingsGoalRepositoryPort.save(updated);
        return updated;
    }

    @Override
    public List<SavingsGoalProgress> listGoalsWithImpact(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        MonthlySummary currentSummary = getAnalyticsUseCase.getCurrentMonthSummary(validUserId);
        BigDecimal currentMonthMicroSpent = currentSummary.microSpent();

        List<SavingsGoal> goals = new ArrayList<>(savingsGoalRepositoryPort.findAllByUserId(validUserId));
        goals.sort(Comparator.comparing(SavingsGoal::isCompleted)
                .thenComparing(SavingsGoal::progressPercentage).reversed());

        List<SavingsGoalProgress> result = new ArrayList<>(goals.size());
        for (SavingsGoal goal : goals) {
            Money remaining = goal.remainingAmount();
            Optional<Integer> estimatedMonths = Optional.empty();
            if (!goal.isCompleted() && currentMonthMicroSpent.compareTo(BigDecimal.ZERO) > 0) {
                int months = remaining.amount()
                        .divide(currentMonthMicroSpent, 0, RoundingMode.CEILING)
                        .intValueExact();
                estimatedMonths = Optional.of(months);
            }

            result.add(new SavingsGoalProgress(
                    goal.id(),
                    goal.name(),
                    goal.targetAmount().amount(),
                    goal.savedAmount().amount(),
                    remaining.amount(),
                    goal.progressPercentage(),
                    goal.targetDate(),
                    goal.isCompleted(),
                    estimatedMonths
            ));
        }
        return List.copyOf(result);
    }

    @Override
    public boolean deleteGoal(String userId, String rawGoalId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        return savingsGoalRepositoryPort.deleteByIdAndUserId(normalizeRequiredId(rawGoalId), validUserId);
    }

    private String normalizeRequiredId(String rawGoalId) {
        if (rawGoalId == null || rawGoalId.trim().isEmpty()) {
            throw new DomainValidationException("Goal ID must not be blank.");
        }
        String trimmed = rawGoalId.trim();
        return trimmed.contains("-") ? trimmed.toLowerCase(Locale.ROOT) : trimmed.toUpperCase(Locale.ROOT);
    }
}
