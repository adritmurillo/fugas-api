package com.microexpense.tracker.application.usecase;

import com.microexpense.tracker.application.dto.CategoryBreakdown;
import com.microexpense.tracker.application.dto.LogExpenseCommand;
import com.microexpense.tracker.application.dto.LogIncomeCommand;
import com.microexpense.tracker.application.dto.MonthlySummary;
import com.microexpense.tracker.application.port.out.BudgetRepositoryPort;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.MonthlyBudget;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure unit tests for FinanceApplicationService using deterministic In-Memory Fakes (anti-BUG-009).
 */
class FinanceApplicationServiceTest {

    @Test
    void summaryHandlesNoBudgetNoIncomeAndNoExpensesWithoutDivisionByZero() {
        FinanceApplicationService service = createServiceAt("2026-12-15T12:00:00Z");

        MonthlySummary summary = service.getCurrentMonthSummary();
        assertFalse(summary.hasBudgetConfigured());
        assertEquals(new BigDecimal("0.00"), summary.totalIncome());
        assertEquals(new BigDecimal("0.00"), summary.totalSpent());
        assertEquals(new BigDecimal("0.00"), summary.netCashFlow());
        assertTrue(summary.savingsRatePercentage().isEmpty());
        assertEquals(new BigDecimal("0.00"), summary.microExpenseSharePercentage());
        assertEquals(new BigDecimal("48.39"), summary.expectedPacePercentage());
        assertFalse(summary.paceWarningTriggered());
        assertFalse(summary.overBudget());
    }

    @Test
    void fixedBillsEarlyInMonthDoNotTriggerFalsePositivePaceWarning() {
        // Day 2 of a 30-day month -> 6.67% expected pace
        FinanceApplicationService service = createServiceAt("2026-11-02T12:00:00Z");
        service.setCurrentMonthBudget(new BigDecimal("1500.00"));

        // Large fixed rent bill on day 2 + tiny coffee micro-expense
        service.logExpense(LogExpenseCommand.inPen(
                LocalDate.of(2026, 11, 2), new BigDecimal("850.00"), ExpenseCategory.BILLS_SERVICES, ExpenseNature.FIXED, "Rent"
        ));
        service.logExpense(LogExpenseCommand.inPen(
                LocalDate.of(2026, 11, 2), new BigDecimal("15.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.MICRO, "Coffee"
        ));

        MonthlySummary summary = service.getCurrentMonthSummary();
        assertEquals(new BigDecimal("865.00"), summary.totalSpent());
        assertEquals(new BigDecimal("850.00"), summary.fixedSpent());
        assertEquals(new BigDecimal("15.00"), summary.variableSpent());
        assertEquals(new BigDecimal("57.67"), summary.budgetUsedPercentage().orElseThrow());
        assertEquals(new BigDecimal("650.00"), summary.discretionaryBudget().orElseThrow());
        assertEquals(new BigDecimal("2.31"), summary.discretionaryUsedPercentage().orElseThrow());
        assertEquals(new BigDecimal("6.67"), summary.expectedPacePercentage());
        assertFalse(summary.paceWarningTriggered(), "Fixed rent should not trigger a false pace alarm");
        assertFalse(summary.overBudget());
    }

    @Test
    void variableSpendingExceedingDiscretionaryPaceTriggersWarningAndTracksCashflow() {
        FinanceApplicationService service = createServiceAt("2026-12-15T12:00:00Z"); // 15/31 = 48.39%
        service.setCurrentMonthBudget(new BigDecimal("1000.00"));

        // Variable incomes (e.g., partial salary + business sales + USD freelance)
        service.logIncome(LogIncomeCommand.inPen(LocalDate.of(2026, 12, 1), new BigDecimal("1800.00"), IncomeCategory.SALARY, "Base pay"));
        service.logIncome(new LogIncomeCommand(LocalDate.of(2026, 12, 10), new BigDecimal("100.00"), CurrencyCode.USD, new BigDecimal("3.75"), IncomeCategory.FREELANCE, "USD gig"));
        // Previous month income must be excluded
        service.logIncome(LogIncomeCommand.inPen(LocalDate.of(2026, 11, 28), new BigDecimal("9999.00"), IncomeCategory.BUSINESS_SALES, "Nov sales"));

        // Expenses: S/ 200 fixed + S/ 300 regular + USD 40 micro (@ 3.75 = S/ 150) => total S/ 650
        service.logExpense(LogExpenseCommand.inPen(LocalDate.of(2026, 12, 2), new BigDecimal("200.00"), ExpenseCategory.BILLS_SERVICES, ExpenseNature.FIXED, "Internet"));
        service.logExpense(LogExpenseCommand.inPen(LocalDate.of(2026, 12, 5), new BigDecimal("300.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.REGULAR, "Groceries"));
        service.logExpense(new LogExpenseCommand(LocalDate.of(2026, 12, 12), new BigDecimal("40.00"), CurrencyCode.USD, new BigDecimal("3.75"), ExpenseCategory.ONLINE_SHOPPING, ExpenseNature.MICRO, "Impulse USD order"));

        MonthlySummary summary = service.getCurrentMonthSummary();
        assertEquals(new BigDecimal("2175.00"), summary.totalIncome());
        assertEquals(new BigDecimal("650.00"), summary.totalSpent());
        assertEquals(new BigDecimal("1525.00"), summary.netCashFlow());
        assertEquals(new BigDecimal("70.11"), summary.savingsRatePercentage().orElseThrow()); // 1525/2175 = 70.11%
        assertEquals(new BigDecimal("800.00"), summary.discretionaryBudget().orElseThrow());
        assertEquals(new BigDecimal("56.25"), summary.discretionaryUsedPercentage().orElseThrow()); // 450/800 = 56.25%
        assertEquals(new BigDecimal("23.08"), summary.microExpenseSharePercentage()); // 150/650 = 23.08%
        assertTrue(summary.paceWarningTriggered(), "56.25% discretionary > 48.39% expected pace");
        assertFalse(summary.overBudget());
    }

    @Test
    void fixedBillsExhaustingBudgetAvoidsDivisionByZeroAndFlagsOverspend() {
        FinanceApplicationService service = createServiceAt("2026-12-05T10:00:00Z");
        service.setCurrentMonthBudget(new BigDecimal("1000.00"));
        service.logExpense(LogExpenseCommand.inPen(
                LocalDate.of(2026, 12, 1), new BigDecimal("1100.00"), ExpenseCategory.BILLS_SERVICES, ExpenseNature.FIXED, "Rent + power"
        ));

        MonthlySummary summary = service.getCurrentMonthSummary();
        assertEquals(new BigDecimal("-100.00"), summary.remainingBalance().orElseThrow());
        assertEquals(new BigDecimal("-100.00"), summary.discretionaryBudget().orElseThrow());
        assertTrue(summary.discretionaryUsedPercentage().isEmpty());
        assertTrue(summary.overBudget());
        assertTrue(summary.paceWarningTriggered());
    }

    @Test
    void summaryHandlesLeapYearFebruaryPace() {
        FinanceApplicationService leapYearService = createServiceAt("2024-02-15T09:00:00Z");
        MonthlySummary leapSummary = leapYearService.getCurrentMonthSummary();
        assertEquals(29, leapSummary.totalDaysInMonth());
        assertEquals(new BigDecimal("51.72"), leapSummary.expectedPacePercentage());

        FinanceApplicationService normalYearService = createServiceAt("2026-02-14T09:00:00Z");
        MonthlySummary normalSummary = normalYearService.getCurrentMonthSummary();
        assertEquals(28, normalSummary.totalDaysInMonth());
        assertEquals(new BigDecimal("50.00"), normalSummary.expectedPacePercentage());
    }

    @Test
    void categoryBreakdownGroupsConvertedAmountsAndSortsDescending() {
        FinanceApplicationService service = createServiceAt("2026-12-15T12:00:00Z");
        service.logExpense(LogExpenseCommand.inPen(LocalDate.of(2026, 12, 1), new BigDecimal("25.00"), ExpenseCategory.TRANSPORT, ExpenseNature.REGULAR, "Metro"));
        service.logExpense(LogExpenseCommand.inPen(LocalDate.of(2026, 12, 3), new BigDecimal("80.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.MICRO, "Cafe"));
        service.logExpense(LogExpenseCommand.inPen(LocalDate.of(2026, 12, 5), new BigDecimal("40.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.MICRO, "Bakery"));
        service.logExpense(new LogExpenseCommand(LocalDate.of(2026, 12, 8), new BigDecimal("100.00"), CurrencyCode.USD, new BigDecimal("3.75"), ExpenseCategory.BILLS_SERVICES, ExpenseNature.FIXED, "Cloud"));

        List<CategoryBreakdown> breakdown = service.getCurrentMonthCategoryBreakdown();
        assertEquals(3, breakdown.size());
        assertEquals(ExpenseCategory.BILLS_SERVICES, breakdown.get(0).category());
        assertEquals(new BigDecimal("375.00"), breakdown.get(0).totalSpent());
        assertEquals(ExpenseCategory.FOOD_SNACKS, breakdown.get(1).category());
        assertEquals(new BigDecimal("120.00"), breakdown.get(1).totalSpent());
        assertEquals(2, breakdown.get(1).transactionCount());
    }

    @Test
    void recentExpensesAndIncomesOrderSameDayNewestFirstAndDeleteCaseInsensitive() {
        FinanceApplicationService service = createServiceAt("2026-12-15T12:00:00Z");
        Expense first = service.logExpense(LogExpenseCommand.inPen(LocalDate.of(2026, 12, 15), new BigDecimal("12.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.MICRO, "First"));
        Expense second = service.logExpense(LogExpenseCommand.inPen(LocalDate.of(2026, 12, 15), new BigDecimal("20.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.REGULAR, "Second"));
        Income sale = service.logIncome(LogIncomeCommand.inPen(LocalDate.of(2026, 12, 15), new BigDecimal("310.00"), IncomeCategory.BUSINESS_SALES, "Counter sales"));

        List<Expense> recent = service.getRecentExpenses(2);
        assertEquals(second.id(), recent.get(0).id());
        assertEquals(first.id(), recent.get(1).id());

        assertTrue(service.deleteExpense(first.id().toLowerCase()));
        assertFalse(service.deleteExpense(first.id()));
        assertTrue(service.deleteIncome(sale.id().toLowerCase()));
        assertTrue(service.getRecentIncomes(5).isEmpty());

        assertThrows(DomainValidationException.class, () -> service.getRecentIncomes(0));
        assertThrows(DomainValidationException.class, () -> service.deleteIncome(" "));
    }

    private FinanceApplicationService createServiceAt(String isoInstant) {
        return new FinanceApplicationService(
                new InMemoryExpensePort(),
                new InMemoryIncomePort(),
                new InMemoryBudgetPort(),
                Clock.fixed(Instant.parse(isoInstant), ZoneOffset.UTC)
        );
    }

    private static final class InMemoryExpensePort implements ExpenseRepositoryPort {
        private final List<Expense> storage = new ArrayList<>();

        @Override
        public List<Expense> findAllByUserId(String userId) {
            return storage.stream().filter(e -> e.userId().equals(userId)).toList();
        }

        @Override
        public void save(Expense expense) {
            storage.add(expense);
        }

        @Override
        public void saveAll(List<Expense> expenses) {
            storage.addAll(expenses);
        }

        @Override
        public Set<String> findExistingExternalHashes(String userId, Set<String> candidateHashes) {
            Set<String> found = new HashSet<>();
            for (Expense expense : storage) {
                if (expense.userId().equals(userId) && expense.externalHash() != null && candidateHashes.contains(expense.externalHash())) {
                    found.add(expense.externalHash());
                }
            }
            return found;
        }

        @Override
        public boolean deleteByIdAndUserId(String expenseId, String userId) {
            return storage.removeIf(e -> e.id().equals(expenseId) && e.userId().equals(userId));
        }

        @Override
        public void deleteAllByUserId(String userId) {
            storage.removeIf(e -> e.userId().equals(userId));
        }
    }

    private static final class InMemoryIncomePort implements IncomeRepositoryPort {
        private final List<Income> storage = new ArrayList<>();

        @Override
        public List<Income> findAllByUserId(String userId) {
            return storage.stream().filter(i -> i.userId().equals(userId)).toList();
        }

        @Override
        public void save(Income income) {
            storage.add(income);
        }

        @Override
        public void saveAll(List<Income> incomes) {
            storage.addAll(incomes);
        }

        @Override
        public Set<String> findExistingExternalHashes(String userId, Set<String> candidateHashes) {
            Set<String> found = new HashSet<>();
            for (Income income : storage) {
                if (income.userId().equals(userId) && income.externalHash() != null && candidateHashes.contains(income.externalHash())) {
                    found.add(income.externalHash());
                }
            }
            return found;
        }

        @Override
        public boolean deleteByIdAndUserId(String incomeId, String userId) {
            return storage.removeIf(i -> i.id().equals(incomeId) && i.userId().equals(userId));
        }

        @Override
        public void deleteAllByUserId(String userId) {
            storage.removeIf(i -> i.userId().equals(userId));
        }
    }

    private static final class InMemoryBudgetPort implements BudgetRepositoryPort {
        private final Map<String, MonthlyBudget> storage = new HashMap<>();

        @Override
        public Optional<MonthlyBudget> findByUserIdAndMonth(String userId, YearMonth yearMonth) {
            return Optional.ofNullable(storage.get(userId + "|" + yearMonth));
        }

        @Override
        public void save(MonthlyBudget budget) {
            storage.put(budget.userId() + "|" + budget.yearMonth(), budget);
        }

        @Override
        public void deleteAllByUserId(String userId) {
            storage.values().removeIf(b -> b.userId().equals(userId));
        }
    }
}
