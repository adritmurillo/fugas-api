package com.microexpense.tracker.infrastructure.adapter.in.console;

import com.microexpense.tracker.application.usecase.FinanceApplicationService;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvBudgetPersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvExpensePersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvIncomePersistenceAdapter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleAppTest {

    @TempDir
    Path tempDir;

    @Test
    void handlesInvalidInputsLogsMultiCurrencyExpenseAndIncomeAndShowsCashflowSummary() {
        FinanceApplicationService service = new FinanceApplicationService(
                new CsvExpensePersistenceAdapter(tempDir.resolve("data/expenses.csv")),
                new CsvIncomePersistenceAdapter(tempDir.resolve("data/incomes.csv")),
                new CsvBudgetPersistenceAdapter(tempDir.resolve("data/budgets.csv")),
                Clock.fixed(Instant.parse("2026-12-02T12:00:00Z"), ZoneOffset.UTC)
        );

        String script = String.join("\n",
                "99",                   // invalid menu option
                "1",                    // set budget
                "abc",                  // invalid amount
                "1500",                 // S/ 1,500.00 budget
                "3",                    // log income
                "",                     // PEN default
                "2500",                 // S/ 2,500.00
                "2",                    // Business / Sales
                "",                     // today
                "Daily shop sales",
                "2",                    // log USD fixed bill
                "2",                    // USD
                "200",                  // $200.00
                "3.75",                 // rate -> S/ 750.00
                "4",                    // Bills / Services
                "1",                    // Fixed Bill
                "2026-02-30",           // invalid date
                "",                     // today
                "Store rent (USD)",
                "4",                    // view summary -> Fixed bill should NOT trigger pace warning!
                "5",                    // category breakdown
                "6",                    // list expenses
                "",                     // back without delete
                "7",                    // list incomes
                "",                     // back without delete
                "8"                     // exit
        ) + "\n";

        ByteArrayOutputStream outputBuffer = new ByteArrayOutputStream();
        ConsoleApp app = new ConsoleApp(
                service, service, service, service,
                new Scanner(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8),
                new PrintStream(outputBuffer, true, StandardCharsets.UTF_8)
        );
        app.start();

        String output = outputBuffer.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Invalid option"));
        assertTrue(output.contains("Invalid amount"));
        assertTrue(output.contains("Invalid date"));
        assertTrue(output.contains("S/ 2,500.00"));
        assertTrue(output.contains("S/ 750.00"));
        assertTrue(output.contains("S/ 1,750.00"));
        assertTrue(output.contains("70.00%"));
        assertTrue(output.contains("Discretionary spending pace is on track"));
        assertTrue(output.contains("Goodbye!"));
    }

    @Test
    void exitsCleanlyOnUnexpectedEof() {
        FinanceApplicationService service = new FinanceApplicationService(
                new CsvExpensePersistenceAdapter(tempDir.resolve("data/expenses.csv")),
                new CsvIncomePersistenceAdapter(tempDir.resolve("data/incomes.csv")),
                new CsvBudgetPersistenceAdapter(tempDir.resolve("data/budgets.csv")),
                Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC)
        );

        ByteArrayOutputStream outputBuffer = new ByteArrayOutputStream();
        ConsoleApp app = new ConsoleApp(
                service, service, service, service,
                new Scanner(new ByteArrayInputStream(new byte[0]), StandardCharsets.UTF_8),
                new PrintStream(outputBuffer, true, StandardCharsets.UTF_8)
        );
        app.start();

        assertTrue(outputBuffer.toString(StandardCharsets.UTF_8).contains("Exiting safely"));
    }
}
