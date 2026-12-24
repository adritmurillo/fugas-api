package com.microexpense.tracker;

import com.microexpense.tracker.application.dto.AuthResult;
import com.microexpense.tracker.application.dto.ConfirmPendingTransactionCommand;
import com.microexpense.tracker.application.dto.CreatePendingTransactionCommand;
import com.microexpense.tracker.application.dto.CreateSavingsGoalCommand;
import com.microexpense.tracker.application.dto.IngestMobileNotificationCommand;
import com.microexpense.tracker.application.dto.LogExpenseCommand;
import com.microexpense.tracker.application.dto.MonthlySummary;
import com.microexpense.tracker.application.dto.NotificationIngestResult;
import com.microexpense.tracker.application.dto.NotificationIngestStatus;
import com.microexpense.tracker.application.dto.RegisterUserCommand;
import com.microexpense.tracker.application.dto.StatementImportResult;
import com.microexpense.tracker.application.dto.SyncExpenseMutation;
import com.microexpense.tracker.application.dto.SyncPullResponse;
import com.microexpense.tracker.application.dto.SyncPushCommand;
import com.microexpense.tracker.application.dto.SyncPushResult;
import com.microexpense.tracker.application.port.in.AuthenticateUserUseCase;
import com.microexpense.tracker.application.port.in.GetAnalyticsUseCase;
import com.microexpense.tracker.application.port.in.ImportStatementUseCase;
import com.microexpense.tracker.application.port.in.IngestMobileNotificationUseCase;
import com.microexpense.tracker.application.port.in.ManageBudgetUseCase;
import com.microexpense.tracker.application.port.in.ManageExpensesUseCase;
import com.microexpense.tracker.application.port.in.ManageInboxUseCase;
import com.microexpense.tracker.application.port.in.ManageMerchantRulesUseCase;
import com.microexpense.tracker.application.port.in.ManageSavingsGoalsUseCase;
import com.microexpense.tracker.application.port.in.SyncOfflineDataUseCase;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.PendingTransaction;
import com.microexpense.tracker.domain.model.SavingsGoal;
import com.microexpense.tracker.domain.model.TransactionSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Live integration test verifying Flyway V1+V2+V3 migrations, multi-tenant PostgreSQL isolation,
 * offline-first soft-delete tombstones, and Yape/Plin notification ingestion against PostgreSQL 16.
 */
@SpringBootTest
@Transactional
@EnabledIfSystemProperty(named = "runPostgresTests", matches = "true")
class PostgresFlywayIntegrationTest {

    @Autowired private AuthenticateUserUseCase authenticateUserUseCase;
    @Autowired private ManageBudgetUseCase manageBudgetUseCase;
    @Autowired private ManageExpensesUseCase manageExpensesUseCase;
    @Autowired private ManageSavingsGoalsUseCase manageSavingsGoalsUseCase;
    @Autowired private ImportStatementUseCase importStatementUseCase;
    @Autowired private GetAnalyticsUseCase getAnalyticsUseCase;
    @Autowired private SyncOfflineDataUseCase syncOfflineDataUseCase;
    @Autowired private IngestMobileNotificationUseCase ingestMobileNotificationUseCase;
    @Autowired private ManageInboxUseCase manageInboxUseCase;
    @Autowired private ManageMerchantRulesUseCase manageMerchantRulesUseCase;

    @Test
    void multiTenantOfflineSyncAndMobileNotificationsWorkAgainstRealPostgresV3() {
        AuthResult userA = authenticateUserUseCase.register(
                new RegisterUserCommand("pg-alice@tracker.pe", "SecurePass123!", "PG Alice")
        );
        AuthResult userB = authenticateUserUseCase.register(
                new RegisterUserCommand("pg-bob@tracker.pe", "SecurePass456!", "PG Bob")
        );

        YearMonth dec = YearMonth.of(2026, 12);
        manageBudgetUseCase.setMonthlyBudget(userA.userId(), dec, new BigDecimal("1500.00"));
        manageBudgetUseCase.setMonthlyBudget(userA.userId(), dec, new BigDecimal("1600.00"));
        manageBudgetUseCase.setMonthlyBudget(userB.userId(), dec, new BigDecimal("900.00"));

        var expenseA = manageExpensesUseCase.logExpense(userA.userId(), LogExpenseCommand.inPen(
                LocalDate.of(2026, 12, 15), new BigDecimal("40.00"), ExpenseCategory.FOOD_SNACKS, ExpenseNature.MICRO, "Coffee"
        ));
        assertFalse(manageExpensesUseCase.deleteExpense(userB.userId(), expenseA.id()));

        SavingsGoal goal = manageSavingsGoalsUseCase.createGoal(userA.userId(),
                new CreateSavingsGoalCommand("Travel", new BigDecimal("1000.00"), LocalDate.of(2027, 12, 31)));
        SavingsGoal funded = manageSavingsGoalsUseCase.contributeToGoal(userA.userId(), goal.id(), new BigDecimal("250.00"));
        assertEquals(new BigDecimal("250.00"), funded.savedAmount().amount());

        // Offline Sync push -> soft-delete -> delta pull tombstone
        String clientUuid = "01947c5e-9999-7abc-9def-000000000099";
        SyncPushResult push = syncOfflineDataUseCase.pushOfflineChanges(userA.userId(), new SyncPushCommand(
                List.of(new SyncExpenseMutation(
                        clientUuid, false, LocalDate.of(2026, 12, 16), new BigDecimal("9.50"),
                        CurrencyCode.PEN, BigDecimal.ONE, ExpenseCategory.FOOD_SNACKS, ExpenseNature.MICRO,
                        "Offline snack", TransactionSource.MANUAL, null
                )),
                List.of(),
                List.of()
        ));
        assertEquals(1, push.expensesUpserted());
        assertTrue(manageExpensesUseCase.deleteExpense(userA.userId(), clientUuid));

        SyncPullResponse pull = syncOfflineDataUseCase.pullChangesSince(userA.userId(), Instant.EPOCH);
        assertTrue(pull.deletedExpenseIds().contains(clientUuid), "Soft-deleted expense must appear as tombstone");
        assertTrue(pull.upsertedExpenses().stream().noneMatch(e -> e.id().equals(clientUuid)),
                "Deleted item must not appear in active upserts");

        // Yape CSV import + mobile notification ingestion
        String csv = """
                Fecha,Tipo,Monto,Descripcion,Nro Operacion
                15/12/2026,Yapeaste,S/ 15.00,Tambo San Isidro,PG-OP-001
                """;
        StatementImportResult firstA = importStatementUseCase.importCsvStatement(userA.userId(), csv, TransactionSource.YAPE_IMPORT);
        StatementImportResult secondA = importStatementUseCase.importCsvStatement(userA.userId(), csv, TransactionSource.YAPE_IMPORT);
        StatementImportResult firstB = importStatementUseCase.importCsvStatement(userB.userId(), csv, TransactionSource.YAPE_IMPORT);
        assertEquals(1, firstA.expensesImported());
        assertEquals(1, secondA.duplicatesSkipped());
        assertEquals(1, firstB.expensesImported());

        NotificationIngestResult notif1 = ingestMobileNotificationUseCase.ingestNotification(
                userA.userId(),
                new IngestMobileNotificationCommand(
                        "com.bcp.innovacxion.yapeapp", "Yape!", "¡Yapeaste! S/ 22.00 a Starbucks Miraflores",
                        Instant.parse("2026-12-16T18:00:00Z"), "pg-notif-1", null
                )
        );
        NotificationIngestResult notifReplay = ingestMobileNotificationUseCase.ingestNotification(
                userA.userId(),
                new IngestMobileNotificationCommand(
                        "com.bcp.innovacxion.yapeapp", "Yape!", "¡Yapeaste! S/ 22.00 a Starbucks Miraflores",
                        Instant.parse("2026-12-16T18:00:00Z"), "pg-notif-1", null
                )
        );
        assertEquals(NotificationIngestStatus.IMPORTED_EXPENSE, notif1.status());
        assertEquals(NotificationIngestStatus.DUPLICATE_SKIPPED, notifReplay.status());

        MonthlySummary summaryA = getAnalyticsUseCase.getMonthlySummary(userA.userId(), dec);
        assertEquals(new BigDecimal("1600.00"), summaryA.budgetLimit().orElseThrow());
        assertEquals(new BigDecimal("77.00"), summaryA.totalSpent(), "40 + 15 + 22 (soft-deleted 9.50 excluded)");

        // Flyway V4: Pending Inbox + Auto-Learned Merchant Rules on real PostgreSQL 16
        PendingTransaction pending1 = manageInboxUseCase.enqueuePending(userA.userId(),
                new CreatePendingTransactionCommand(
                        EntryKind.EXPENSE, LocalDate.of(2026, 12, 16), new BigDecimal("18.50"),
                        CurrencyCode.PEN, BigDecimal.ONE, null, null, null,
                        "Bodega Don Pepe", "APPLE_PAY", null
                ));
        assertEquals(1, manageInboxUseCase.listPending(userA.userId()).size());
        assertTrue(manageInboxUseCase.listPending(userB.userId()).isEmpty());

        manageInboxUseCase.confirmPending(userA.userId(), pending1.id(),
                new ConfirmPendingTransactionCommand(
                        EntryKind.EXPENSE, LocalDate.of(2026, 12, 16),
                        ExpenseCategory.FOOD_SNACKS, ExpenseNature.MICRO, null,
                        "Bodega Don Pepe", true
                ));
        assertTrue(manageInboxUseCase.listPending(userA.userId()).isEmpty());
        assertEquals(1, manageMerchantRulesUseCase.listRules(userA.userId()).size());

        // Next arrival for "Bodega Don Pepe" automatically inherits FOOD_SNACKS + MICRO from PostgreSQL rule
        PendingTransaction pending2 = manageInboxUseCase.enqueuePending(userA.userId(),
                new CreatePendingTransactionCommand(
                        EntryKind.EXPENSE, LocalDate.of(2026, 12, 16), new BigDecimal("12.00"),
                        CurrencyCode.PEN, BigDecimal.ONE, null, null, null,
                        "Bodega Don Pepe", "APPLE_PAY", null
                ));
        assertEquals(ExpenseCategory.FOOD_SNACKS, pending2.expenseCategory());
        assertEquals(ExpenseNature.MICRO, pending2.expenseNature());
    }
}
