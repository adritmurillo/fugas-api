package com.microexpense.tracker.domain.service;

import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubscriptionDetectorTest {

    private final SubscriptionDetector detector = new SubscriptionDetector();

    @Test
    void detectsActiveMonthlySubscriptionWithFxVarianceAndDueSoonFlag() {
        List<Expense> expenses = List.of(
                // Netflix charged monthly with slight PEN variation due to USD FX drift
                Expense.createPen(LocalDate.of(2026, 10, 20), new BigDecimal("44.90"), ExpenseCategory.BILLS_SERVICES, ExpenseNature.FIXED, "NETFLIX.COM *4411"),
                Expense.createPen(LocalDate.of(2026, 11, 20), new BigDecimal("46.20"), ExpenseCategory.BILLS_SERVICES, ExpenseNature.FIXED, "Netflix.com *9922"),
                // Weekly coffee purchases (7-day interval) -> MUST NOT trigger subscription false positive
                Expense.createPen(LocalDate.of(2026, 11, 1), new BigDecimal("14.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.MICRO, "Starbucks Miraflores"),
                Expense.createPen(LocalDate.of(2026, 11, 8), new BigDecimal("14.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.MICRO, "Starbucks Miraflores"),
                Expense.createPen(LocalDate.of(2026, 11, 15), new BigDecimal("14.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.MICRO, "Starbucks Miraflores"),
                // Monthly supermarket with high amount variance -> MUST NOT trigger subscription false positive
                Expense.createPen(LocalDate.of(2026, 10, 10), new BigDecimal("45.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.REGULAR, "Plaza Vea"),
                Expense.createPen(LocalDate.of(2026, 11, 10), new BigDecimal("190.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.REGULAR, "Plaza Vea"),
                // Cancelled old subscription (> 45 days inactive) -> MUST NOT haunt user
                Expense.createPen(LocalDate.of(2026, 7, 5), new BigDecimal("25.00"), ExpenseCategory.BILLS_SERVICES, ExpenseNature.FIXED, "Old Gym Plan"),
                Expense.createPen(LocalDate.of(2026, 8, 5), new BigDecimal("25.00"), ExpenseCategory.BILLS_SERVICES, ExpenseNature.FIXED, "Old Gym Plan")
        );

        // Today is Dec 16 -> Netflix next charge expected Dec 20 (4 days away -> dueSoon = true)
        List<SubscriptionDetector.DetectedCandidate> results =
                detector.detectActiveMonthlySubscriptions(expenses, LocalDate.of(2026, 12, 16));

        assertEquals(1, results.size());
        SubscriptionDetector.DetectedCandidate netflix = results.get(0);
        assertEquals("netflix com", netflix.merchantKey());
        assertEquals(new BigDecimal("45.55"), netflix.estimatedMonthlyAmountPen());
        assertEquals(2, netflix.occurrencesDetected());
        assertEquals(LocalDate.of(2026, 12, 20), netflix.nextExpectedDate());
        assertEquals(4L, netflix.daysUntilNextCharge());
        assertTrue(netflix.dueSoon());
    }
}
