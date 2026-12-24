package com.microexpense.tracker.application.usecase;

import com.microexpense.tracker.application.dto.ConfirmInboxBatchCommand;
import com.microexpense.tracker.application.dto.ConfirmInboxBatchResult;
import com.microexpense.tracker.application.dto.ConfirmPendingTransactionCommand;
import com.microexpense.tracker.application.dto.CreatePendingTransactionCommand;
import com.microexpense.tracker.application.dto.IngestMobileNotificationCommand;
import com.microexpense.tracker.application.dto.NotificationIngestResult;
import com.microexpense.tracker.application.dto.NotificationIngestStatus;
import com.microexpense.tracker.application.dto.UpsertMerchantRuleCommand;
import com.microexpense.tracker.application.port.in.ManageInboxUseCase;
import com.microexpense.tracker.application.port.in.ManageMerchantRulesUseCase;
import com.microexpense.tracker.application.port.out.ExpenseRepositoryPort;
import com.microexpense.tracker.application.port.out.IncomeRepositoryPort;
import com.microexpense.tracker.application.port.out.MerchantRuleRepositoryPort;
import com.microexpense.tracker.application.port.out.PendingTransactionRepositoryPort;
import com.microexpense.tracker.domain.exception.DomainValidationException;
import com.microexpense.tracker.domain.model.CurrencyCode;
import com.microexpense.tracker.domain.model.EntryKind;
import com.microexpense.tracker.domain.model.Expense;
import com.microexpense.tracker.domain.model.ExpenseCategory;
import com.microexpense.tracker.domain.model.ExpenseNature;
import com.microexpense.tracker.domain.model.Income;
import com.microexpense.tracker.domain.model.IncomeCategory;
import com.microexpense.tracker.domain.model.MerchantRule;
import com.microexpense.tracker.domain.model.Money;
import com.microexpense.tracker.domain.model.PendingTransaction;
import com.microexpense.tracker.domain.model.PendingTransactionStatus;
import com.microexpense.tracker.domain.model.TransactionSource;
import com.microexpense.tracker.domain.model.UserAccount;
import com.microexpense.tracker.domain.service.MobileNotificationParser;
import com.microexpense.tracker.domain.service.TransactionClassifier;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Pure hexagonal application service orchestrating:
 * 1. The "Por confirmar" pending transaction Inbox (Apple Pay, bank emails, mobile notifications).
 * 2. Per-user auto-learned merchant categorization rules applied automatically to future arrivals.
 */
public class InboxAndRulesApplicationService implements ManageInboxUseCase, ManageMerchantRulesUseCase {

    private static final int MAX_BATCH_ITEMS = 50;

    private final PendingTransactionRepositoryPort pendingRepositoryPort;
    private final MerchantRuleRepositoryPort ruleRepositoryPort;
    private final ExpenseRepositoryPort expenseRepositoryPort;
    private final IncomeRepositoryPort incomeRepositoryPort;
    private final MobileNotificationParser notificationParser;
    private final TransactionClassifier transactionClassifier;
    private final Clock clock;

    public InboxAndRulesApplicationService(
            PendingTransactionRepositoryPort pendingRepositoryPort,
            MerchantRuleRepositoryPort ruleRepositoryPort,
            ExpenseRepositoryPort expenseRepositoryPort,
            IncomeRepositoryPort incomeRepositoryPort,
            MobileNotificationParser notificationParser,
            TransactionClassifier transactionClassifier,
            Clock clock
    ) {
        this.pendingRepositoryPort = Objects.requireNonNull(pendingRepositoryPort);
        this.ruleRepositoryPort = Objects.requireNonNull(ruleRepositoryPort);
        this.expenseRepositoryPort = Objects.requireNonNull(expenseRepositoryPort);
        this.incomeRepositoryPort = Objects.requireNonNull(incomeRepositoryPort);
        this.notificationParser = Objects.requireNonNull(notificationParser);
        this.transactionClassifier = Objects.requireNonNull(transactionClassifier);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public List<PendingTransaction> listPending(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        return pendingRepositoryPort.findPendingByUserId(validUserId).stream()
                .sorted(Comparator.comparing(PendingTransaction::createdAt).reversed())
                .toList();
    }

    @Override
    public PendingTransaction enqueuePending(String userId, CreatePendingTransactionCommand command) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(command, "CreatePendingTransactionCommand must not be null.");

        EntryKind kind = (command.entryKind() != null) ? command.entryKind() : EntryKind.EXPENSE;
        CurrencyCode currency = (command.currency() != null) ? command.currency() : CurrencyCode.PEN;
        LocalDate today = LocalDate.now(clock);
        LocalDate txDate = (command.date() != null) ? command.date() : today;
        if (txDate.isAfter(today)) {
            throw new DomainValidationException("Transaction date cannot be in the future.");
        }

        Money originalMoney = Money.of(command.amount(), currency);
        BigDecimal normalizedRate = Money.normalizeExchangeRate(currency, command.exchangeRateToPen());
        Money basePen = originalMoney.convertTo(CurrencyCode.PEN, normalizedRate);
        String description = (command.description() == null) ? "" : command.description().trim();
        Instant now = Instant.now(clock);

        String externalHash = (command.externalHash() != null && !command.externalHash().trim().isEmpty())
                ? command.externalHash().trim()
                : null;
        if (externalHash != null && pendingRepositoryPort.existsByUserIdAndExternalHash(validUserId, externalHash)) {
            return pendingRepositoryPort.findPendingByUserId(validUserId).stream()
                    .filter(p -> externalHash.equals(p.externalHash()))
                    .findFirst()
                    .orElseThrow(() -> new DomainValidationException("Duplicate pending transaction already resolved."));
        }

        String merchantKey = TransactionClassifier.normalizeMerchantKey(description);
        Optional<MerchantRule> learnedRule = (!merchantKey.isEmpty())
                ? ruleRepositoryPort.findByUserIdAndKindAndKey(validUserId, kind, merchantKey)
                : Optional.empty();

        PendingTransaction pending;
        if (kind == EntryKind.EXPENSE) {
            ExpenseCategory category = command.expenseCategory() != null
                    ? command.expenseCategory()
                    : learnedRule.map(MerchantRule::expenseCategory)
                        .orElseGet(() -> transactionClassifier.classifyExpenseCategory(description));
            ExpenseNature nature = command.expenseNature() != null
                    ? command.expenseNature()
                    : learnedRule.map(MerchantRule::expenseNature)
                        .orElseGet(() -> {
                            ExpenseCategory inferredCat = category;
                            return (inferredCat == ExpenseCategory.BILLS_SERVICES)
                                    ? ExpenseNature.FIXED
                                    : ExpenseNature.REGULAR;
                        });
            pending = PendingTransaction.createExpense(
                    validUserId, txDate, originalMoney, normalizedRate,
                    category, nature, description, command.sourceChannel(), externalHash, now
            );
        } else {
            IncomeCategory category = command.incomeCategory() != null
                    ? command.incomeCategory()
                    : learnedRule.map(MerchantRule::incomeCategory)
                        .orElseGet(() -> transactionClassifier.classifyIncomeCategory(description));
            pending = PendingTransaction.createIncome(
                    validUserId, txDate, originalMoney, normalizedRate,
                    category, description, command.sourceChannel(), externalHash, now
            );
        }

        pendingRepositoryPort.save(pending);
        return pending;
    }

    @Override
    public NotificationIngestResult enqueueFromNotification(String userId, IngestMobileNotificationCommand command) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(command, "IngestMobileNotificationCommand must not be null.");

        Optional<MobileNotificationParser.ParsedNotification> parsedOpt =
                notificationParser.parse(command.title(), command.body());
        if (parsedOpt.isEmpty()) {
            return new NotificationIngestResult(
                    NotificationIngestStatus.IGNORED_NON_TRANSACTIONAL,
                    null, null, null,
                    "Notification is not a confirmed cashflow transaction (promo/OTP/noise ignored)."
            );
        }

        MobileNotificationParser.ParsedNotification parsed = parsedOpt.get();
        Instant receivedAt = (command.receivedAt() != null) ? command.receivedAt() : Instant.now(clock);
        LocalDate txDate = receivedAt.atZone(clock.getZone()).toLocalDate();

        BigDecimal exchangeRate = (parsed.currency() == CurrencyCode.PEN)
                ? BigDecimal.ONE
                : command.defaultUsdExchangeRate();
        if (parsed.currency() == CurrencyCode.USD && exchangeRate == null) {
            throw new DomainValidationException(
                    "USD notification detected ($" + parsed.amount() + ") but no defaultUsdExchangeRate was provided."
            );
        }

        Money originalMoney = Money.of(parsed.amount(), parsed.currency());
        BigDecimal normalizedRate = Money.normalizeExchangeRate(parsed.currency(), exchangeRate);
        Money basePen = originalMoney.convertTo(CurrencyCode.PEN, normalizedRate);
        String hash = computeNotificationHash(command, parsed, receivedAt);

        boolean alreadyExists = pendingRepositoryPort.existsByUserIdAndExternalHash(validUserId, hash)
                || !expenseRepositoryPort.findExistingExternalHashes(validUserId, Set.of(hash)).isEmpty()
                || !incomeRepositoryPort.findExistingExternalHashes(validUserId, Set.of(hash)).isEmpty();
        if (alreadyExists) {
            return new NotificationIngestResult(
                    NotificationIngestStatus.DUPLICATE_SKIPPED,
                    null, basePen.amount(), parsed.merchantOrCounterparty(),
                    "Duplicate notification already queued or recorded."
            );
        }

        String channel = (command.appPackage() != null && command.appPackage().toLowerCase(Locale.ROOT).contains("mail"))
                ? "BANK_EMAIL"
                : "YAPE_NOTIFICATION";
        PendingTransaction created = enqueuePending(
                validUserId,
                new CreatePendingTransactionCommand(
                        parsed.isIncome() ? EntryKind.INCOME : EntryKind.EXPENSE,
                        txDate,
                        parsed.amount(),
                        parsed.currency(),
                        normalizedRate,
                        null,
                        null,
                        null,
                        parsed.merchantOrCounterparty(),
                        channel,
                        hash
                )
        );
        return new NotificationIngestResult(
                NotificationIngestStatus.QUEUED_PENDING,
                created.id(),
                created.baseAmountPen().amount(),
                created.description(),
                "Transaction queued in your 'Por confirmar' Inbox."
        );
    }

    @Override
    public String confirmPending(String userId, String pendingId, ConfirmPendingTransactionCommand command) {
        return confirmPendingInternal(userId, pendingId, command).createdTransactionId();
    }

    private record ConfirmOutcome(String createdTransactionId, boolean ruleLearned) {}

    private ConfirmOutcome confirmPendingInternal(String userId, String pendingId, ConfirmPendingTransactionCommand command) {
        String validUserId = UserAccount.requireValidUserId(userId);
        if (pendingId == null || pendingId.trim().isEmpty()) {
            throw new DomainValidationException("Pending transaction ID must not be blank.");
        }

        PendingTransaction pending = pendingRepositoryPort.findByIdAndUserId(pendingId.trim(), validUserId)
                .orElseThrow(() -> new DomainValidationException("Pending transaction not found: " + pendingId));
        if (pending.status() != PendingTransactionStatus.PENDING) {
            throw new DomainValidationException("Pending transaction has already been processed.");
        }

        LocalDate today = LocalDate.now(clock);
        LocalDate finalDate = (command != null && command.date() != null) ? command.date() : pending.date();
        if (finalDate.isAfter(today)) {
            throw new DomainValidationException("Confirmed transaction date cannot be in the future.");
        }

        EntryKind finalKind = (command != null && command.entryKind() != null) ? command.entryKind() : pending.entryKind();
        String finalDesc = (command != null && command.description() != null)
                ? command.description().trim()
                : pending.description();
        boolean shouldLearn = (command == null) || command.rememberRule();
        Instant now = Instant.now(clock);

        String idempotencyHash = (pending.externalHash() != null)
                ? pending.externalHash()
                : sha256Hex("INBOX|" + validUserId + "|" + pending.id());

        String createdTransactionId;
        boolean ruleLearned = false;
        if (finalKind == EntryKind.EXPENSE) {
            ExpenseCategory category = (command != null && command.expenseCategory() != null)
                    ? command.expenseCategory()
                    : (pending.expenseCategory() != null
                        ? pending.expenseCategory()
                        : transactionClassifier.classifyExpenseCategory(finalDesc));
            ExpenseNature nature = (command != null && command.expenseNature() != null)
                    ? command.expenseNature()
                    : (pending.expenseNature() != null ? pending.expenseNature() : ExpenseNature.REGULAR);

            Expense created = Expense.createImported(
                    validUserId, finalDate, pending.originalMoney(), pending.exchangeRateToPen(),
                    category, nature, finalDesc, TransactionSource.NOTIFICATION_SYNC, idempotencyHash
            );
            expenseRepositoryPort.save(created);
            createdTransactionId = created.id();

            if (shouldLearn && isMeaningfulExpenseRule(finalDesc, category, nature)) {
                saveRuleQuietly(MerchantRule.forExpense(validUserId, finalDesc, category, nature, now));
                ruleLearned = true;
            }
        } else {
            IncomeCategory category = (command != null && command.incomeCategory() != null)
                    ? command.incomeCategory()
                    : (pending.incomeCategory() != null
                        ? pending.incomeCategory()
                        : transactionClassifier.classifyIncomeCategory(finalDesc));

            Income created = Income.createImported(
                    validUserId, finalDate, pending.originalMoney(), pending.exchangeRateToPen(),
                    category, finalDesc, TransactionSource.NOTIFICATION_SYNC, idempotencyHash
            );
            incomeRepositoryPort.save(created);
            createdTransactionId = created.id();

            if (shouldLearn && isMeaningfulIncomeRule(finalDesc, category)) {
                saveRuleQuietly(MerchantRule.forIncome(validUserId, finalDesc, category, now));
                ruleLearned = true;
            }
        }

        pendingRepositoryPort.save(pending.markConfirmed(now));
        return new ConfirmOutcome(createdTransactionId, ruleLearned);
    }

    @Override
    public ConfirmInboxBatchResult confirmBatch(String userId, ConfirmInboxBatchCommand command) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(command, "ConfirmInboxBatchCommand must not be null.");

        List<ConfirmInboxBatchCommand.Item> toConfirm = command.itemsToConfirm() == null ? List.of() : command.itemsToConfirm();
        List<String> toDismiss = command.idsToDismiss() == null ? List.of() : command.idsToDismiss();
        if (toConfirm.size() + toDismiss.size() > MAX_BATCH_ITEMS) {
            throw new DomainValidationException("Batch cannot exceed " + MAX_BATCH_ITEMS + " items.");
        }

        int confirmed = 0;
        int rulesLearned = 0;
        for (ConfirmInboxBatchCommand.Item item : toConfirm) {
            ConfirmOutcome outcome = confirmPendingInternal(
                    validUserId,
                    item.pendingId(),
                    new ConfirmPendingTransactionCommand(
                            item.entryKind(),
                            item.date(),
                            item.expenseCategory(),
                            item.expenseNature(),
                            item.incomeCategory(),
                            item.description(),
                            command.rememberRules()
                    )
            );
            confirmed++;
            if (outcome.ruleLearned()) {
                rulesLearned++;
            }
        }

        int dismissed = 0;
        for (String id : toDismiss) {
            if (dismissPending(validUserId, id)) {
                dismissed++;
            }
        }

        return new ConfirmInboxBatchResult(confirmed, dismissed, rulesLearned);
    }

    @Override
    public boolean dismissPending(String userId, String pendingId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        if (pendingId == null || pendingId.trim().isEmpty()) {
            return false;
        }
        Optional<PendingTransaction> existing = pendingRepositoryPort.findByIdAndUserId(pendingId.trim(), validUserId);
        if (existing.isEmpty() || existing.get().status() != PendingTransactionStatus.PENDING) {
            return false;
        }
        pendingRepositoryPort.save(existing.get().markDismissed(Instant.now(clock)));
        return true;
    }

    @Override
    public List<MerchantRule> listRules(String userId) {
        String validUserId = UserAccount.requireValidUserId(userId);
        return ruleRepositoryPort.findAllByUserId(validUserId).stream()
                .sorted(Comparator.comparing(MerchantRule::updatedAt).reversed())
                .toList();
    }

    @Override
    public MerchantRule upsertRule(String userId, UpsertMerchantRuleCommand command) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(command, "UpsertMerchantRuleCommand must not be null.");
        EntryKind kind = Objects.requireNonNull(command.entryKind(), "EntryKind must not be null.");
        Instant now = Instant.now(clock);

        MerchantRule rule = (kind == EntryKind.EXPENSE)
                ? MerchantRule.forExpense(
                        validUserId,
                        command.merchantName(),
                        command.expenseCategory() != null ? command.expenseCategory() : ExpenseCategory.OTHER,
                        command.expenseNature() != null ? command.expenseNature() : ExpenseNature.REGULAR,
                        now
                )
                : MerchantRule.forIncome(
                        validUserId,
                        command.merchantName(),
                        command.incomeCategory() != null ? command.incomeCategory() : IncomeCategory.OTHER,
                        now
                );
        ruleRepositoryPort.save(rule);
        return rule;
    }

    @Override
    public boolean deleteRule(String userId, EntryKind entryKind, String merchantKey) {
        String validUserId = UserAccount.requireValidUserId(userId);
        Objects.requireNonNull(entryKind, "EntryKind must not be null.");
        if (merchantKey == null || merchantKey.trim().isEmpty()) {
            return false;
        }
        String normalized = TransactionClassifier.normalizeMerchantKey(merchantKey);
        if (normalized.isEmpty()) {
            return false;
        }
        return ruleRepositoryPort.deleteByUserIdAndKindAndKey(validUserId, entryKind, normalized);
    }

    private boolean isMeaningfulExpenseRule(String description, ExpenseCategory category, ExpenseNature nature) {
        String key = TransactionClassifier.normalizeMerchantKey(description);
        return key.length() >= 3 && (category != ExpenseCategory.OTHER || nature != ExpenseNature.REGULAR);
    }

    private boolean isMeaningfulIncomeRule(String description, IncomeCategory category) {
        String key = TransactionClassifier.normalizeMerchantKey(description);
        return key.length() >= 3 && category != IncomeCategory.OTHER;
    }

    private void saveRuleQuietly(MerchantRule rule) {
        ruleRepositoryPort.save(rule);
    }

    private String computeNotificationHash(
            IngestMobileNotificationCommand command,
            MobileNotificationParser.ParsedNotification parsed,
            Instant receivedAt
    ) {
        String app = command.appPackage() == null ? "unknown" : command.appPackage().trim().toLowerCase(Locale.ROOT);
        String direction = parsed.isIncome() ? "IN" : "OUT";
        String amount = Money.of(parsed.amount(), parsed.currency()).amount().toPlainString();

        String payload;
        if (command.notificationId() != null && !command.notificationId().trim().isEmpty()) {
            payload = "NOTIF|ID|" + app + "|" + command.notificationId().trim() + "|"
                    + direction + "|" + amount + "|" + parsed.currency();
        } else {
            String minuteBucket = receivedAt.truncatedTo(ChronoUnit.MINUTES).toString();
            String merchantKey = TransactionClassifier.normalizeMerchantKey(parsed.merchantOrCounterparty());
            payload = "NOTIF|MIN|" + app + "|" + minuteBucket + "|" + direction + "|"
                    + amount + "|" + parsed.currency() + "|" + merchantKey;
        }
        return sha256Hex(payload);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable.", e);
        }
    }
}
