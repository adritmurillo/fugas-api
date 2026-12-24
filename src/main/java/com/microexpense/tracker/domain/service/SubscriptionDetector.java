package com.microexpense.tracker.domain.service;

import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure domain service that analyzes expense history to detect active monthly subscriptions
 * without requiring OS-level inspection of App Store / Google Play internals.
 */
public class SubscriptionDetector {

    private static final int MIN_MERCHANT_KEY_LENGTH = 3;
    private static final long MIN_MONTHLY_INTERVAL_DAYS = 25L;
    private static final long MAX_MONTHLY_INTERVAL_DAYS = 35L;
    private static final long MAX_INACTIVITY_DAYS = 45L;
    private static final long DUE_SOON_WINDOW_DAYS = 7L;
    private static final BigDecimal MAX_PRICE_VARIANCE_RATIO = new BigDecimal("0.12");

    /**
     * Pure domain detection result describing a recurring monthly subscription candidate.
     */
    public record DetectedCandidate(
            String merchantKey,
            String displayName,
            BigDecimal estimatedMonthlyAmountPen,
            int occurrencesDetected,
            LocalDate lastChargeDate,
            LocalDate nextExpectedDate,
            long daysUntilNextCharge,
            boolean dueSoon
    ) {
    }

    public List<DetectedCandidate> detectActiveMonthlySubscriptions(
            List<Expense> expenses,
            LocalDate referenceDate
    ) {
        Objects.requireNonNull(expenses, "Expenses list must not be null.");
        Objects.requireNonNull(referenceDate, "Reference date must not be null.");

        Map<String, List<Expense>> groupedByMerchant = new HashMap<>();
        for (Expense expense : expenses) {
            String key = TransactionClassifier.normalizeMerchantKey(expense.description());
            if (key.length() < MIN_MERCHANT_KEY_LENGTH) {
                continue;
            }
            groupedByMerchant.computeIfAbsent(key, ignored -> new ArrayList<>()).add(expense);
        }

        List<DetectedCandidate> detected = new ArrayList<>();
        for (Map.Entry<String, List<Expense>> entry : groupedByMerchant.entrySet()) {
            List<Expense> history = entry.getValue();
            if (history.size() < 2) {
                continue;
            }
            history.sort(Comparator.comparing(Expense::date));

            Expense latest = history.get(history.size() - 1);
            long daysSinceLastCharge = ChronoUnit.DAYS.between(latest.date(), referenceDate);
            if (daysSinceLastCharge > MAX_INACTIVITY_DAYS) {
                continue; // Likely cancelled or inactive subscription
            }

            if (!hasConsistentMonthlyIntervals(history)) {
                continue;
            }
            if (!hasStableAmount(history)) {
                continue;
            }

            BigDecimal averagePen = computeAverageAmountPen(history);
            LocalDate nextExpectedDate = latest.date().plusMonths(1);
            long daysUntilNext = ChronoUnit.DAYS.between(referenceDate, nextExpectedDate);
            boolean dueSoon = daysUntilNext >= 0 && daysUntilNext <= DUE_SOON_WINDOW_DAYS;

            detected.add(new DetectedCandidate(
                    entry.getKey(),
                    latest.description(),
                    averagePen,
                    history.size(),
                    latest.date(),
                    nextExpectedDate,
                    daysUntilNext,
                    dueSoon
            ));
        }

        detected.sort(Comparator.comparing(DetectedCandidate::nextExpectedDate)
                .thenComparing(DetectedCandidate::merchantKey));
        return List.copyOf(detected);
    }

    private boolean hasConsistentMonthlyIntervals(List<Expense> sortedHistory) {
        for (int i = 1; i < sortedHistory.size(); i++) {
            long gapDays = ChronoUnit.DAYS.between(sortedHistory.get(i - 1).date(), sortedHistory.get(i).date());
            if (gapDays < MIN_MONTHLY_INTERVAL_DAYS || gapDays > MAX_MONTHLY_INTERVAL_DAYS) {
                return false;
            }
        }
        return true;
    }

    private boolean hasStableAmount(List<Expense> history) {
        BigDecimal min = history.get(0).amount();
        BigDecimal max = min;
        for (Expense expense : history) {
            BigDecimal current = expense.amount();
            if (current.compareTo(min) < 0) {
                min = current;
            }
            if (current.compareTo(max) > 0) {
                max = current;
            }
        }
        BigDecimal spreadRatio = max.subtract(min).divide(min, 4, RoundingMode.HALF_UP);
        return spreadRatio.compareTo(MAX_PRICE_VARIANCE_RATIO) <= 0;
    }

    private BigDecimal computeAverageAmountPen(List<Expense> history) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Expense expense : history) {
            sum = sum.add(expense.amount());
        }
        return sum.divide(BigDecimal.valueOf(history.size()), Money.MONETARY_SCALE, RoundingMode.HALF_UP);
    }
}
