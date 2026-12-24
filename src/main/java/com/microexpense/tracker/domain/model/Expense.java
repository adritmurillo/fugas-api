package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain entity representing a single logged expense scoped to a specific tenant ({@code userId}).
 */
public record Expense(
        String id,
        String userId,
        LocalDate date,
        Money originalAmount,
        BigDecimal exchangeRateToPen,
        Money baseAmountPen,
        ExpenseCategory category,
        ExpenseNature nature,
        String description,
        TransactionSource source,
        String externalHash,
        Instant createdAt
) implements CashFlowEntry {

    private static final int MAX_DESCRIPTION_LENGTH = 120;
    private static final int SHORT_ID_LENGTH = 8;

    public Expense {
        Objects.requireNonNull(id, "Expense ID must not be null.");
        id = id.trim();
        if (id.isEmpty() || id.length() > 36 || id.chars().anyMatch(Character::isWhitespace)) {
            throw new DomainValidationException("Expense ID must be 1..36 non-whitespace characters.");
        }

        userId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(date, "Expense date must not be null.");
        Objects.requireNonNull(originalAmount, "Original expense amount must not be null.");
        if (!originalAmount.isPositive()) {
            throw new DomainValidationException("Expense amount must be greater than zero.");
        }

        exchangeRateToPen = Money.normalizeExchangeRate(originalAmount.currency(), exchangeRateToPen);

        Objects.requireNonNull(baseAmountPen, "Base PEN amount must not be null.");
        if (baseAmountPen.currency() != CurrencyCode.PEN || !baseAmountPen.isPositive()) {
            throw new DomainValidationException("Base expense amount must be a positive PEN amount.");
        }

        Money expectedBase = originalAmount.convertTo(CurrencyCode.PEN, exchangeRateToPen);
        if (!expectedBase.equals(baseAmountPen)) {
            throw new DomainValidationException(
                    "Inconsistent base PEN amount: expected " + expectedBase.amount()
                            + " but got " + baseAmountPen.amount() + "."
            );
        }

        Objects.requireNonNull(category, "Expense category must not be null.");
        Objects.requireNonNull(nature, "Expense nature must not be null.");

        description = (description == null) ? "" : description.trim();
        if (description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new DomainValidationException(
                    "Description cannot exceed " + MAX_DESCRIPTION_LENGTH + " characters."
            );
        }

        source = (source == null) ? TransactionSource.MANUAL : source;
        if (externalHash != null) {
            externalHash = externalHash.trim();
            if (externalHash.isEmpty()) {
                externalHash = null;
            }
        }
        if (source != TransactionSource.MANUAL && externalHash == null) {
            throw new DomainValidationException(
                    "Imported expense (" + source + ") must include a non-blank idempotency hash."
            );
        }
    }

    public static Expense createPen(
            LocalDate date,
            BigDecimal amountPen,
            ExpenseCategory category,
            ExpenseNature nature,
            String description
    ) {
        return create(UserAccount.DEFAULT_LOCAL_USER_ID, date, Money.pen(amountPen), BigDecimal.ONE, category, nature, description);
    }

    public static Expense create(
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            ExpenseCategory category,
            ExpenseNature nature,
            String description
    ) {
        return create(UserAccount.DEFAULT_LOCAL_USER_ID, date, originalAmount, exchangeRateToPen, category, nature, description);
    }

    public static Expense create(
            String userId,
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            ExpenseCategory category,
            ExpenseNature nature,
            String description
    ) {
        return buildNew(userId, date, originalAmount, exchangeRateToPen, category, nature, description, TransactionSource.MANUAL, null);
    }

    public static Expense createImported(
            String userId,
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            ExpenseCategory category,
            ExpenseNature nature,
            String description,
            TransactionSource source,
            String externalHash
    ) {
        Objects.requireNonNull(source, "Import source must not be null.");
        if (source == TransactionSource.MANUAL) {
            throw new DomainValidationException("Imported expense cannot use MANUAL source.");
        }
        return buildNew(userId, date, originalAmount, exchangeRateToPen, category, nature, description, source, externalHash);
    }

    public static Expense reconstitute(
            String id,
            String userId,
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            Money baseAmountPen,
            ExpenseCategory category,
            ExpenseNature nature,
            String description,
            TransactionSource source,
            String externalHash
    ) {
        return reconstitute(
                id, userId, date, originalAmount, exchangeRateToPen, baseAmountPen,
                category, nature, description, source, externalHash, null
        );
    }

    public static Expense reconstitute(
            String id,
            String userId,
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            Money baseAmountPen,
            ExpenseCategory category,
            ExpenseNature nature,
            String description,
            TransactionSource source,
            String externalHash,
            Instant createdAt
    ) {
        return new Expense(
                id, userId, date, originalAmount, exchangeRateToPen, baseAmountPen,
                category, nature, description, source, externalHash, createdAt
        );
    }

    public Expense withCreatedAt(Instant timestamp) {
        return new Expense(
                id, userId, date, originalAmount, exchangeRateToPen, baseAmountPen,
                category, nature, description, source, externalHash, timestamp
        );
    }

    private static Expense buildNew(
            String userId,
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            ExpenseCategory category,
            ExpenseNature nature,
            String description,
            TransactionSource source,
            String externalHash
    ) {
        Objects.requireNonNull(originalAmount, "Original expense amount must not be null.");
        BigDecimal normalizedRate = Money.normalizeExchangeRate(originalAmount.currency(), exchangeRateToPen);
        Money basePen = originalAmount.convertTo(CurrencyCode.PEN, normalizedRate);
        String shortId = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, SHORT_ID_LENGTH)
                .toUpperCase(Locale.ROOT);
        return new Expense(
                shortId, userId, date, originalAmount, normalizedRate, basePen,
                category, nature, description, source, externalHash, null
        );
    }

    public BigDecimal amount() {
        return baseAmountPen.amount();
    }

    public boolean isMicroExpense() {
        return nature == ExpenseNature.MICRO;
    }

    public boolean isFixedExpense() {
        return nature == ExpenseNature.FIXED;
    }
}
