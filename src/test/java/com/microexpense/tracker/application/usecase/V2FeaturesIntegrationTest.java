package com.microexpense.tracker.application.usecase;

import com.microexpense.tracker.application.dto.CreateSavingsGoalCommand;
import com.microexpense.tracker.application.dto.LogExpenseCommand;
import com.microexpense.tracker.application.dto.SavingsGoalProgress;
import com.microexpense.tracker.application.dto.StatementImportResult;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.SavingsGoal;
import com.microexpense.tracker.domain.model.TransactionSource;
import com.microexpense.tracker.domain.service.SubscriptionDetector;
import com.microexpense.tracker.domain.service.TransactionClassifier;
import com.microexpense.tracker.infrastructure.adapter.out.export.ExcelSafeCsvExporterAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.importer.CsvStatementParserAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvBudgetPersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvExpensePersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvIncomePersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvSavingsGoalPersistenceAdapter;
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

class V2FeaturesIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void savingsGoalLifecyclePreventsOverWithdrawalAndEstimatesMicroExpenseImpact() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC);
        CsvExpensePersistenceAdapter expenseAdapter = new CsvExpensePersistenceAdapter(tempDir.resolve("data/expenses.csv"));
        CsvIncomePersistenceAdapter incomeAdapter = new CsvIncomePersistenceAdapter(tempDir.resolve("data/incomes.csv"));
        CsvBudgetPersistenceAdapter budgetAdapter = new CsvBudgetPersistenceAdapter(tempDir.resolve("data/budgets.csv"));
        CsvSavingsGoalPersistenceAdapter goalAdapter = new CsvSavingsGoalPersistenceAdapter(tempDir.resolve("data/savings_goals.csv"));

        FinanceApplicationService financeService = new FinanceApplicationService(expenseAdapter, incomeAdapter, budgetAdapter, clock);
        SavingsGoalApplicationService goalService = new SavingsGoalApplicationService(goalAdapter, financeService);

        // Log S/ 200.00 in micro-expenses this month
        financeService.logExpense(LogExpenseCommand.inPen(
                LocalDate.of(2026, 12, 10), new BigDecimal("200.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.MICRO, "Coffee & snacks"
        ));

        SavingsGoal laptop = goalService.createGoal(new CreateSavingsGoalCommand(
                "Emergency Fund", new BigDecimal("1000.00"), LocalDate.of(2027, 6, 30)
        ));
        SavingsGoal funded = goalService.contributeToGoal(laptop.id(), new BigDecimal("350.00"));
        assertEquals(new BigDecimal("350.00"), funded.savedAmount().amount());

        // Over-withdrawal must fail-fast
        assertThrows(DomainValidationException.class,
                () -> goalService.withdrawFromGoal(laptop.id(), new BigDecimal("400.00")));

        SavingsGoal afterWithdraw = goalService.withdrawFromGoal(laptop.id(), new BigDecimal("50.00"));
        assertEquals(new BigDecimal("300.00"), afterWithdraw.savedAmount().amount());

        // Remaining is S/ 700.00; dividing by S/ 200.00 micro-expenses = 3.5 -> ceil = 4 months
        List<SavingsGoalProgress> progressList = goalService.listGoalsWithImpact();
        assertEquals(1, progressList.size());
        assertEquals(new BigDecimal("30.00"), progressList.get(0).progressPercentage());
        assertEquals(4, progressList.get(0).estimatedMonthsIfRedirectingMicroExpenses().orElseThrow());
        assertFalse(progressList.get(0).completed());

        assertTrue(goalService.deleteGoal(laptop.id()));
        assertTrue(goalService.listGoalsWithImpact().isEmpty());
    }

    @Test
    void yapeStatementImportIsIdempotentPreservesSameDayIdenticalRidesAndClassifiesMerchants() {
        CsvExpensePersistenceAdapter expenseAdapter = new CsvExpensePersistenceAdapter(tempDir.resolve("data/expenses.csv"));
        CsvIncomePersistenceAdapter incomeAdapter = new CsvIncomePersistenceAdapter(tempDir.resolve("data/incomes.csv"));

        StatementImportApplicationService importService = new StatementImportApplicationService(
                new CsvStatementParserAdapter(),
                expenseAdapter,
                incomeAdapter,
                new TransactionClassifier()
        );

        String yapeStatementCsv = """
                Fecha,Tipo,Monto,Descripcion,Nro Operacion
                15/12/2026,Yapeaste,S/ 12.50,Tambo Miraflores,OP-1001
                15/12/2026,Yapeaste,S/ 44.90,NETFLIX.COM *8821,OP-1002
                15/12/2026,Yapeaste,S/ 3.50,Metropolitano pasaje,
                15/12/2026,Yapeaste,S/ 3.50,Metropolitano pasaje,
                15/12/2026,Te yapearon,S/ 280.00,Venta POS minimarket,OP-2001
                """;

        StatementImportResult firstImport = importService.importCsvStatement(yapeStatementCsv, TransactionSource.YAPE_IMPORT);
        assertEquals(5, firstImport.totalRowsProcessed());
        assertEquals(4, firstImport.expensesImported(), "Both identical S/ 3.50 bus rides must be imported");
        assertEquals(1, firstImport.incomesImported());
        assertEquals(0, firstImport.duplicatesSkipped());

        // Verify smart classification
        List<Expense> expenses = expenseAdapter.findAllByUserId(com.microexpense.tracker.domain.model.UserAccount.DEFAULT_LOCAL_USER_ID);
        Expense tambo = expenses.stream().filter(e -> e.description().contains("Tambo")).findFirst().orElseThrow();
        assertEquals(ExpenseCategory.FOOD_SNACKS, tambo.category());
        assertEquals(ExpenseNature.MICRO, tambo.nature());

        Expense netflix = expenses.stream().filter(e -> e.description().contains("NETFLIX")).findFirst().orElseThrow();
        assertEquals(ExpenseCategory.BILLS_SERVICES, netflix.category());
        assertEquals(ExpenseNature.FIXED, netflix.nature());

        Income sale = incomeAdapter.findAllByUserId(com.microexpense.tracker.domain.model.UserAccount.DEFAULT_LOCAL_USER_ID).get(0);
        assertEquals(IncomeCategory.BUSINESS_SALES, sale.category());

        // Re-importing the exact same statement must skip ALL 5 rows cleanly!
        StatementImportResult replayImport = importService.importCsvStatement(yapeStatementCsv, TransactionSource.YAPE_IMPORT);
        assertEquals(5, replayImport.totalRowsProcessed());
        assertEquals(0, replayImport.expensesImported());
        assertEquals(0, replayImport.incomesImported());
        assertEquals(5, replayImport.duplicatesSkipped());
        assertEquals(4, expenseAdapter.findAllByUserId(com.microexpense.tracker.domain.model.UserAccount.DEFAULT_LOCAL_USER_ID).size());
        assertEquals(1, incomeAdapter.findAllByUserId(com.microexpense.tracker.domain.model.UserAccount.DEFAULT_LOCAL_USER_ID).size());
    }

    @Test
    void malformedStatementBatchFailsAllOrNothingWithoutPartialWrites() {
        CsvExpensePersistenceAdapter expenseAdapter = new CsvExpensePersistenceAdapter(tempDir.resolve("data/expenses.csv"));
        CsvIncomePersistenceAdapter incomeAdapter = new CsvIncomePersistenceAdapter(tempDir.resolve("data/incomes.csv"));

        StatementImportApplicationService importService = new StatementImportApplicationService(
                new CsvStatementParserAdapter(),
                expenseAdapter,
                incomeAdapter,
                new TransactionClassifier()
        );

        String brokenCsv = """
                Fecha,Tipo,Monto,Descripcion
                15/12/2026,Yapeaste,S/ 10.00,Valid row
                99/99/2026,Yapeaste,NOT_A_NUMBER,Broken row
                """;

        assertThrows(DomainValidationException.class,
                () -> importService.importCsvStatement(brokenCsv, TransactionSource.BANK_IMPORT));
        assertTrue(expenseAdapter.findAllByUserId(com.microexpense.tracker.domain.model.UserAccount.DEFAULT_LOCAL_USER_ID).isEmpty(), "All-or-nothing batch validation must prevent partial imports");
    }

    @Test
    void excelReportExportAddsUtf8BomAndNeutralizesFormulaInjection() throws IOException {
        Clock clock = Clock.fixed(Instant.parse("2026-12-16T12:00:00Z"), ZoneOffset.UTC);
        CsvExpensePersistenceAdapter expenseAdapter = new CsvExpensePersistenceAdapter(tempDir.resolve("data/expenses.csv"));
        CsvIncomePersistenceAdapter incomeAdapter = new CsvIncomePersistenceAdapter(tempDir.resolve("data/incomes.csv"));
        CsvBudgetPersistenceAdapter budgetAdapter = new CsvBudgetPersistenceAdapter(tempDir.resolve("data/budgets.csv"));

        FinanceApplicationService financeService = new FinanceApplicationService(expenseAdapter, incomeAdapter, budgetAdapter, clock);
        financeService.setCurrentMonthBudget(new BigDecimal("1500.00"));
        financeService.logExpense(LogExpenseCommand.inPen(
                LocalDate.of(2026, 12, 15),
                new BigDecimal("19.90"),
                ExpenseCategory.FOOD_SNACKS,
                ExpenseNature.MICRO,
                "=HYPERLINK(\"http://evil.example\",\"Click\")"
        ));
        financeService.logExpense(LogExpenseCommand.inPen(
                LocalDate.of(2026, 12, 16),
                new BigDecimal("12.00"),
                ExpenseCategory.OTHER,
                ExpenseNature.MICRO,
                "+51 999 888 777 Café"
        ));

        ReportExportApplicationService exportService = new ReportExportApplicationService(
                financeService,
                expenseAdapter,
                incomeAdapter,
                new ExcelSafeCsvExporterAdapter()
        );

        Path outputFile = tempDir.resolve("exports/report-2026-12.csv");
        exportService.exportMonthlyReportToFile(YearMonth.of(2026, 12), outputFile);

        String exportedText = Files.readString(outputFile, StandardCharsets.UTF_8);
        assertTrue(exportedText.startsWith("\uFEFF"), "Must start with UTF-8 BOM for Excel");
        assertTrue(exportedText.contains("\"'=HYPERLINK("), "Leading '=' formula must be neutralized with single quote");
        assertTrue(exportedText.contains("'+51 999 888 777 Café"), "Leading '+' must be neutralized and accents preserved");
        assertTrue(exportedText.contains(",19.90,"), "Numeric cells must remain numeric for Excel SUM()");

        // Also check SubscriptionDetectionApplicationService end-to-end
        SubscriptionDetectionApplicationService subService = new SubscriptionDetectionApplicationService(
                expenseAdapter, new SubscriptionDetector(), clock
        );
        assertTrue(subService.detectActiveSubscriptions().isEmpty());
    }
}
