package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain entity representing a savings envelope / goal scoped to a specific tenant ({@code userId}).
 */
public record SavingsGoal(
        String id,
        String userId,
        String name,
        Money targetAmount,
        Money savedAmount,
        LocalDate targetDate
) {

    private static final int MAX_NAME_LENGTH = 60;
    private static final int SHORT_ID_LENGTH = 8;
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    public SavingsGoal {
        Objects.requireNonNull(id, "Goal ID must not be null.");
        id = id.trim();
        if (id.isEmpty() || id.length() > 36 || id.chars().anyMatch(Character::isWhitespace)) {
            throw new DomainValidationException("Goal ID must be 1..36 non-whitespace characters.");
        }

        userId = UserAccount.requireValidUserId(userId);

        Objects.requireNonNull(name, "Goal name must not be null.");
        name = name.trim();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            throw new DomainValidationException("Goal name must be between 1 and " + MAX_NAME_LENGTH + " characters.");
        }

        Objects.requireNonNull(targetAmount, "Target amount must not be null.");
        if (targetAmount.currency() != CurrencyCode.PEN || !targetAmount.isPositive()) {
            throw new DomainValidationException("Goal target amount must be a positive PEN amount.");
        }

        Objects.requireNonNull(savedAmount, "Saved amount must not be null.");
        if (savedAmount.currency() != CurrencyCode.PEN || savedAmount.isNegative()) {
            throw new DomainValidationException("Goal saved amount must be a non-negative PEN amount.");
        }
    }

    public static SavingsGoal create(String userId, String name, BigDecimal targetAmountPen, LocalDate targetDate) {
        Objects.requireNonNull(targetAmountPen, "Target amount must not be null.");
        String shortId = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, SHORT_ID_LENGTH)
                .toUpperCase(Locale.ROOT);
        return new SavingsGoal(
                shortId,
                userId,
                name,
                Money.pen(targetAmountPen),
                Money.zero(CurrencyCode.PEN),
                targetDate
        );
    }

    public static SavingsGoal create(String name, BigDecimal targetAmountPen, LocalDate targetDate) {
        return create(UserAccount.DEFAULT_LOCAL_USER_ID, name, targetAmountPen, targetDate);
    }

    public static SavingsGoal reconstitute(
            String id,
            String userId,
            String name,
            BigDecimal targetAmountPen,
            BigDecimal savedAmountPen,
            LocalDate targetDate
    ) {
        return new SavingsGoal(
                id,
                userId,
                name,
                Money.pen(targetAmountPen),
                Money.pen(savedAmountPen),
                targetDate
        );
    }

    public SavingsGoal contribute(Money contribution) {
        Objects.requireNonNull(contribution, "Contribution must not be null.");
        if (contribution.currency() != CurrencyCode.PEN || !contribution.isPositive()) {
            throw new DomainValidationException("Contribution must be a positive PEN amount.");
        }
        return new SavingsGoal(id, userId, name, targetAmount, savedAmount.add(contribution), targetDate);
    }

    public SavingsGoal withdraw(Money withdrawal) {
        Objects.requireNonNull(withdrawal, "Withdrawal must not be null.");
        if (withdrawal.currency() != CurrencyCode.PEN || !withdrawal.isPositive()) {
            throw new DomainValidationException("Withdrawal must be a positive PEN amount.");
        }
        if (withdrawal.compareAmountTo(savedAmount) > 0) {
            throw new DomainValidationException(
                    "Cannot withdraw S/ " + withdrawal.amount().toPlainString()
                            + " from goal '" + name + "' with balance S/ " + savedAmount.amount().toPlainString() + "."
            );
        }
        return new SavingsGoal(id, userId, name, targetAmount, savedAmount.subtract(withdrawal), targetDate);
    }

    public boolean isCompleted() {
        return savedAmount.compareAmountTo(targetAmount) >= 0;
    }

    public Money remainingAmount() {
        if (isCompleted()) {
            return Money.zero(CurrencyCode.PEN);
        }
        return targetAmount.subtract(savedAmount);
    }

    public BigDecimal progressPercentage() {
        return savedAmount.amount()
                .multiply(ONE_HUNDRED)
                .divide(targetAmount.amount(), Money.MONETARY_SCALE, RoundingMode.HALF_UP);
    }
}
