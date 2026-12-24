package com.microexpense.tracker.application.usecase;

import com.microexpense.tracker.application.dto.CategoryBreakdown;
import com.microexpense.tracker.application.dto.LogExpenseCommand;
import com.microexpense.tracker.application.dto.LogIncomeCommand;
import com.microexpense.tracker.application.dto.MonthlySummary;
import com.microexpense.tracker.application.port.in.GetAnalyticsUseCase;
import com.microexpense.tracker.application.port.in.ManageBudgetUseCase;
import com.microexpense.tracker.application.port.in.ManageExpensesUseCase;
import com.microexpense.tracker.application.port.in.ManageIncomesUseCase;
import com.microexpense.tracker.application.port.out.BudgetRepositoryPort;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.CashFlowEntry;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.Money;
import com.microexpense.tracker.domain.model.MonthlyBudget;
import com.microexpense.tracker.domain.model.UserAccount;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure multi-tenant application service orchestrating budgets, expenses, incomes, and discretionary pace analytics.
 */
public class FinanceApplicationService implements
        ManageBudgetUseCase,
        ManageExpensesUseCase,
        ManageIncomesUseCase,
        GetAnalyticsUseCase {

    private static final int MONETARY_SCALE = 2;
    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(MONETARY_SCALE, RoundingMode.HALF_UP);
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final ExpenseRepositoryPort expenseRepositoryPort;
    private final IncomeRepositoryPort incomeRepositoryPort;
    private final BudgetRepositoryPort budgetRepositoryPort;
    private final Clock clock;

    public FinanceApplicationService(
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            BudgetRepositoryPort budgetRepositoryPort,
            Clock clock
    ) {
        this.expenseRepositoryPort = Objects.requireNonNull(expenseRepositoryPort);
        this.incomeRepositoryPort = Objects.requireNonNull(incomeRepositoryPort);
        this.budgetRepositoryPort = Objects.requireNonNull(budgetRepositoryPort);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public LocalDate getToday() {
        return LocalDate.now(clock);
    }

    @Override
    public YearMonth getCurrentMonth() {
        return YearMonth.from(getToday());
    }

    @Override
    public MonthlyBudget setCurrentMonthBudget(String userId, BigDecimal limitAmount) {
        return setMonthlyBudget(userId, getCurrentMonth(), limitAmount);
    }

    @Override
    public MonthlyBudget setMonthlyBudget(String userId, YearMonth yearMonth, BigDecimal limitAmount) {
        String validUserId = UserAccount.requireValidUserId(userId);
        MonthlyBudget budget = MonthlyBudget.pen(validUserId, yearMonth, limitAmount);
        budgetRepositoryPort.save(budget);
        return budget;
    }

    @Override
    public Optional<MonthlyBudget> getCurrentMonthBudget(String userId) {
        return getMonthlyBudget(userId, getCurrentMonth());
    }

    @Override
    public Optional<MonthlyBudget> getMonthlyBudget(String userId, YearMonth yearMonth) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(yearMonth, "YearMonth must not be null.");
        return budgetRepositoryPort.findByUserIdAndMonth(validUserId, yearMonth);
    }

    @Override
    public Expense logExpense(String userId, LogExpenseCommand command) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(command, "LogExpenseCommand must not be null.");
        Objects.requireNonNull(command.amount(), "Expense amount must not be null.");
        Objects.requireNonNull(command.currency(), "Expense currency must not be null.");

        Money originalMoney = Money.of(command.amount(), command.currency());
        Expense expense = Expense.create(
                validUserId,
                command.date(),
                originalMoney,
                command.exchangeRateToPen(),
                command.category(),
                command.nature(),
                command.description()
        ).withCreatedAt(clock.instant());
        expenseRepositoryPort.save(expense);
        return expense;
    }

    @Override
    public Income logIncome(String userId, LogIncomeCommand command) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(command, "LogIncomeCommand must not be null.");
        Objects.requireNonNull(command.amount(), "Income amount must not be null.");
        Objects.requireNonNull(command.currency(), "Income currency must not be null.");

        Money originalMoney = Money.of(command.amount(), command.currency());
        Income income = Income.create(
                validUserId,
                command.date(),
                originalMoney,
                command.exchangeRateToPen(),
                command.category(),
                command.description()
        ).withCreatedAt(clock.instant());
        incomeRepositoryPort.save(income);
        return income;
    }

    @Override
    public MonthlySummary getCurrentMonthSummary(String userId) {
        return getMonthlySummary(userId, getCurrentMonth());
    }

    @Override
    public MonthlySummary getMonthlySummary(String userId, YearMonth targetMonth) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(targetMonth, "Target month must not be null.");

        BigDecimal totalIncome = ZERO_MONEY;
        for (Income income : incomeRepositoryPort.findAllByUserId(validUserId)) {
            if (income.isInMonth(targetMonth)) {
                totalIncome = totalIncome.add(income.amount());
            }
        }

        BigDecimal fixedSpent = ZERO_MONEY;
        BigDecimal regularSpent = ZERO_MONEY;
        BigDecimal microSpent = ZERO_MONEY;

        for (Expense expense : expenseRepositoryPort.findAllByUserId(validUserId)) {
            if (!expense.isInMonth(targetMonth)) {
                continue;
            }
            switch (expense.nature()) {
                case FIXED -> fixedSpent = fixedSpent.add(expense.amount());
                case REGULAR -> regularSpent = regularSpent.add(expense.amount());
                case MICRO -> microSpent = microSpent.add(expense.amount());
            }
        }

        BigDecimal variableSpent = regularSpent.add(microSpent);
        BigDecimal totalSpent = fixedSpent.add(variableSpent);
        BigDecimal microSharePercentage = calculatePercentage(microSpent, totalSpent);
        BigDecimal netCashFlow = totalIncome.subtract(totalSpent);
        Optional<BigDecimal> savingsRatePercentage = (totalIncome.compareTo(BigDecimal.ZERO) > 0)
                ? Optional.of(calculateSignedPercentage(netCashFlow, totalIncome))
                : Optional.empty();

        int totalDaysInMonth = targetMonth.lengthOfMonth();
        int elapsedDaysInMonth = calculateElapsedDays(targetMonth, totalDaysInMonth);
        BigDecimal expectedPacePercentage = calculatePercentage(
                BigDecimal.valueOf(elapsedDaysInMonth),
                BigDecimal.valueOf(totalDaysInMonth)
        );

        Optional<MonthlyBudget> budgetOptional = budgetRepositoryPort.findByUserIdAndMonth(validUserId, targetMonth);
        if (budgetOptional.isEmpty()) {
            return new MonthlySummary(
                    targetMonth, totalIncome, Optional.empty(), totalSpent, fixedSpent, regularSpent, microSpent,
                    variableSpent, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                    microSharePercentage, netCashFlow, savingsRatePercentage,
                    elapsedDaysInMonth, totalDaysInMonth, expectedPacePercentage, false, false
            );
        }

        BigDecimal limit = budgetOptional.get().limitAmount();
        BigDecimal remainingBalance = limit.subtract(totalSpent);
        BigDecimal budgetUsedPercentage = calculatePercentage(totalSpent, limit);
        boolean overBudget = totalSpent.compareTo(limit) > 0;

        BigDecimal discretionaryBudget = limit.subtract(fixedSpent);
        Optional<BigDecimal> discretionaryUsedPercentage;
        boolean paceWarningTriggered;

        if (discretionaryBudget.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal discretionaryPct = calculatePercentage(variableSpent, discretionaryBudget);
            discretionaryUsedPercentage = Optional.of(discretionaryPct);
            paceWarningTriggered = overBudget || discretionaryPct.compareTo(expectedPacePercentage) > 0;
        } else {
            discretionaryUsedPercentage = Optional.empty();
            paceWarningTriggered = overBudget || variableSpent.compareTo(BigDecimal.ZERO) > 0;
        }

        return new MonthlySummary(
                targetMonth, totalIncome, Optional.of(limit), totalSpent, fixedSpent, regularSpent, microSpent,
                variableSpent, Optional.of(remainingBalance), Optional.of(budgetUsedPercentage),
                Optional.of(discretionaryBudget), discretionaryUsedPercentage, microSharePercentage,
                netCashFlow, savingsRatePercentage, elapsedDaysInMonth, totalDaysInMonth,
                expectedPacePercentage, paceWarningTriggered, overBudget
        );
    }

    @Override
    public List<CategoryBreakdown> getCurrentMonthCategoryBreakdown(String userId) {
        return getCategoryBreakdown(userId, getCurrentMonth());
    }

    @Override
    public List<CategoryBreakdown> getCategoryBreakdown(String userId, YearMonth targetMonth) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(targetMonth, "Target month must not be null.");

        Map<ExpenseCategory, BigDecimal> totalsByCategory = new EnumMap<>(ExpenseCategory.class);
        Map<ExpenseCategory, Integer> countsByCategory = new EnumMap<>(ExpenseCategory.class);
        BigDecimal grandTotal = ZERO_MONEY;

        for (Expense expense : expenseRepositoryPort.findAllByUserId(validUserId)) {
            if (!expense.isInMonth(targetMonth)) {
                continue;
            }
            ExpenseCategory category = expense.category();
            BigDecimal currentTotal = totalsByCategory.getOrDefault(category, ZERO_MONEY);
            totalsByCategory.put(category, currentTotal.add(expense.amount()));
            countsByCategory.put(category, countsByCategory.getOrDefault(category, 0) + 1);
            grandTotal = grandTotal.add(expense.amount());
        }

        List<CategoryBreakdown> breakdowns = new ArrayList<>();
        for (Map.Entry<ExpenseCategory, BigDecimal> entry : totalsByCategory.entrySet()) {
            ExpenseCategory category = entry.getKey();
            BigDecimal categoryTotal = entry.getValue();
            int count = countsByCategory.get(category);
            BigDecimal share = calculatePercentage(categoryTotal, grandTotal);
            breakdowns.add(new CategoryBreakdown(category, categoryTotal, count, share));
        }

        breakdowns.sort(
                Comparator.comparing(CategoryBreakdown::totalSpent).reversed()
                        .thenComparing(item -> item.category().ordinal())
        );
        return List.copyOf(breakdowns);
    }

    @Override
    public List<Expense> getRecentExpenses(String userId, int limit) {
        String validUserId = UserAccount.requireValidUserId(userId);
        return sortMostRecent(expenseRepositoryPort.findAllByUserId(validUserId), limit);
    }

    @Override
    public List<Income> getRecentIncomes(String userId, int limit) {
        String validUserId = UserAccount.requireValidUserId(userId);
        return sortMostRecent(incomeRepositoryPort.findAllByUserId(validUserId), limit);
    }

    @Override
    public boolean deleteExpense(String userId, String rawExpenseId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        String normalizedId = normalizeRequiredId(rawExpenseId, "Expense ID");
        return expenseRepositoryPort.deleteByIdAndUserId(normalizedId, validUserId);
    }

    @Override
    public boolean deleteIncome(String userId, String rawIncomeId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        String normalizedId = normalizeRequiredId(rawIncomeId, "Income ID");
        return incomeRepositoryPort.deleteByIdAndUserId(normalizedId, validUserId);
    }

    private <T extends CashFlowEntry> List<T> sortMostRecent(List<T> entries, int limit) {
        if (limit <= 0) {
            throw new DomainValidationException("Limit must be greater than zero.");
        }
        List<T> copy = new ArrayList<>(entries);
        Collections.reverse(copy);
        copy.sort(
                Comparator.comparing(CashFlowEntry::date, Comparator.reverseOrder())
                        .thenComparing(CashFlowEntry::createdAt, Comparator.nullsLast(Comparator.reverseOrder()))
        );

        int resultSize = Math.min(limit, copy.size());
        return List.copyOf(copy.subList(0, resultSize));
    }

    private String normalizeRequiredId(String rawId, String fieldLabel) {
        if (rawId == null || rawId.trim().isEmpty()) {
            throw new DomainValidationException(fieldLabel + " must not be blank.");
        }
        String trimmed = rawId.trim();
        return trimmed.contains("-") ? trimmed.toLowerCase(Locale.ROOT) : trimmed.toUpperCase(Locale.ROOT);
    }

    private int calculateElapsedDays(YearMonth targetMonth, int totalDaysInMonth) {
        LocalDate today = getToday();
        YearMonth currentMonth = YearMonth.from(today);

        if (targetMonth.isBefore(currentMonth)) {
            return totalDaysInMonth;
        }
        if (targetMonth.isAfter(currentMonth)) {
            return 0;
        }
        return today.getDayOfMonth();
    }

    private BigDecimal calculatePercentage(BigDecimal part, BigDecimal whole) {
        if (whole.compareTo(BigDecimal.ZERO) <= 0) {
            return ZERO_MONEY;
        }
        return part.multiply(ONE_HUNDRED).divide(whole, MONETARY_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateSignedPercentage(BigDecimal signedPart, BigDecimal positiveWhole) {
        return signedPart.multiply(ONE_HUNDRED).divide(positiveWhole, MONETARY_SCALE, RoundingMode.HALF_UP);
    }
}
