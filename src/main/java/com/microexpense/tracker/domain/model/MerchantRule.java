package com.microexpense.tracker.domain.model;

import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.service.TransactionClassifier;

import java.time.Instant;
import java.util.Objects;

/**
 * Pure domain entity representing a per-user auto-learned categorization rule for a merchant or counterparty.
 */
public final class MerchantRule {

    private static final int MIN_MERCHANT_KEY_LENGTH = 2;
    private static final int MAX_DISPLAY_LENGTH = 120;

    private final String userId;
    private final EntryKind entryKind;
    private final String merchantKey;
    private final String displayName;
    private final ExpenseCategory expenseCategory;
    private final ExpenseNature expenseNature;
    private final IncomeCategory incomeCategory;
    private final Instant updatedAt;

    private MerchantRule(
            String userId,
            EntryKind entryKind,
            String merchantKey,
            String displayName,
            ExpenseCategory expenseCategory,
            ExpenseNature expenseNature,
            IncomeCategory incomeCategory,
            Instant updatedAt
    ) {
        this.userId = UserAccount.requireValidUserId(userId);
        this.entryKind = Objects.requireNonNull(entryKind, "EntryKind must not be null.");
        this.merchantKey = requireValidMerchantKey(merchantKey);
        this.displayName = sanitizeDisplayName(displayName, this.merchantKey);
        this.expenseCategory = expenseCategory;
        this.expenseNature = expenseNature;
        this.incomeCategory = incomeCategory;
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null.");

        if (entryKind == EntryKind.EXPENSE) {
            if (expenseCategory == null || expenseNature == null) {
                throw new DomainValidationException("Expense merchant rule requires category and nature.");
            }
        } else {
            if (incomeCategory == null) {
                throw new DomainValidationException("Income merchant rule requires income category.");
            }
        }
    }

    public static MerchantRule forExpense(
            String userId,
            String rawMerchantName,
            ExpenseCategory category,
            ExpenseNature nature,
            Instant updatedAt
    ) {
        String key = TransactionClassifier.normalizeMerchantKey(rawMerchantName);
        return new MerchantRule(userId, EntryKind.EXPENSE, key, rawMerchantName, category, nature, null, updatedAt);
    }

    public static MerchantRule forIncome(
            String userId,
            String rawMerchantName,
            IncomeCategory category,
            Instant updatedAt
    ) {
        String key = TransactionClassifier.normalizeMerchantKey(rawMerchantName);
        return new MerchantRule(userId, EntryKind.INCOME, key, rawMerchantName, null, null, category, updatedAt);
    }

    public static MerchantRule reconstitute(
            String userId,
            EntryKind entryKind,
            String merchantKey,
            String displayName,
            ExpenseCategory expenseCategory,
            ExpenseNature expenseNature,
            IncomeCategory incomeCategory,
            Instant updatedAt
    ) {
        return new MerchantRule(
                userId, entryKind, merchantKey, displayName, expenseCategory, expenseNature, incomeCategory, updatedAt
        );
    }

    private static String requireValidMerchantKey(String rawKey) {
        if (rawKey == null || rawKey.trim().length() < MIN_MERCHANT_KEY_LENGTH) {
            throw new DomainValidationException(
                    "Merchant name must contain at least " + MIN_MERCHANT_KEY_LENGTH + " alphabetic characters to learn a rule."
            );
        }
        String trimmed = rawKey.trim();
        return trimmed.length() > MAX_DISPLAY_LENGTH ? trimmed.substring(0, MAX_DISPLAY_LENGTH) : trimmed;
    }

    private static String sanitizeDisplayName(String raw, String fallbackKey) {
        if (raw == null || raw.trim().isEmpty()) {
            return fallbackKey;
        }
        String trimmed = raw.trim();
        return trimmed.length() > MAX_DISPLAY_LENGTH ? trimmed.substring(0, MAX_DISPLAY_LENGTH) : trimmed;
    }

    public String userId() { return userId; }
    public EntryKind entryKind() { return entryKind; }
    public String merchantKey() { return merchantKey; }
    public String displayName() { return displayName; }
    public ExpenseCategory expenseCategory() { return expenseCategory; }
    public ExpenseNature expenseNature() { return expenseNature; }
    public IncomeCategory incomeCategory() { return incomeCategory; }
    public Instant updatedAt() { return updatedAt; }
}
