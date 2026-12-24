package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Pure domain entity representing an auto-detected transaction queued in the user's "Por confirmar" Inbox
 * (from Apple Pay, bank email automation, or mobile notifications) prior to confirming into expenses/incomes.
 */
public final class PendingTransaction {

    private static final int MAX_DESCRIPTION_LENGTH = 120;
    private static final int MAX_SOURCE_LENGTH = 32;

    private final String id;
    private final String userId;
    private final EntryKind entryKind;
    private final LocalDate date;
    private final Money originalMoney;
    private final BigDecimal exchangeRateToPen;
    private final Money baseAmountPen;
    private final ExpenseCategory expenseCategory;
    private final ExpenseNature expenseNature;
    private final IncomeCategory incomeCategory;
    private final String description;
    private final String sourceChannel;
    private final String externalHash;
    private final PendingTransactionStatus status;
    private final Instant createdAt;
    private final Instant resolvedAt;

    private PendingTransaction(
            String id,
            String userId,
            EntryKind entryKind,
            LocalDate date,
            Money originalMoney,
            BigDecimal exchangeRateToPen,
            ExpenseCategory expenseCategory,
            ExpenseNature expenseNature,
            IncomeCategory incomeCategory,
            String description,
            String sourceChannel,
            String externalHash,
            PendingTransactionStatus status,
            Instant createdAt,
            Instant resolvedAt
    ) {
        if (id == null || id.trim().isEmpty()) {
            throw new DomainValidationException("PendingTransaction ID must not be blank.");
        }
        this.id = id.trim();
        this.userId = UserAccount.requireValidUserId(userId);
        this.entryKind = Objects.requireNonNull(entryKind, "EntryKind must not be null.");
        this.date = Objects.requireNonNull(date, "Transaction date must not be null.");
        this.originalMoney = Objects.requireNonNull(originalMoney, "Original money must not be null.");
        this.exchangeRateToPen = Money.normalizeExchangeRate(originalMoney.currency(), exchangeRateToPen);
        this.baseAmountPen = originalMoney.convertTo(CurrencyCode.PEN, this.exchangeRateToPen);
        this.expenseCategory = (entryKind == EntryKind.EXPENSE)
                ? (expenseCategory != null ? expenseCategory : ExpenseCategory.OTHER)
                : null;
        this.expenseNature = (entryKind == EntryKind.EXPENSE)
                ? (expenseNature != null ? expenseNature : ExpenseNature.REGULAR)
                : null;
        this.incomeCategory = (entryKind == EntryKind.INCOME)
                ? (incomeCategory != null ? incomeCategory : IncomeCategory.OTHER)
                : null;
        this.description = sanitizeDescription(description);
        this.sourceChannel = sanitizeSource(sourceChannel);
        this.externalHash = (externalHash == null || externalHash.trim().isEmpty()) ? null : externalHash.trim();
        this.status = Objects.requireNonNull(status, "Status must not be null.");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null.");
        this.resolvedAt = resolvedAt;
    }

    public static PendingTransaction createExpense(
            String userId,
            LocalDate date,
            Money originalMoney,
            BigDecimal exchangeRateToPen,
            ExpenseCategory category,
            ExpenseNature nature,
            String description,
            String sourceChannel,
            String externalHash,
            Instant now
    ) {
        return new PendingTransaction(
                UUID.randomUUID().toString(),
                userId,
                EntryKind.EXPENSE,
                date,
                originalMoney,
                exchangeRateToPen,
                category,
                nature,
                null,
                description,
                sourceChannel,
                externalHash,
                PendingTransactionStatus.PENDING,
                now,
                null
        );
    }

    public static PendingTransaction createIncome(
            String userId,
            LocalDate date,
            Money originalMoney,
            BigDecimal exchangeRateToPen,
            IncomeCategory category,
            String description,
            String sourceChannel,
            String externalHash,
            Instant now
    ) {
        return new PendingTransaction(
                UUID.randomUUID().toString(),
                userId,
                EntryKind.INCOME,
                date,
                originalMoney,
                exchangeRateToPen,
                null,
                null,
                category,
                description,
                sourceChannel,
                externalHash,
                PendingTransactionStatus.PENDING,
                now,
                null
        );
    }

    public static PendingTransaction reconstitute(
            String id,
            String userId,
            EntryKind entryKind,
            LocalDate date,
            Money originalMoney,
            BigDecimal exchangeRateToPen,
            ExpenseCategory expenseCategory,
            ExpenseNature expenseNature,
            IncomeCategory incomeCategory,
            String description,
            String sourceChannel,
            String externalHash,
            PendingTransactionStatus status,
            Instant createdAt,
            Instant resolvedAt
    ) {
        return new PendingTransaction(
                id, userId, entryKind, date, originalMoney, exchangeRateToPen,
                expenseCategory, expenseNature, incomeCategory,
                description, sourceChannel, externalHash, status, createdAt, resolvedAt
        );
    }

    public PendingTransaction markConfirmed(Instant now) {
        if (this.status != PendingTransactionStatus.PENDING) {
            throw new DomainValidationException("Pending transaction '" + id + "' has already been resolved.");
        }
        return new PendingTransaction(
                id, userId, entryKind, date, originalMoney, exchangeRateToPen,
                expenseCategory, expenseNature, incomeCategory,
                description, sourceChannel, externalHash,
                PendingTransactionStatus.CONFIRMED, createdAt, Objects.requireNonNull(now)
        );
    }

    public PendingTransaction markDismissed(Instant now) {
        if (this.status != PendingTransactionStatus.PENDING) {
            throw new DomainValidationException("Pending transaction '" + id + "' has already been resolved.");
        }
        return new PendingTransaction(
                id, userId, entryKind, date, originalMoney, exchangeRateToPen,
                expenseCategory, expenseNature, incomeCategory,
                description, sourceChannel, externalHash,
                PendingTransactionStatus.DISMISSED, createdAt, Objects.requireNonNull(now)
        );
    }

    private static String sanitizeDescription(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        return trimmed.length() > MAX_DESCRIPTION_LENGTH ? trimmed.substring(0, MAX_DESCRIPTION_LENGTH) : trimmed;
    }

    private static String sanitizeSource(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "APPLE_PAY";
        }
        String upper = raw.trim().toUpperCase(java.util.Locale.ROOT);
        return upper.length() > MAX_SOURCE_LENGTH ? upper.substring(0, MAX_SOURCE_LENGTH) : upper;
    }

    public String id() { return id; }
    public String userId() { return userId; }
    public EntryKind entryKind() { return entryKind; }
    public LocalDate date() { return date; }
    public Money originalMoney() { return originalMoney; }
    public BigDecimal exchangeRateToPen() { return exchangeRateToPen; }
    public Money baseAmountPen() { return baseAmountPen; }
    public ExpenseCategory expenseCategory() { return expenseCategory; }
    public ExpenseNature expenseNature() { return expenseNature; }
    public IncomeCategory incomeCategory() { return incomeCategory; }
    public String description() { return description; }
    public String sourceChannel() { return sourceChannel; }
    public String externalHash() { return externalHash; }
    public PendingTransactionStatus status() { return status; }
    public Instant createdAt() { return createdAt; }
    public Instant resolvedAt() { return resolvedAt; }
}
