package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain entity representing an actual recorded income inflow scoped to a specific tenant ({@code userId}).
 */
public record Income(
        String id,
        String userId,
        LocalDate date,
        Money originalAmount,
        BigDecimal exchangeRateToPen,
        Money baseAmountPen,
        IncomeCategory category,
        String description,
        TransactionSource source,
        String externalHash,
        Instant createdAt
) implements CashFlowEntry {

    private static final int MAX_DESCRIPTION_LENGTH = 120;
    private static final int SHORT_ID_LENGTH = 8;

    public Income {
        Objects.requireNonNull(id, "Income ID must not be null.");
        id = id.trim();
        if (id.isEmpty() || id.length() > 36 || id.chars().anyMatch(Character::isWhitespace)) {
            throw new DomainValidationException("Income ID must be 1..36 non-whitespace characters.");
        }

        userId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(date, "Income date must not be null.");
        Objects.requireNonNull(originalAmount, "Original income amount must not be null.");
        if (!originalAmount.isPositive()) {
            throw new DomainValidationException("Income amount must be greater than zero.");
        }

        exchangeRateToPen = Money.normalizeExchangeRate(originalAmount.currency(), exchangeRateToPen);

        Objects.requireNonNull(baseAmountPen, "Base PEN amount must not be null.");
        if (baseAmountPen.currency() != CurrencyCode.PEN || !baseAmountPen.isPositive()) {
            throw new DomainValidationException("Base income amount must be a positive PEN amount.");
        }

        Money expectedBase = originalAmount.convertTo(CurrencyCode.PEN, exchangeRateToPen);
        if (!expectedBase.equals(baseAmountPen)) {
            throw new DomainValidationException(
                    "Inconsistent base PEN amount: expected " + expectedBase.amount()
                            + " but got " + baseAmountPen.amount() + "."
            );
        }

        Objects.requireNonNull(category, "Income category must not be null.");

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
                    "Imported income (" + source + ") must include a non-blank idempotency hash."
            );
        }
    }

    public static Income createPen(
            LocalDate date,
            BigDecimal amountPen,
            IncomeCategory category,
            String description
    ) {
        return create(UserAccount.DEFAULT_LOCAL_USER_ID, date, Money.pen(amountPen), BigDecimal.ONE, category, description);
    }

    public static Income create(
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            IncomeCategory category,
            String description
    ) {
        return create(UserAccount.DEFAULT_LOCAL_USER_ID, date, originalAmount, exchangeRateToPen, category, description);
    }

    public static Income create(
            String userId,
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            IncomeCategory category,
            String description
    ) {
        return buildNew(userId, date, originalAmount, exchangeRateToPen, category, description, TransactionSource.MANUAL, null);
    }

    public static Income createImported(
            String userId,
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            IncomeCategory category,
            String description,
            TransactionSource source,
            String externalHash
    ) {
        Objects.requireNonNull(source, "Import source must not be null.");
        if (source == TransactionSource.MANUAL) {
            throw new DomainValidationException("Imported income cannot use MANUAL source.");
        }
        return buildNew(userId, date, originalAmount, exchangeRateToPen, category, description, source, externalHash);
    }

    public static Income reconstitute(
            String id,
            String userId,
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            Money baseAmountPen,
            IncomeCategory category,
            String description,
            TransactionSource source,
            String externalHash
    ) {
        return reconstitute(
                id, userId, date, originalAmount, exchangeRateToPen, baseAmountPen,
                category, description, source, externalHash, null
        );
    }

    public static Income reconstitute(
            String id,
            String userId,
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            Money baseAmountPen,
            IncomeCategory category,
            String description,
            TransactionSource source,
            String externalHash,
            Instant createdAt
    ) {
        return new Income(
                id, userId, date, originalAmount, exchangeRateToPen, baseAmountPen,
                category, description, source, externalHash, createdAt
        );
    }

    public Income withCreatedAt(Instant timestamp) {
        return new Income(
                id, userId, date, originalAmount, exchangeRateToPen, baseAmountPen,
                category, description, source, externalHash, timestamp
        );
    }

    private static Income buildNew(
            String userId,
            LocalDate date,
            Money originalAmount,
            BigDecimal exchangeRateToPen,
            IncomeCategory category,
            String description,
            TransactionSource source,
            String externalHash
    ) {
        Objects.requireNonNull(originalAmount, "Original income amount must not be null.");
        BigDecimal normalizedRate = Money.normalizeExchangeRate(originalAmount.currency(), exchangeRateToPen);
        Money basePen = originalAmount.convertTo(CurrencyCode.PEN, normalizedRate);
        String shortId = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, SHORT_ID_LENGTH)
                .toUpperCase(Locale.ROOT);
        return new Income(
                shortId, userId, date, originalAmount, normalizedRate, basePen,
                category, description, source, externalHash, null
        );
    }

    public BigDecimal amount() {
        return baseAmountPen.amount();
    }
}
