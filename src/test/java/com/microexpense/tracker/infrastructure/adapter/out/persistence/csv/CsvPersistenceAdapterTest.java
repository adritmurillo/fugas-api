package com.microexpense.tracker.infrastructure.adapter.out.persistence.csv;

import com.microexpense.tracker.application.dto.LogExpenseCommand;
import com.microexpense.tracker.application.dto.LogIncomeCommand;
import com.microexpense.tracker.application.dto.MonthlySummary;
import com.microexpense.tracker.application.usecase.FinanceApplicationService;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.Money;
import com.microexpense.tracker.domain.model.MonthlyBudget;
import com.microexpense.tracker.domain.model.TransactionSource;
import com.microexpense.tracker.domain.model.UserAccount;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvPersistenceAdapterTest {

    private static final String USER = UserAccount.DEFAULT_LOCAL_USER_ID;

    @TempDir
    Path tempDir;

    @Test
    void autoCreatesDirectoryAndV3HeadersForExpensesIncomesAndBudgets() throws IOException {
        Path dataDir = tempDir.resolve("data");
        Path expensesFile = dataDir.resolve("expenses.csv");
        Path incomesFile = dataDir.resolve("incomes.csv");
        Path budgetsFile = dataDir.resolve("budgets.csv");

        new CsvExpensePersistenceAdapter(expensesFile);
        new CsvIncomePersistenceAdapter(incomesFile);
        new CsvBudgetPersistenceAdapter(budgetsFile);

        assertTrue(Files.isDirectory(dataDir));
        assertEquals("id,user_id,date,amount,currency,exchange_rate_to_pen,base_amount_pen,category,nature,description,source,external_hash",
                Files.readString(expensesFile, StandardCharsets.UTF_8).trim());
        assertEquals("id,user_id,date,amount,currency,exchange_rate_to_pen,base_amount_pen,category,description,source,external_hash",
                Files.readString(incomesFile, StandardCharsets.UTF_8).trim());
        assertEquals("user_id,year_month,limit_amount",
                Files.readString(budgetsFile, StandardCharsets.UTF_8).trim());
    }

    @Test
    void expenseRoundTripPreservesMultiCurrencyNatureSpecialCharsIdAndTenantIsolation() {
        CsvExpensePersistenceAdapter adapter = new CsvExpensePersistenceAdapter(tempDir.resolve("data/expenses.csv"));

        Expense usdBill = Expense.reconstitute(
                "ABCD1234",
                "user-a",
                LocalDate.of(2026, 12, 15),
                Money.of(new BigDecimal("12.99"), CurrencyCode.USD),
                new BigDecimal("3.75"),
                Money.pen(new BigDecimal("48.71")),
                ExpenseCategory.BILLS_SERVICES,
                ExpenseNature.FIXED,
                "Streaming, \"4K\" plan",
                TransactionSource.MANUAL,
                null
        );
        Expense otherUserExpense = Expense.create(
                "user-b",
                LocalDate.of(2026, 12, 14),
                Money.pen(new BigDecimal("9.50")),
                BigDecimal.ONE,
                ExpenseCategory.FOOD_SNACKS,
                ExpenseNature.MICRO,
                "Café, \"pan con chicharrón\""
        );

        adapter.save(usdBill);
        adapter.save(otherUserExpense);

        assertEquals(List.of(usdBill), adapter.findAllByUserId("user-a"));
        assertEquals(List.of(otherUserExpense), adapter.findAllByUserId("user-b"));
        assertFalse(adapter.deleteByIdAndUserId("ABCD1234", "user-b"), "User B cannot delete User A expense");
        assertTrue(adapter.deleteByIdAndUserId("ABCD1234", "user-a"));
    }

    @Test
    void readsLegacyV1ExpensesCsvWithoutLosingData() throws IOException {
        Path legacyFile = tempDir.resolve("legacy_expenses.csv");
        Files.writeString(legacyFile,
                "id,date,amount,category,is_micro_expense,description\n"
                        + "A1B2C3D4,2026-12-10,14.50,FOOD_SNACKS,true,\"Coffee, \"\"iced\"\"\"\n"
                        + "E5F67890,2026-12-11,200.00,BILLS_SERVICES,false,Internet\n",
                StandardCharsets.UTF_8);

        CsvExpensePersistenceAdapter adapter = new CsvExpensePersistenceAdapter(legacyFile);
        List<Expense> loaded = adapter.findAllByUserId(USER);

        assertEquals(2, loaded.size());
        assertEquals(ExpenseNature.MICRO, loaded.get(0).nature());
        assertEquals("Coffee, \"iced\"", loaded.get(0).description());
        assertEquals(ExpenseNature.REGULAR, loaded.get(1).nature());
    }

    @Test
    void incomeAdapterSupportsRoundTripAndTenantScopedDeletion() {
        CsvIncomePersistenceAdapter adapter = new CsvIncomePersistenceAdapter(tempDir.resolve("data/incomes.csv"));
        Income sale = Income.createPen(LocalDate.of(2026, 12, 15), new BigDecimal("540.00"), IncomeCategory.BUSINESS_SALES, "Minimarket");
        Income gig = Income.create(LocalDate.of(2026, 12, 16), Money.of(new BigDecimal("100.00"), CurrencyCode.USD), new BigDecimal("3.74"), IncomeCategory.FREELANCE, "Consulting");

        adapter.save(sale);
        adapter.save(gig);

        assertEquals(2, adapter.findAllByUserId(USER).size());
        assertFalse(adapter.deleteByIdAndUserId(sale.id(), "other-user"));
        assertTrue(adapter.deleteByIdAndUserId(sale.id(), USER));
        assertEquals(List.of(gig), adapter.findAllByUserId(USER));
    }

    @Test
    void budgetAdapterUpsertsPerUserChronologically() throws IOException {
        Path budgetsFile = tempDir.resolve("data/budgets.csv");
        CsvBudgetPersistenceAdapter adapter = new CsvBudgetPersistenceAdapter(budgetsFile);

        adapter.save(MonthlyBudget.pen("user-a", YearMonth.of(2026, 12), new BigDecimal("2000.00")));
        adapter.save(MonthlyBudget.pen("user-b", YearMonth.of(2026, 12), new BigDecimal("900.00")));
        adapter.save(MonthlyBudget.pen("user-a", YearMonth.of(2026, 12), new BigDecimal("1850.50")));

        assertEquals(new BigDecimal("1850.50"), adapter.findByUserIdAndMonth("user-a", YearMonth.of(2026, 12)).orElseThrow().limitAmount());
        assertEquals(new BigDecimal("900.00"), adapter.findByUserIdAndMonth("user-b", YearMonth.of(2026, 12)).orElseThrow().limitAmount());
    }

    @Test
    void corruptCsvFailsFastAndFullCashflowSurvivesRestart() throws IOException {
        Path corruptFile = tempDir.resolve("corrupt.csv");
        Files.writeString(corruptFile,
                "id,user_id,date,amount,currency,exchange_rate_to_pen,base_amount_pen,category,nature,description,source,external_hash\n"
                        + "A1B2C3D4,local-user,2026-12-15,10.00,USD,3.75,999.00,OTHER,MICRO,Tampered,MANUAL,\n",
                StandardCharsets.UTF_8);
        CsvExpensePersistenceAdapter corruptAdapter = new CsvExpensePersistenceAdapter(corruptFile);
        assertThrows(StorageException.class, () -> corruptAdapter.findAllByUserId(USER));

        Path expensesFile = tempDir.resolve("data/expenses.csv");
        Path incomesFile = tempDir.resolve("data/incomes.csv");
        Path budgetsFile = tempDir.resolve("data/budgets.csv");
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T15:00:00Z"), ZoneOffset.UTC);

        FinanceApplicationService sessionOne = new FinanceApplicationService(
                new CsvExpensePersistenceAdapter(expensesFile),
                new CsvIncomePersistenceAdapter(incomesFile),
                new CsvBudgetPersistenceAdapter(budgetsFile),
                clock
        );
        sessionOne.setCurrentMonthBudget(new BigDecimal("1000.00"));
        sessionOne.logIncome(LogIncomeCommand.inPen(LocalDate.of(2026, 12, 1), new BigDecimal("2000.00"), IncomeCategory.SALARY, "Payroll"));
        sessionOne.logExpense(new LogExpenseCommand(LocalDate.of(2026, 12, 15), new BigDecimal("100.00"), CurrencyCode.USD, new BigDecimal("3.75"), ExpenseCategory.ONLINE_SHOPPING, ExpenseNature.MICRO, "Gadget"));

        FinanceApplicationService sessionTwo = new FinanceApplicationService(
                new CsvExpensePersistenceAdapter(expensesFile),
                new CsvIncomePersistenceAdapter(incomesFile),
                new CsvBudgetPersistenceAdapter(budgetsFile),
                clock
        );
        MonthlySummary summary = sessionTwo.getCurrentMonthSummary();
        assertEquals(new BigDecimal("2000.00"), summary.totalIncome());
        assertEquals(new BigDecimal("375.00"), summary.totalSpent());
        assertEquals(new BigDecimal("1625.00"), summary.netCashFlow());
    }
}
