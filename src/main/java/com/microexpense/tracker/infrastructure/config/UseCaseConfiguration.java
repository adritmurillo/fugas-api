package com.microexpense.tracker.infrastructure.config;

import com.microexpense.tracker.application.port.in.GetAnalyticsUseCase;
import com.microexpense.tracker.application.port.out.BudgetRepositoryPort;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.application.port.out.MerchantRuleRepositoryPort;
import com.microexpense.tracker.application.port.out.PasswordHasherPort;
import com.microexpense.tracker.application.port.out.PendingTransactionRepositoryPort;
import com.microexpense.tracker.application.port.out.ReportExporterPort;
import com.microexpense.tracker.application.port.out.SavingsGoalRepositoryPort;
import com.microexpense.tracker.application.port.out.StatementParserPort;
import com.microexpense.tracker.application.port.out.TokenGeneratorPort;
import com.microexpense.tracker.application.port.out.UserAccountRepositoryPort;
import com.microexpense.tracker.application.usecase.AuthApplicationService;
import com.microexpense.tracker.application.usecase.FinanceApplicationService;
import com.microexpense.tracker.application.usecase.InboxAndRulesApplicationService;
import com.microexpense.tracker.application.usecase.MobileNotificationApplicationService;
import com.microexpense.tracker.application.usecase.OfflineSyncApplicationService;
import com.microexpense.tracker.application.usecase.ReportExportApplicationService;
import com.microexpense.tracker.application.usecase.SavingsGoalApplicationService;
import com.microexpense.tracker.application.usecase.StatementImportApplicationService;
import com.microexpense.tracker.application.usecase.SubscriptionDetectionApplicationService;
import com.microexpense.tracker.domain.service.MobileNotificationParser;
import com.microexpense.tracker.domain.service.SubscriptionDetector;
import com.microexpense.tracker.domain.service.TransactionClassifier;
import com.microexpense.tracker.infrastructure.adapter.out.export.ExcelSafeCsvExporterAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.importer.CsvStatementParserAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvBudgetPersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvExpensePersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvIncomePersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvSavingsGoalPersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.CsvUserAccountPersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.InMemoryMerchantRulePersistenceAdapter;
import com.microexpense.tracker.infrastructure.adapter.out.persistence.csv.InMemoryPendingTransactionPersistenceAdapter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.time.Clock;

@Configuration
public class UseCaseConfiguration {

    @Bean
    public Clock systemClock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    public TransactionClassifier transactionClassifier() {
        return new TransactionClassifier();
    }

    @Bean
    public SubscriptionDetector subscriptionDetector() {
        return new SubscriptionDetector();
    }

    @Bean
    public MobileNotificationParser mobileNotificationParser() {
        return new MobileNotificationParser();
    }

    @Bean
    @ConditionalOnProperty(name = "tracker.storage.mode", havingValue = "csv")
    public UserAccountRepositoryPort csvUserAccountRepositoryPort(
            @Value("${tracker.storage.data-dir:data}") String dataDir
    ) {
        return new CsvUserAccountPersistenceAdapter(Path.of(dataDir).resolve("users.csv"));
    }

    @Bean
    @ConditionalOnProperty(name = "tracker.storage.mode", havingValue = "csv")
    public ExpenseRepositoryPort csvExpenseRepositoryPort(
            @Value("${tracker.storage.data-dir:data}") String dataDir
    ) {
        return new CsvExpensePersistenceAdapter(Path.of(dataDir).resolve("expenses.csv"));
    }

    @Bean
    @ConditionalOnProperty(name = "tracker.storage.mode", havingValue = "csv")
    public IncomeRepositoryPort csvIncomeRepositoryPort(
            @Value("${tracker.storage.data-dir:data}") String dataDir
    ) {
        return new CsvIncomePersistenceAdapter(Path.of(dataDir).resolve("incomes.csv"));
    }

    @Bean
    @ConditionalOnProperty(name = "tracker.storage.mode", havingValue = "csv")
    public BudgetRepositoryPort csvBudgetRepositoryPort(
            @Value("${tracker.storage.data-dir:data}") String dataDir
    ) {
        return new CsvBudgetPersistenceAdapter(Path.of(dataDir).resolve("budgets.csv"));
    }

    @Bean
    @ConditionalOnProperty(name = "tracker.storage.mode", havingValue = "csv")
    public SavingsGoalRepositoryPort csvSavingsGoalRepositoryPort(
            @Value("${tracker.storage.data-dir:data}") String dataDir
    ) {
        return new CsvSavingsGoalPersistenceAdapter(Path.of(dataDir).resolve("savings_goals.csv"));
    }

    @Bean
    @ConditionalOnProperty(name = "tracker.storage.mode", havingValue = "csv")
    public PendingTransactionRepositoryPort csvPendingTransactionRepositoryPort() {
        return new InMemoryPendingTransactionPersistenceAdapter();
    }

    @Bean
    @ConditionalOnProperty(name = "tracker.storage.mode", havingValue = "csv")
    public MerchantRuleRepositoryPort csvMerchantRuleRepositoryPort() {
        return new InMemoryMerchantRulePersistenceAdapter();
    }

    @Bean
    public StatementParserPort statementParserPort() {
        return new CsvStatementParserAdapter();
    }

    @Bean
    public ReportExporterPort reportExporterPort() {
        return new ExcelSafeCsvExporterAdapter();
    }

    @Bean
    public AuthApplicationService authApplicationService(
            UserAccountRepositoryPort userRepositoryPort,
            PasswordHasherPort passwordHasherPort,
            TokenGeneratorPort tokenGeneratorPort,
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            BudgetRepositoryPort budgetRepositoryPort,
            SavingsGoalRepositoryPort savingsGoalRepositoryPort,
            PendingTransactionRepositoryPort pendingRepositoryPort,
            MerchantRuleRepositoryPort ruleRepositoryPort,
            Clock clock
    ) {
        return new AuthApplicationService(
                userRepositoryPort,
                passwordHasherPort,
                tokenGeneratorPort,
                expenseRepositoryPort,
                incomeRepositoryPort,
                budgetRepositoryPort,
                savingsGoalRepositoryPort,
                pendingRepositoryPort,
                ruleRepositoryPort,
                clock
        );
    }

    @Bean
    public FinanceApplicationService financeApplicationService(
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            BudgetRepositoryPort budgetRepositoryPort,
            Clock clock
    ) {
        return new FinanceApplicationService(expenseRepositoryPort, incomeRepositoryPort, budgetRepositoryPort, clock);
    }

    @Bean
    public SavingsGoalApplicationService savingsGoalApplicationService(
            SavingsGoalRepositoryPort savingsGoalRepositoryPort,
            GetAnalyticsUseCase getAnalyticsUseCase
    ) {
        return new SavingsGoalApplicationService(savingsGoalRepositoryPort, getAnalyticsUseCase);
    }

    @Bean
    public StatementImportApplicationService statementImportApplicationService(
            StatementParserPort statementParserPort,
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            TransactionClassifier transactionClassifier
    ) {
        return new StatementImportApplicationService(
                statementParserPort, expenseRepositoryPort, incomeRepositoryPort, transactionClassifier
        );
    }

    @Bean
    public SubscriptionDetectionApplicationService subscriptionDetectionApplicationService(
            ExpenseRepositoryPort expenseRepositoryPort,
            SubscriptionDetector subscriptionDetector,
            Clock clock
    ) {
        return new SubscriptionDetectionApplicationService(expenseRepositoryPort, subscriptionDetector, clock);
    }

    @Bean
    public ReportExportApplicationService reportExportApplicationService(
            GetAnalyticsUseCase getAnalyticsUseCase,
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            ReportExporterPort reportExporterPort
    ) {
        return new ReportExportApplicationService(
                getAnalyticsUseCase, expenseRepositoryPort, incomeRepositoryPort, reportExporterPort
        );
    }

    @Bean
    public OfflineSyncApplicationService offlineSyncApplicationService(
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            SavingsGoalRepositoryPort savingsGoalRepositoryPort,
            Clock clock
    ) {
        return new OfflineSyncApplicationService(
                expenseRepositoryPort, incomeRepositoryPort, savingsGoalRepositoryPort, clock
        );
    }

    @Bean
    public MobileNotificationApplicationService mobileNotificationApplicationService(
            MobileNotificationParser mobileNotificationParser,
            TransactionClassifier transactionClassifier,
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            Clock clock
    ) {
        return new MobileNotificationApplicationService(
                mobileNotificationParser, transactionClassifier, expenseRepositoryPort, incomeRepositoryPort, clock
        );
    }

    @Bean
    public InboxAndRulesApplicationService inboxAndRulesApplicationService(
            PendingTransactionRepositoryPort pendingRepositoryPort,
            MerchantRuleRepositoryPort ruleRepositoryPort,
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            MobileNotificationParser mobileNotificationParser,
            TransactionClassifier transactionClassifier,
            Clock clock
    ) {
        return new InboxAndRulesApplicationService(
                pendingRepositoryPort,
                ruleRepositoryPort,
                expenseRepositoryPort,
                incomeRepositoryPort,
                mobileNotificationParser,
                transactionClassifier,
                clock
        );
    }
}
