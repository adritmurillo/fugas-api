package com.microexpense.tracker.infrastructure.config;

import com.microexpense.tracker.application.port.out.BudgetRepositoryPort;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.application.usecase.FinanceApplicationService;
import com.microexpense.tracker.infrastructure.adapter.in.console.ConsoleApp;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvBudgetPersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvExpensePersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvIncomePersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.StorageException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Scanner;

/**
 * Standalone CLI bootstrap allowing the console adapter to run without starting the HTTP server.
 */
public class ConsoleLauncher {

    public static void main(String[] args) {
        Path dataDirectory = Path.of("data");
        try {
            ExpenseRepositoryPort expensePort = new CsvExpensePersistenceAdapter(dataDirectory.resolve("expenses.csv"));
            IncomeRepositoryPort incomePort = new CsvIncomePersistenceAdapter(dataDirectory.resolve("incomes.csv"));
            BudgetRepositoryPort budgetPort = new CsvBudgetPersistenceAdapter(dataDirectory.resolve("budgets.csv"));
            FinanceApplicationService service = new FinanceApplicationService(
                    expensePort,
                    incomePort,
                    budgetPort,
                    Clock.systemDefaultZone()
            );

            try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
                ConsoleApp consoleApp = new ConsoleApp(service, service, service, service, scanner, System.out);
                consoleApp.start();
            }
        } catch (StorageException e) {
            System.err.println("Fatal storage error during console startup: " + e.getMessage());
            System.exit(1);
        }
    }
}
