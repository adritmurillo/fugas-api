package com.microexpense.tracker.application.usecase;

import com.microexpense.tracker.application.dto.SyncDelta;
import com.microexpense.tracker.application.dto.SyncExpenseMutation;
import com.microexpense.tracker.application.dto.SyncGoalMutation;
import com.microexpense.tracker.application.dto.SyncIncomeMutation;
import com.microexpense.tracker.application.dto.SyncPullResponse;
import com.microexpense.tracker.application.dto.SyncPushCommand;
import com.microexpense.tracker.application.dto.SyncPushResult;
import com.microexpense.tracker.application.port.in.SyncOfflineDataUseCase;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.application.port.out.SavingsGoalRepositoryPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.Money;
import com.microexpense.tracker.domain.model.SavingsGoal;
import com.microexpense.tracker.domain.model.TransactionSource;
import com.microexpense.tracker.domain.model.UserAccount;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * Pure application service coordinating idempotent offline-first mobile push & delta tombstone pull.
 * Anchors every sync cursor to server {@link Clock} to prevent client clock-skew bugs (anti-BUG-009).
 */
public class OfflineSyncApplicationService implements SyncOfflineDataUseCase {

    private static final int MAX_MUTATIONS_PER_BATCH = 500;

    private final ExpenseRepositoryPort expenseRepositoryPort;
    private final IncomeRepositoryPort incomeRepositoryPort;
    private final SavingsGoalRepositoryPort savingsGoalRepositoryPort;
    private final Clock clock;

    public OfflineSyncApplicationService(
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            SavingsGoalRepositoryPort savingsGoalRepositoryPort,
            Clock clock
    ) {
        this.expenseRepositoryPort = Objects.requireNonNull(expenseRepositoryPort);
        this.incomeRepositoryPort = Objects.requireNonNull(incomeRepositoryPort);
        this.savingsGoalRepositoryPort = Objects.requireNonNull(savingsGoalRepositoryPort);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public SyncPushResult pushOfflineChanges(String userId, SyncPushCommand command) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(command, "SyncPushCommand must not be null.");

        int totalMutations = command.expenses().size() + command.incomes().size() + command.goals().size();
        if (totalMutations > MAX_MUTATIONS_PER_BATCH) {
            throw new DomainValidationException(
                    "Sync push batch cannot exceed " + MAX_MUTATIONS_PER_BATCH + " total mutations."
            );
        }

        int expensesUpserted = 0;
        int expensesDeleted = 0;
        for (SyncExpenseMutation item : command.expenses()) {
            String clientId = requireClientId(item.clientId(), "expense");
            if (item.deleted()) {
                if (expenseRepositoryPort.deleteByIdAndUserId(clientId, validUserId)) {
                    expensesDeleted++;
                }
            } else {
                CurrencyCode currency = item.currency() == null ? CurrencyCode.PEN : item.currency();
                Money original = Money.of(item.amount(), currency);
                BigDecimal rate = Money.normalizeExchangeRate(currency, item.exchangeRateToPen());
                Money basePen = original.convertTo(CurrencyCode.PEN, rate);
                TransactionSource source = item.source() == null ? TransactionSource.MANUAL : item.source();

                Expense expense = Expense.reconstitute(
                        clientId, validUserId, item.date(), original, rate, basePen,
                        item.category(), item.nature(), item.description(), source, item.externalHash()
                );
                expenseRepositoryPort.upsertForSync(expense);
                expensesUpserted++;
            }
        }

        int incomesUpserted = 0;
        int incomesDeleted = 0;
        for (SyncIncomeMutation item : command.incomes()) {
            String clientId = requireClientId(item.clientId(), "income");
            if (item.deleted()) {
                if (incomeRepositoryPort.deleteByIdAndUserId(clientId, validUserId)) {
                    incomesDeleted++;
                }
            } else {
                CurrencyCode currency = item.currency() == null ? CurrencyCode.PEN : item.currency();
                Money original = Money.of(item.amount(), currency);
                BigDecimal rate = Money.normalizeExchangeRate(currency, item.exchangeRateToPen());
                Money basePen = original.convertTo(CurrencyCode.PEN, rate);
                TransactionSource source = item.source() == null ? TransactionSource.MANUAL : item.source();

                Income income = Income.reconstitute(
                        clientId, validUserId, item.date(), original, rate, basePen,
                        item.category(), item.description(), source, item.externalHash()
                );
                incomeRepositoryPort.upsertForSync(income);
                incomesUpserted++;
            }
        }

        int goalsUpserted = 0;
        int goalsDeleted = 0;
        for (SyncGoalMutation item : command.goals()) {
            String clientId = requireClientId(item.clientId(), "savings goal");
            if (item.deleted()) {
                if (savingsGoalRepositoryPort.deleteByIdAndUserId(clientId, validUserId)) {
                    goalsDeleted++;
                }
            } else {
                BigDecimal saved = item.savedAmountPen() == null ? BigDecimal.ZERO : item.savedAmountPen();
                SavingsGoal goal = SavingsGoal.reconstitute(
                        clientId, validUserId, item.name(), item.targetAmountPen(), saved, item.targetDate()
                );
                savingsGoalRepositoryPort.upsertForSync(goal);
                goalsUpserted++;
            }
        }

        return new SyncPushResult(
                Instant.now(clock),
                expensesUpserted, expensesDeleted,
                incomesUpserted, incomesDeleted,
                goalsUpserted, goalsDeleted
        );
    }

    @Override
    public SyncPullResponse pullChangesSince(String userId, Instant since) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Instant effectiveSince = (since == null) ? Instant.EPOCH : since;
        // Capture server cursor BEFORE reading so concurrent writes are never missed on next pull
        Instant serverCursor = Instant.now(clock);

        SyncDelta<Expense> expenseDelta = expenseRepositoryPort.findSyncDeltaSince(validUserId, effectiveSince);
        SyncDelta<Income> incomeDelta = incomeRepositoryPort.findSyncDeltaSince(validUserId, effectiveSince);
        SyncDelta<SavingsGoal> goalDelta = savingsGoalRepositoryPort.findSyncDeltaSince(validUserId, effectiveSince);

        return new SyncPullResponse(
                serverCursor,
                expenseDelta.upserted(),
                expenseDelta.deletedIds(),
                incomeDelta.upserted(),
                incomeDelta.deletedIds(),
                goalDelta.upserted(),
                goalDelta.deletedIds()
        );
    }

    private String requireClientId(String clientId, String entityName) {
        if (clientId == null || clientId.trim().isEmpty()) {
            throw new DomainValidationException("Offline sync " + entityName + " requires a non-blank clientId (UUID).");
        }
        String trimmed = clientId.trim();
        return trimmed.contains("-") ? trimmed.toLowerCase(java.util.Locale.ROOT) : trimmed.toUpperCase(java.util.Locale.ROOT);
    }
}
