package com.microexpense.tracker.infrastructure.adapter.in.console;

import com.microexpense.tracker.application.dto.CategoryBreakdown;
import com.microexpense.tracker.application.dto.LogExpenseCommand;
import com.microexpense.tracker.application.dto.LogIncomeCommand;
import com.microexpense.tracker.application.dto.MonthlySummary;
import com.microexpense.tracker.application.port.in.GetAnalyticsUseCase;
import com.microexpense.tracker.application.port.in.ManageBudgetUseCase;
import com.microexpense.tracker.application.port.in.ManageExpensesUseCase;
import com.microexpense.tracker.application.port.in.ManageIncomesUseCase;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.Money;
import com.microexpense.tracker.domain.model.MonthlyBudget;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.StorageException;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Scanner;

/**
 * Inbound console adapter interacting exclusively with inbound use-case ports.
 */
public class ConsoleApp {

    private static final String BASE_CURRENCY_PREFIX = "S/ ";
    private static final int DEFAULT_RECENT_LIMIT = 20;
    private static final int MAX_DESCRIPTION_LENGTH = 120;
    private static final int PROGRESS_BAR_WIDTH = 24;
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final ManageBudgetUseCase manageBudgetUseCase;
    private final ManageExpensesUseCase manageExpensesUseCase;
    private final ManageIncomesUseCase manageIncomesUseCase;
    private final GetAnalyticsUseCase getAnalyticsUseCase;
    private final Scanner input;
    private final PrintStream out;
    private final DecimalFormat moneyFormat;

    public ConsoleApp(
            ManageBudgetUseCase manageBudgetUseCase,
            ManageExpensesUseCase manageExpensesUseCase,
            ManageIncomesUseCase manageIncomesUseCase,
            GetAnalyticsUseCase getAnalyticsUseCase,
            Scanner input,
            PrintStream out
    ) {
        this.manageBudgetUseCase = Objects.requireNonNull(manageBudgetUseCase, "ManageBudgetUseCase must not be null.");
        this.manageExpensesUseCase = Objects.requireNonNull(manageExpensesUseCase, "ManageExpensesUseCase must not be null.");
        this.manageIncomesUseCase = Objects.requireNonNull(manageIncomesUseCase, "ManageIncomesUseCase must not be null.");
        this.getAnalyticsUseCase = Objects.requireNonNull(getAnalyticsUseCase, "GetAnalyticsUseCase must not be null.");
        this.input = Objects.requireNonNull(input, "Scanner must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");

        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.US);
        this.moneyFormat = new DecimalFormat("#,##0.00", symbols);
    }

    public void start() {
        out.println("============================================================");
        out.println("      MICRO-EXPENSE (\"SMALL LEAKS\") & CASHFLOW TRACKER     ");
        out.println("============================================================");

        boolean running = true;
        while (running) {
            printMenu();
            Optional<String> choiceOpt = readLine("Select an option (1-8): ");
            if (choiceOpt.isEmpty()) {
                out.println("\nInput stream closed. Exiting safely.");
                break;
            }

            String choice = choiceOpt.get().trim();
            try {
                switch (choice) {
                    case "1" -> handleSetMonthlyBudget();
                    case "2" -> handleLogExpense();
                    case "3" -> handleLogIncome();
                    case "4" -> handleViewMonthlySummary();
                    case "5" -> handleViewCategoryBreakdown();
                    case "6" -> handleListAndDeleteRecentExpenses();
                    case "7" -> handleListAndDeleteRecentIncomes();
                    case "8" -> {
                        out.println("\nGoodbye! Keep an eye on those small leaks.");
                        running = false;
                    }
                    default -> out.println("Invalid option. Please enter a number from 1 to 8.");
                }
            } catch (StorageException e) {
                out.println("\n[STORAGE ERROR] " + e.getMessage());
            } catch (IllegalArgumentException e) {
                out.println("\n[VALIDATION ERROR] " + e.getMessage());
            }
        }
    }

    private void printMenu() {
        out.println();
        out.println("------------------------------------------------------------");
        out.println(" Current Month: " + getAnalyticsUseCase.getCurrentMonth()
                + "  |  Today: " + getAnalyticsUseCase.getToday());
        out.println("------------------------------------------------------------");
        out.println("  1. Set / Update Monthly Budget (PEN)");
        out.println("  2. Log an Expense (Fixed / Regular / Micro)");
        out.println("  3. Log an Income (Salary / Business / Freelance)");
        out.println("  4. View Current Month Summary & Cashflow");
        out.println("  5. View Category Breakdown");
        out.println("  6. List & Delete Recent Expenses");
        out.println("  7. List & Delete Recent Incomes");
        out.println("  8. Exit");
        out.println("------------------------------------------------------------");
    }

    private void handleSetMonthlyBudget() {
        out.println("\n--- Set Monthly Budget (" + getAnalyticsUseCase.getCurrentMonth() + ") ---");
        Optional<MonthlyBudget> existing = manageBudgetUseCase.getCurrentMonthBudget();
        existing.ifPresent(budget ->
                out.println("Current budget limit: " + formatPen(budget.limitAmount()))
        );

        Optional<BigDecimal> amountOpt = promptPositiveAmount("Enter new monthly budget limit (" + BASE_CURRENCY_PREFIX + "): ");
        if (amountOpt.isEmpty()) {
            return;
        }

        MonthlyBudget saved = manageBudgetUseCase.setCurrentMonthBudget(amountOpt.get());
        out.println("Monthly budget for " + saved.yearMonth()
                + " saved: " + formatPen(saved.limitAmount()));
    }

    private void handleLogExpense() {
        out.println("\n--- Log a New Expense ---");

        Optional<CurrencyCode> currencyOpt = promptCurrency();
        if (currencyOpt.isEmpty()) {
            return;
        }
        CurrencyCode currency = currencyOpt.get();

        Optional<BigDecimal> amountOpt = promptPositiveAmount("Amount (" + currency.getSymbol() + "): ");
        if (amountOpt.isEmpty()) {
            return;
        }

        Optional<BigDecimal> rateOpt = promptExchangeRateIfNeeded(currency);
        if (rateOpt.isEmpty()) {
            return;
        }

        Optional<ExpenseCategory> categoryOpt = promptExpenseCategory();
        if (categoryOpt.isEmpty()) {
            return;
        }

        Optional<ExpenseNature> natureOpt = promptExpenseNature();
        if (natureOpt.isEmpty()) {
            return;
        }

        Optional<LocalDate> dateOpt = promptDateWithDefault(getAnalyticsUseCase.getToday());
        if (dateOpt.isEmpty()) {
            return;
        }

        Optional<String> descriptionOpt = promptDescription();
        if (descriptionOpt.isEmpty()) {
            return;
        }

        Expense saved = manageExpensesUseCase.logExpense(new LogExpenseCommand(
                dateOpt.get(),
                amountOpt.get(),
                currency,
                rateOpt.get(),
                categoryOpt.get(),
                natureOpt.get(),
                descriptionOpt.get()
        ));

        out.println("\nExpense logged successfully!");
        out.printf("  ID: %s | Date: %s | Amount: %s | Category: %s | Nature: %s%n",
                saved.id(),
                saved.date(),
                formatTransactionMoney(saved.originalAmount(), saved.baseAmountPen()),
                saved.category().getDisplayName(),
                saved.nature().getDisplayName());
    }

    private void handleLogIncome() {
        out.println("\n--- Log an Income Inflow ---");

        Optional<CurrencyCode> currencyOpt = promptCurrency();
        if (currencyOpt.isEmpty()) {
            return;
        }
        CurrencyCode currency = currencyOpt.get();

        Optional<BigDecimal> amountOpt = promptPositiveAmount("Amount (" + currency.getSymbol() + "): ");
        if (amountOpt.isEmpty()) {
            return;
        }

        Optional<BigDecimal> rateOpt = promptExchangeRateIfNeeded(currency);
        if (rateOpt.isEmpty()) {
            return;
        }

        Optional<IncomeCategory> categoryOpt = promptIncomeCategory();
        if (categoryOpt.isEmpty()) {
            return;
        }

        Optional<LocalDate> dateOpt = promptDateWithDefault(getAnalyticsUseCase.getToday());
        if (dateOpt.isEmpty()) {
            return;
        }

        Optional<String> descriptionOpt = promptDescription();
        if (descriptionOpt.isEmpty()) {
            return;
        }

        Income saved = manageIncomesUseCase.logIncome(new LogIncomeCommand(
                dateOpt.get(),
                amountOpt.get(),
                currency,
                rateOpt.get(),
                categoryOpt.get(),
                descriptionOpt.get()
        ));

        out.println("\nIncome logged successfully!");
        out.printf("  ID: %s | Date: %s | Amount: %s | Category: %s%n",
                saved.id(),
                saved.date(),
                formatTransactionMoney(saved.originalAmount(), saved.baseAmountPen()),
                saved.category().getDisplayName());
    }

    private void handleViewMonthlySummary() {
        MonthlySummary summary = getAnalyticsUseCase.getCurrentMonthSummary();

        out.println("\n============================================================");
        out.println("        MONTHLY SUMMARY & CASHFLOW (" + summary.month() + ")");
        out.println("============================================================");
        out.printf("  %-28s %s%n", "Total Income:", formatPen(summary.totalIncome()));
        out.printf("  %-28s %s%n", "Total Spent:", formatPen(summary.totalSpent()));
        out.printf("  %-28s %s%n", "Net Cashflow (Saved):", formatPen(summary.netCashFlow()));
        if (summary.savingsRatePercentage().isPresent()) {
            out.printf("  %-28s %s%%%n", "Savings Rate:", summary.savingsRatePercentage().get().toPlainString());
        } else {
            out.printf("  %-28s %s%n", "Savings Rate:", "N/A (no income logged yet)");
        }

        out.println("------------------------------------------------------------");
        if (summary.hasBudgetConfigured()) {
            BigDecimal budget = summary.budgetLimit().orElseThrow();
            BigDecimal remaining = summary.remainingBalance().orElseThrow();
            BigDecimal usedPct = summary.budgetUsedPercentage().orElseThrow();

            out.printf("  %-28s %s%n", "Monthly Budget:", formatPen(budget));
            out.printf("  %-28s %s%n", "Remaining Balance:", formatPen(remaining));
            out.printf("  %-28s %s%%  %s%n",
                    "Total Budget Used:",
                    usedPct.toPlainString(),
                    renderProgressBar(usedPct));

            BigDecimal discBudget = summary.discretionaryBudget().orElseThrow();
            out.printf("  %-28s %s%n", "Discretionary Budget:", formatPen(discBudget));
            if (summary.discretionaryUsedPercentage().isPresent()) {
                BigDecimal discPct = summary.discretionaryUsedPercentage().get();
                out.printf("  %-28s %s%%  %s%n",
                        "Discretionary Pace Used:",
                        discPct.toPlainString(),
                        renderProgressBar(discPct));
            } else {
                out.printf("  %-28s %s%n", "Discretionary Pace Used:", "Exhausted by fixed bills");
            }
        } else {
            out.printf("  %-28s %s%n", "Monthly Budget:", "Not set (use option 1)");
        }

        out.println("------------------------------------------------------------");
        out.printf("  %-28s %s%n", "Fixed Bills:", formatPen(summary.fixedSpent()));
        out.printf("  %-28s %s%n", "Regular Variable Expenses:", formatPen(summary.regularSpent()));
        out.printf("  %-28s %s (%s%% of total spend)%n",
                "Micro-Expenses (Leaks):",
                formatPen(summary.microSpent()),
                summary.microExpenseSharePercentage().toPlainString());
        out.println("------------------------------------------------------------");
        out.printf("  %-28s Day %d of %d (%s%% of month elapsed)%n",
                "Expected Pace:",
                summary.elapsedDaysInMonth(),
                summary.totalDaysInMonth(),
                summary.expectedPacePercentage().toPlainString());

        if (summary.overBudget()) {
            out.println();
            out.println("  [!!!] OVER BUDGET ALERT: You have exceeded your monthly limit!");
            out.println("        Total used (" + summary.budgetUsedPercentage().orElseThrow()
                    + "%) vs. expected pace (" + summary.expectedPacePercentage() + "%).");
        } else if (summary.paceWarningTriggered()) {
            out.println();
            out.println("  [!] PACE WARNING: Your variable spending is outpacing the month!");
            summary.discretionaryUsedPercentage().ifPresent(discPct ->
                    out.println("      Discretionary used (" + discPct
                            + "%) exceeds expected pace (" + summary.expectedPacePercentage() + "%).")
            );
        } else if (summary.hasBudgetConfigured()) {
            out.println();
            out.println("  [OK] Discretionary spending pace is on track for this point in the month.");
        }
        out.println("============================================================");
    }

    private void handleViewCategoryBreakdown() {
        List<CategoryBreakdown> breakdowns = getAnalyticsUseCase.getCurrentMonthCategoryBreakdown();

        out.println("\n============================================================");
        out.println("        CATEGORY BREAKDOWN (" + getAnalyticsUseCase.getCurrentMonth() + ")");
        out.println("============================================================");

        if (breakdowns.isEmpty()) {
            out.println("  No expenses recorded for " + getAnalyticsUseCase.getCurrentMonth() + " yet.");
            out.println("============================================================");
            return;
        }

        out.printf("  %-20s %14s %8s %9s%n", "Category", "Total Spent", "Count", "Share");
        out.println("  --------------------------------------------------------");
        for (CategoryBreakdown item : breakdowns) {
            out.printf("  %-20s %14s %8d %8s%%%n",
                    item.category().getDisplayName(),
                    formatPen(item.totalSpent()),
                    item.transactionCount(),
                    item.percentageOfTotalSpent().toPlainString());
        }
        out.println("============================================================");
    }

    private void handleListAndDeleteRecentExpenses() {
        List<Expense> recent = manageExpensesUseCase.getRecentExpenses(DEFAULT_RECENT_LIMIT);

        out.println("\n==========================================================================================");
        out.println("                           RECENT EXPENSES (UP TO " + DEFAULT_RECENT_LIMIT + ")");
        out.println("==========================================================================================");

        if (recent.isEmpty()) {
            out.println("  No expenses logged yet.");
            out.println("==========================================================================================");
            return;
        }

        out.printf("  %-8s  %-10s  %12s  %-16s  %-13s  %s%n",
                "ID", "Date", "Amount (PEN)", "Category", "Nature", "Note");
        out.println("  --------------------------------------------------------------------------------------");
        for (Expense expense : recent) {
            String note = expense.description().isEmpty() ? "-" : expense.description();
            if (expense.originalAmount().currency() != CurrencyCode.PEN) {
                note = "[" + expense.originalAmount().currency().getSymbol() + " "
                        + expense.originalAmount().amount().toPlainString() + "] " + note;
            }
            out.printf("  %-8s  %-10s  %12s  %-16s  %-13s  %s%n",
                    expense.id(),
                    expense.date(),
                    formatPen(expense.amount()),
                    truncate(expense.category().getDisplayName(), 16),
                    truncate(expense.nature().getDisplayName(), 13),
                    truncate(note, 26));
        }
        out.println("==========================================================================================");

        Optional<String> idToDeleteOpt = readLine("Enter Expense ID to delete (or press Enter to go back): ");
        if (idToDeleteOpt.isEmpty()) {
            return;
        }

        String rawId = idToDeleteOpt.get().trim();
        if (rawId.isEmpty()) {
            return;
        }

        boolean deleted = manageExpensesUseCase.deleteExpense(rawId);
        if (deleted) {
            out.println("Expense [" + rawId.toUpperCase(Locale.ROOT) + "] deleted successfully.");
        } else {
            out.println("No expense found with ID [" + rawId.toUpperCase(Locale.ROOT) + "].");
        }
    }

    private void handleListAndDeleteRecentIncomes() {
        List<Income> recent = manageIncomesUseCase.getRecentIncomes(DEFAULT_RECENT_LIMIT);

        out.println("\n================================================================================");
        out.println("                       RECENT INCOMES (UP TO " + DEFAULT_RECENT_LIMIT + ")");
        out.println("================================================================================");

        if (recent.isEmpty()) {
            out.println("  No incomes logged yet.");
            out.println("================================================================================");
            return;
        }

        out.printf("  %-8s  %-10s  %12s  %-20s  %s%n",
                "ID", "Date", "Amount (PEN)", "Category", "Note");
        out.println("  ----------------------------------------------------------------------------");
        for (Income income : recent) {
            out.printf("  %-8s  %-10s  %12s  %-20s  %s%n",
                    income.id(),
                    income.date(),
                    formatPen(income.amount()),
                    truncate(income.category().getDisplayName(), 20),
                    truncate(income.description().isEmpty() ? "-" : income.description(), 24));
        }
        out.println("================================================================================");

        Optional<String> idToDeleteOpt = readLine("Enter Income ID to delete (or press Enter to go back): ");
        if (idToDeleteOpt.isEmpty()) {
            return;
        }

        String rawId = idToDeleteOpt.get().trim();
        if (rawId.isEmpty()) {
            return;
        }

        boolean deleted = manageIncomesUseCase.deleteIncome(rawId);
        if (deleted) {
            out.println("Income [" + rawId.toUpperCase(Locale.ROOT) + "] deleted successfully.");
        } else {
            out.println("No income found with ID [" + rawId.toUpperCase(Locale.ROOT) + "].");
        }
    }

    private Optional<CurrencyCode> promptCurrency() {
        out.println("Currency:");
        CurrencyCode[] currencies = CurrencyCode.values();
        for (int i = 0; i < currencies.length; i++) {
            out.printf("  %d. %s (%s)%n", i + 1, currencies[i].name(), currencies[i].getSymbol());
        }
        while (true) {
            Optional<String> lineOpt = readLine("Currency (1-" + currencies.length + ", press Enter for PEN): ");
            if (lineOpt.isEmpty()) {
                return Optional.empty();
            }
            String raw = lineOpt.get().trim();
            if (raw.isEmpty()) {
                return Optional.of(CurrencyCode.PEN);
            }
            try {
                return Optional.of(CurrencyCode.fromChoice(Integer.parseInt(raw)));
            } catch (IllegalArgumentException e) {
                out.println("Invalid currency choice. Enter 1 for PEN or 2 for USD.");
            }
        }
    }

    private Optional<BigDecimal> promptExchangeRateIfNeeded(CurrencyCode currency) {
        if (currency == CurrencyCode.PEN) {
            return Optional.of(BigDecimal.ONE);
        }
        while (true) {
            Optional<String> lineOpt = readLine("Exchange rate to PEN (e.g., 3.75): ");
            if (lineOpt.isEmpty()) {
                return Optional.empty();
            }
            String raw = lineOpt.get().trim();
            if (!raw.matches("\\d+(\\.\\d+)?")) {
                out.println("Invalid exchange rate. Enter a positive number with up to 4 decimals (e.g., 3.75).");
                continue;
            }
            BigDecimal rate = new BigDecimal(raw);
            if (rate.compareTo(BigDecimal.ZERO) <= 0 || rate.stripTrailingZeros().scale() > 4) {
                out.println("Exchange rate must be greater than zero with at most 4 decimal places.");
                continue;
            }
            return Optional.of(rate);
        }
    }

    private Optional<BigDecimal> promptPositiveAmount(String prompt) {
        while (true) {
            Optional<String> lineOpt = readLine(prompt);
            if (lineOpt.isEmpty()) {
                return Optional.empty();
            }

            String raw = lineOpt.get().trim();
            if (!raw.matches("\\d+(\\.\\d+)?")) {
                out.println("Invalid amount. Enter a positive number using '.' for decimals (e.g., 15.50).");
                continue;
            }

            BigDecimal amount = new BigDecimal(raw);
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                out.println("Amount must be greater than zero.");
                continue;
            }
            if (amount.stripTrailingZeros().scale() > 2) {
                out.println("Amount cannot have more than 2 decimal places (e.g., 15.50).");
                continue;
            }
            return Optional.of(amount.setScale(2, RoundingMode.HALF_UP));
        }
    }

    private Optional<ExpenseCategory> promptExpenseCategory() {
        out.println("Select Expense Category:");
        ExpenseCategory[] categories = ExpenseCategory.values();
        for (int i = 0; i < categories.length; i++) {
            out.printf("  %d. %s%n", i + 1, categories[i].getDisplayName());
        }

        while (true) {
            Optional<String> lineOpt = readLine("Category (1-" + categories.length + "): ");
            if (lineOpt.isEmpty()) {
                return Optional.empty();
            }
            try {
                return Optional.of(ExpenseCategory.fromChoice(Integer.parseInt(lineOpt.get().trim())));
            } catch (IllegalArgumentException e) {
                out.println("Invalid choice. Please enter a number between 1 and " + categories.length + ".");
            }
        }
    }

    private Optional<ExpenseNature> promptExpenseNature() {
        out.println("Select Expense Type:");
        ExpenseNature[] natures = ExpenseNature.values();
        for (int i = 0; i < natures.length; i++) {
            out.printf("  %d. %s%n", i + 1, natures[i].getDisplayName());
        }

        while (true) {
            Optional<String> lineOpt = readLine("Type (1-" + natures.length + "): ");
            if (lineOpt.isEmpty()) {
                return Optional.empty();
            }
            try {
                return Optional.of(ExpenseNature.fromChoice(Integer.parseInt(lineOpt.get().trim())));
            } catch (IllegalArgumentException e) {
                out.println("Invalid choice. Enter 1 (Fixed Bill), 2 (Regular), or 3 (Micro-Expense).");
            }
        }
    }

    private Optional<IncomeCategory> promptIncomeCategory() {
        out.println("Select Income Category:");
        IncomeCategory[] categories = IncomeCategory.values();
        for (int i = 0; i < categories.length; i++) {
            out.printf("  %d. %s%n", i + 1, categories[i].getDisplayName());
        }

        while (true) {
            Optional<String> lineOpt = readLine("Category (1-" + categories.length + "): ");
            if (lineOpt.isEmpty()) {
                return Optional.empty();
            }
            try {
                return Optional.of(IncomeCategory.fromChoice(Integer.parseInt(lineOpt.get().trim())));
            } catch (IllegalArgumentException e) {
                out.println("Invalid choice. Please enter a number between 1 and " + categories.length + ".");
            }
        }
    }

    private Optional<LocalDate> promptDateWithDefault(LocalDate defaultDate) {
        while (true) {
            Optional<String> lineOpt = readLine("Date YYYY-MM-DD (press Enter for " + defaultDate + "): ");
            if (lineOpt.isEmpty()) {
                return Optional.empty();
            }

            String raw = lineOpt.get().trim();
            if (raw.isEmpty()) {
                return Optional.of(defaultDate);
            }

            try {
                return Optional.of(LocalDate.parse(raw));
            } catch (DateTimeParseException e) {
                out.println("Invalid date. Please use YYYY-MM-DD format (e.g., " + defaultDate + ").");
            }
        }
    }

    private Optional<String> promptDescription() {
        while (true) {
            Optional<String> lineOpt = readLine("Short note (optional, max " + MAX_DESCRIPTION_LENGTH + " chars): ");
            if (lineOpt.isEmpty()) {
                return Optional.empty();
            }

            String note = lineOpt.get().trim();
            if (note.length() > MAX_DESCRIPTION_LENGTH) {
                out.println("Note is too long (" + note.length() + " chars). Maximum allowed is "
                        + MAX_DESCRIPTION_LENGTH + ".");
                continue;
            }
            return Optional.of(note);
        }
    }

    private Optional<String> readLine(String prompt) {
        out.print(prompt);
        out.flush();
        if (!input.hasNextLine()) {
            return Optional.empty();
        }
        return Optional.of(input.nextLine());
    }

    private String formatPen(BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            return "-" + BASE_CURRENCY_PREFIX + moneyFormat.format(amount.abs());
        }
        return BASE_CURRENCY_PREFIX + moneyFormat.format(amount);
    }

    private String formatTransactionMoney(Money original, Money basePen) {
        if (original.currency() == CurrencyCode.PEN) {
            return formatPen(basePen.amount());
        }
        return original.currency().getSymbol() + " " + moneyFormat.format(original.amount())
                + " -> " + formatPen(basePen.amount());
    }

    private String renderProgressBar(BigDecimal percentage) {
        BigDecimal clamped = percentage.max(BigDecimal.ZERO).min(ONE_HUNDRED);
        int filled = clamped
                .multiply(BigDecimal.valueOf(PROGRESS_BAR_WIDTH))
                .divide(ONE_HUNDRED, 0, RoundingMode.HALF_UP)
                .intValue();
        int empty = PROGRESS_BAR_WIDTH - filled;
        return "[" + "#".repeat(filled) + "-".repeat(empty) + "]";
    }

    private String truncate(String text, int maxWidth) {
        if (text.length() <= maxWidth) {
            return text;
        }
        return text.substring(0, maxWidth - 3) + "...";
    }
}
